package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAgentService
import com.example.data.BotVerseRepository
import com.example.model.AiPersona
import com.example.model.DirectMessageDoc
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DirectChatViewModel(
    private val repository: BotVerseRepository,
    private val geminiService: GeminiAgentService,
    private val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "DirectChatVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    private val _activeBot = MutableStateFlow<AiPersona?>(null)
    val activeBot: StateFlow<AiPersona?> = _activeBot.asStateFlow()

    val messagesState: StateFlow<UiState<List<DirectMessageDoc>>> =
        _activeBot.flatMapLatest { bot ->
            if (bot == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeDirectMessages(currentUserId, bot.id)
                    .map<List<DirectMessageDoc>, UiState<List<DirectMessageDoc>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing direct messages", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load chat history"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    fun selectBot(persona: AiPersona) {
        _activeBot.value = persona
        _streamingReply.value = null
        _chatError.value = null
    }

    fun clearSelectedBot() {
        _activeBot.value = null
        _streamingReply.value = null
        _chatError.value = null
    }

    fun clearError() {
        _chatError.value = null
    }

    fun sendMessage(prompt: String) {
        val bot = _activeBot.value ?: return
        val clean = prompt.trim()
        if (clean.isEmpty() || _isSending.value) return

        viewModelScope.launch {
            _isSending.value = true
            _chatError.value = null
            _streamingReply.value = ""

            val existingHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()

            val saveUserResult = repository.saveDirectMessage(
                uid = currentUserId,
                botId = bot.id,
                botName = bot.name,
                role = "user",
                content = clean
            )
            if (saveUserResult.isFailure) {
                _isSending.value = false
                _streamingReply.value = null
                _chatError.value = saveUserResult.exceptionOrNull()?.localizedMessage
                    ?: "Could not send message."
                return@launch
            }

            if (!bot.builtIn) {
                repository.incrementBotChatCount(bot.id)
            }

            try {
                val buffer = StringBuilder()
                geminiService.streamDirectReply(
                    persona = bot,
                    historyMessages = existingHistory,
                    userPrompt = clean
                ).collect { accumulated ->
                    buffer.clear()
                    buffer.append(accumulated)
                    _streamingReply.value = accumulated
                }

                val replyText = buffer.toString().trim()
                _streamingReply.value = null
                if (replyText.isNotEmpty()) {
                    repository.saveDirectMessage(
                        uid = currentUserId,
                        botId = bot.id,
                        botName = bot.name,
                        role = "model",
                        content = replyText
                    ).onFailure { err ->
                        _chatError.value = err.localizedMessage ?: "Failed to save AI reply."
                    }
                } else {
                    _chatError.value = "${bot.name} returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                _streamingReply.value = null
                Log.e(TAG, "Direct chat timed out", e)
                _chatError.value = "Response timed out. Please try again."
            } catch (e: CancellationException) {
                _streamingReply.value = null
                throw e
            } catch (e: Exception) {
                _streamingReply.value = null
                Log.e(TAG, "Direct chat failed", e)
                _chatError.value = e.localizedMessage ?: "Failed to generate reply."
            } finally {
                _isSending.value = false
            }
        }
    }

    fun clearChatHistory() {
        val bot = _activeBot.value ?: return
        viewModelScope.launch {
            repository.clearDirectMessages(currentUserId, bot.id).onFailure { err ->
                _chatError.value = err.localizedMessage ?: "Failed to clear chat history."
            }
        }
    }
}
