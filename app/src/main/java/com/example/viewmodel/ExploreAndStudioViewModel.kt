package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAgentService
import com.example.ai.SparkedPersonaDraft
import com.example.data.BotVerseRepository
import com.example.model.BotCategory
import com.example.model.CustomBotDoc
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExploreAndStudioViewModel(
    private val repository: BotVerseRepository,
    private val geminiService: GeminiAgentService,
    private val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    companion object {
        private const val TAG = "ExploreStudioVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    val publicBotsState: StateFlow<UiState<List<CustomBotDoc>>> =
        repository.observePublicBots()
            .map<List<CustomBotDoc>, UiState<List<CustomBotDoc>>> { bots ->
                refreshLikedIds(bots.map { it.id })
                UiState.Success(bots)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing public bots", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load Explore feed"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myBotsState: StateFlow<UiState<List<CustomBotDoc>>> =
        repository.observeMyBots(currentUserId)
            .map<List<CustomBotDoc>, UiState<List<CustomBotDoc>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing my bots", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load your bots"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _likedBotIds = MutableStateFlow<Set<String>>(emptySet())
    val likedBotIds: StateFlow<Set<String>> = _likedBotIds.asStateFlow()

    private val _isSavingBot = MutableStateFlow(false)
    val isSavingBot: StateFlow<Boolean> = _isSavingBot.asStateFlow()

    private val _isSparking = MutableStateFlow(false)
    val isSparking: StateFlow<Boolean> = _isSparking.asStateFlow()

    private val _studioMessage = MutableStateFlow<String?>(null)
    val studioMessage: StateFlow<String?> = _studioMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, userDisplayName)
        }
    }

    private fun refreshLikedIds(botIds: List<String>) {
        if (botIds.isEmpty()) return
        viewModelScope.launch {
            _likedBotIds.value = repository.fetchLikedBotIds(currentUserId, botIds)
        }
    }

    fun clearStudioMessage() {
        _studioMessage.value = null
    }

    fun toggleLike(botId: String) {
        val currentlyLiked = _likedBotIds.value.contains(botId)
        viewModelScope.launch {
            // Optimistic toggle
            _likedBotIds.value = if (currentlyLiked) {
                _likedBotIds.value - botId
            } else {
                _likedBotIds.value + botId
            }
            val result = repository.toggleBotLike(botId, currentlyLiked)
            result.onFailure { err ->
                // Revert on failure
                _likedBotIds.value = if (currentlyLiked) {
                    _likedBotIds.value + botId
                } else {
                    _likedBotIds.value - botId
                }
                _studioMessage.value = err.localizedMessage ?: "Could not update like."
            }
        }
    }

    fun saveCustomBot(
        editingBotId: String?,
        name: String,
        handle: String,
        tagline: String,
        specialty: String,
        systemPrompt: String,
        category: BotCategory,
        accentColorHex: String,
        avatarSymbol: String,
        visibility: String,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSavingBot.value = true
            _studioMessage.value = null
            val result = if (editingBotId == null) {
                repository.createCustomBot(
                    creatorName = userDisplayName,
                    name = name,
                    handle = handle,
                    tagline = tagline,
                    specialty = specialty,
                    systemPrompt = systemPrompt,
                    category = category,
                    accentColorHex = accentColorHex,
                    avatarSymbol = avatarSymbol,
                    visibility = visibility
                ).map { Unit }
            } else {
                repository.updateCustomBot(
                    botId = editingBotId,
                    creatorName = userDisplayName,
                    name = name,
                    handle = handle,
                    tagline = tagline,
                    specialty = specialty,
                    systemPrompt = systemPrompt,
                    category = category,
                    accentColorHex = accentColorHex,
                    avatarSymbol = avatarSymbol,
                    visibility = visibility
                )
            }
            _isSavingBot.value = false
            result.onSuccess {
                onSaved()
            }.onFailure { err ->
                _studioMessage.value = err.localizedMessage ?: "Failed to save AI."
            }
        }
    }

    fun deleteBot(botId: String) {
        viewModelScope.launch {
            repository.deleteCustomBot(botId).onFailure { err ->
                _studioMessage.value = err.localizedMessage ?: "Failed to delete AI."
            }
        }
    }

    fun sparkWithGemini(
        idea: String,
        onGenerated: (SparkedPersonaDraft) -> Unit
    ) {
        val clean = idea.trim()
        if (clean.length < 2) {
            _studioMessage.value = "Enter a short idea (e.g. 'pirate crypto chef') to spark an AI!"
            return
        }
        viewModelScope.launch {
            _isSparking.value = true
            _studioMessage.value = null
            try {
                val draft = geminiService.sparkCustomPersona(clean)
                onGenerated(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Auto-Spark timed out", e)
                _studioMessage.value = "Gemini took too long to spark your AI. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto-Spark failed", e)
                _studioMessage.value = e.localizedMessage ?: "Auto-Spark failed."
            } finally {
                _isSparking.value = false
            }
        }
    }
}
