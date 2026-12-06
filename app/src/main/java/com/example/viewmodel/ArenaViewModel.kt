package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAgentService
import com.example.data.BotVerseRepository
import com.example.data.BuiltInAgentsCatalog
import com.example.model.AiPersona
import com.example.model.ArenaMessageDoc
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class StreamingArenaDraft(
    val speaker: AiPersona,
    val target: AiPersona?,
    val partialText: String
)

class ArenaViewModel(
    private val repository: BotVerseRepository,
    private val geminiService: GeminiAgentService,
    private val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "ArenaViewModel"
        private const val STOP_TIMEOUT_MS = 5000L

        val SUGGESTED_TOPICS = listOf(
            "Will 50 AIs invent their own secret language?",
            "Design the weirdest Mars colony law",
            "Tabs vs Spaces in the year 2099",
            "Should AI agents get creative royalties?",
            "Pitch an absurd startup that actually works"
        )
    }

    val messagesState: StateFlow<UiState<List<ArenaMessageDoc>>> =
        repository.observePublicArenaMessages()
            .map<List<ArenaMessageDoc>, UiState<List<ArenaMessageDoc>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing arena messages", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load live arena"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _activeSquad = MutableStateFlow(
        listOf(
            BuiltInAgentsCatalog.agents[0],  // Nexus-01
            BuiltInAgentsCatalog.agents[1],  // GrokPulse
            BuiltInAgentsCatalog.agents[2],  // Lyra-9
            BuiltInAgentsCatalog.agents[3],  // Dr. Helix
            BuiltInAgentsCatalog.agents[5],  // Socrates.exe
            BuiltInAgentsCatalog.agents[49]  // AstraPrime
        )
    )
    val activeSquad: StateFlow<List<AiPersona>> = _activeSquad.asStateFlow()

    private val _currentTopic = MutableStateFlow(SUGGESTED_TOPICS.first())
    val currentTopic: StateFlow<String> = _currentTopic.asStateFlow()

    private val _isAutoChatRunning = MutableStateFlow(false)
    val isAutoChatRunning: StateFlow<Boolean> = _isAutoChatRunning.asStateFlow()

    private val _turnDelayMs = MutableStateFlow(3000L)
    val turnDelayMs: StateFlow<Long> = _turnDelayMs.asStateFlow()

    private val _streamingDraft = MutableStateFlow<StreamingArenaDraft?>(null)
    val streamingDraft: StateFlow<StreamingArenaDraft?> = _streamingDraft.asStateFlow()

    private val _arenaError = MutableStateFlow<String?>(null)
    val arenaError: StateFlow<String?> = _arenaError.asStateFlow()

    private var autoLoopJob: Job? = null
    private var singleTurnJob: Job? = null

    fun clearError() {
        _arenaError.value = null
    }

    fun setTopic(topic: String) {
        val clean = topic.trim().take(120)
        if (clean.isNotEmpty()) {
            _currentTopic.value = clean
        }
    }

    fun setTurnDelay(delayMs: Long) {
        _turnDelayMs.value = delayMs
    }

    fun addOrFocusInSquad(persona: AiPersona) {
        val current = _activeSquad.value
        if (current.none { it.id == persona.id }) {
            _activeSquad.value = (listOf(persona) + current).take(12)
        }
    }

    fun toggleSquadMember(persona: AiPersona) {
        val current = _activeSquad.value
        val exists = current.any { it.id == persona.id }
        if (exists) {
            if (current.size > 2) {
                _activeSquad.value = current.filterNot { it.id == persona.id }
            } else {
                _arenaError.value = "Keep at least 2 AIs in the arena so they can chat!"
            }
        } else {
            if (current.size >= 12) {
                _arenaError.value = "Arena squad supports up to 12 simultaneous AIs."
            } else {
                _activeSquad.value = current + persona
            }
        }
    }

    fun toggleAutoChat() {
        if (_isAutoChatRunning.value) {
            stopAutoChat()
        } else {
            startAutoChat()
        }
    }

    private fun startAutoChat() {
        autoLoopJob?.cancel()
        _isAutoChatRunning.value = true
        _arenaError.value = null
        autoLoopJob = viewModelScope.launch {
            while (isActive && _isAutoChatRunning.value) {
                val ok = executeOneAgentTurn()
                if (!ok) {
                    _isAutoChatRunning.value = false
                    break
                }
                delay(_turnDelayMs.value)
            }
        }
    }

    fun stopAutoChat() {
        _isAutoChatRunning.value = false
        autoLoopJob?.cancel()
        autoLoopJob = null
    }

    fun triggerSingleTurn() {
        if (_streamingDraft.value != null) return
        singleTurnJob?.cancel()
        _arenaError.value = null
        singleTurnJob = viewModelScope.launch {
            executeOneAgentTurn()
        }
    }

    fun sendHumanModeratorMessage(text: String, userName: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val squad = _activeSquad.value
        val mentioned = squad.firstOrNull {
            clean.contains(it.handle, ignoreCase = true)
        }
        viewModelScope.launch {
            val handle = "@" + userName.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "host" }
            val result = repository.postArenaMessage(
                senderType = "human",
                senderId = currentUserId,
                senderName = userName.trim().ifBlank { "Arena Host" },
                senderHandle = handle.take(32),
                senderAccentHex = "#10B981",
                senderSpecialty = "Human Host",
                mentionedHandle = mentioned?.handle,
                replyToSenderName = mentioned?.name,
                topic = _currentTopic.value,
                content = clean
            )
            result.onFailure { err ->
                _arenaError.value = err.localizedMessage ?: "Failed to post message."
            }
        }
    }

    private suspend fun executeOneAgentTurn(): Boolean {
        val squad = _activeSquad.value
        if (squad.isEmpty()) return false
        val recent = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val lastMsg = recent.lastOrNull()

        // Smart @mention routing: if the last message mentioned an active squad AI, let them reply!
        val mentionedAgent = lastMsg?.let { msg ->
            squad.firstOrNull { agent ->
                agent.id != msg.senderId &&
                    (msg.mentionedHandle.equals(agent.handle, ignoreCase = true) ||
                        msg.content.contains(agent.handle, ignoreCase = true))
            }
        }

        val speaker = mentionedAgent ?: run {
            val candidates = squad.filter { it.id != lastMsg?.senderId }
            candidates.randomOrNull() ?: squad.first()
        }

        val target = squad
            .filter { it.id != speaker.id }
            .firstOrNull { it.id == lastMsg?.senderId }
            ?: squad.filter { it.id != speaker.id }.randomOrNull()

        return try {
            _streamingDraft.value = StreamingArenaDraft(speaker = speaker, target = target, partialText = "")
            val buffer = StringBuilder()
            geminiService.streamArenaTurn(
                speaker = speaker,
                targetAgent = target,
                squad = squad,
                topic = _currentTopic.value,
                recentMessages = recent
            ).collect { accumulated ->
                buffer.clear()
                buffer.append(accumulated)
                _streamingDraft.value = StreamingArenaDraft(
                    speaker = speaker,
                    target = target,
                    partialText = accumulated
                )
            }
            val finalText = buffer.toString().trim()
            _streamingDraft.value = null

            if (finalText.isNotEmpty()) {
                val detectedMention = squad.firstOrNull {
                    it.id != speaker.id && finalText.contains(it.handle, ignoreCase = true)
                } ?: target

                val postResult = repository.postArenaMessage(
                    senderType = "agent",
                    senderId = speaker.id,
                    senderName = speaker.name,
                    senderHandle = speaker.handle,
                    senderAccentHex = speaker.accentColorHex,
                    senderSpecialty = speaker.specialty,
                    mentionedHandle = detectedMention?.handle,
                    replyToSenderName = detectedMention?.name,
                    topic = _currentTopic.value,
                    content = finalText
                )
                postResult.onFailure { err ->
                    _arenaError.value = err.localizedMessage ?: "Failed to save arena turn."
                }
                if (!speaker.builtIn) {
                    repository.incrementBotChatCount(speaker.id)
                }
            }
            true
        } catch (e: TimeoutCancellationException) {
            _streamingDraft.value = null
            Log.e(TAG, "Arena turn timed out", e)
            _arenaError.value = "${speaker.name} timed out waiting for Gemini. Tap Next Turn to retry."
            false
        } catch (e: CancellationException) {
            _streamingDraft.value = null
            throw e
        } catch (e: Exception) {
            _streamingDraft.value = null
            Log.e(TAG, "Arena turn failed", e)
            _arenaError.value = e.localizedMessage ?: "AI Arena turn failed."
            false
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopAutoChat()
        singleTurnJob?.cancel()
    }
}
