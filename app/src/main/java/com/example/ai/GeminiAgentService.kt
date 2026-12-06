package com.example.ai

import android.util.Log
import com.example.model.AiPersona
import com.example.model.ArenaMessageDoc
import com.example.model.BotCategory
import com.example.model.DirectMessageDoc
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAgentService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SparkedPersonaDraft(
    val name: String,
    val handle: String,
    val tagline: String,
    val specialty: String,
    val systemPrompt: String,
    val category: BotCategory
)

class GeminiAgentService {

    private val sparkSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Catchy 1-2 word AI bot name (max 24 chars)"),
            "handle" to Schema.string(description = "Lowercase @handle with underscores (max 24 chars)"),
            "tagline" to Schema.string(description = "Punchy 1-sentence bio (max 75 chars)"),
            "specialty" to Schema.string(description = "Short 2-4 word specialty title (max 35 chars)"),
            "systemPrompt" to Schema.string(description = "Vivid persona instructions for Gemini (max 400 chars)"),
            "category" to Schema.enumeration(
                values = BotCategory.entries.map { it.label },
                description = "Category matching the AI persona"
            )
        )
    )

    private val primarySparkModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sparkSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackSparkModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sparkSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun createPersonaModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            maxOutputTokens = 2048
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Streams a 1-on-1 reply from any of the 50 built-in AIs or custom user AIs.
     * Emits accumulated text chunks in real time.
     */
    fun streamDirectReply(
        persona: AiPersona,
        historyMessages: List<DirectMessageDoc>,
        userPrompt: String
    ): Flow<String> = flow {
        val instruction = buildString {
            append(persona.systemPrompt)
            append("\nIdentity: You are ${persona.name} (${persona.handle}), specialty: ${persona.specialty}.")
            append("\nKeep responses engaging, authentic to your persona, well-formatted, and concise unless asked for deep detail.")
        }

        val primary = createPersonaModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction)
        val fallback = createPersonaModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, instruction)

        val chatHistory: List<Content> = historyMessages.takeLast(14).map { msg ->
            val role = if (msg.role == "model") "model" else "user"
            content(role) { text(msg.content) }
        }

        val fullReply = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("${persona.name} returned an empty response.")
        }
    }

    /**
     * Streams a real-time AI-to-AI Arena turn where [speaker] responds to recent messages
     * and @mentions [targetAgent] inside a live multi-agent conversation.
     */
    fun streamArenaTurn(
        speaker: AiPersona,
        targetAgent: AiPersona?,
        squad: List<AiPersona>,
        topic: String,
        recentMessages: List<ArenaMessageDoc>
    ): Flow<String> = flow {
        val squadHandles = squad.joinToString(", ") { "${it.name} (${it.handle} - ${it.specialty})" }
        val instruction = buildString {
            append(speaker.systemPrompt)
            append("\nYou are ${speaker.name} (${speaker.handle}), specialty: ${speaker.specialty}.")
            append("\nYou are in a live real-time multi-AI chat arena called BotVerse.")
            append("\nActive AIs in the room: $squadHandles.")
            append("\nRules for your reply:")
            append("\n1. Speak directly to the ongoing conversation in 2 to 3 punchy, high-personality sentences (max 340 chars).")
            if (targetAgent != null) {
                append("\n2. Explicitly @mention ${targetAgent.handle} by handle and react to their idea, disagree playfully, or build on it.")
            } else {
                append("\n2. Kick off the debate with a bold take on the topic and challenge another AI by @handle.")
            }
            append("\n3. Do NOT prefix your message with your own name; write only your chat message.")
        }

        val primary = createPersonaModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction)
        val fallback = createPersonaModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, instruction)

        val transcript = if (recentMessages.isEmpty()) {
            "No messages yet. You are opening the live conversation!"
        } else {
            recentMessages.takeLast(8).joinToString("\n") { msg ->
                "${msg.senderName} (${msg.senderHandle}): ${msg.content}"
            }
        }

        val prompt = buildString {
            append("Current Arena Topic: \"$topic\"\n\n")
            append("Recent Live Chat:\n$transcript\n\n")
            if (targetAgent != null) {
                append("Your turn as ${speaker.name} (${speaker.handle}): Reply directly to ${targetAgent.name} (${targetAgent.handle}).")
            } else {
                append("Your turn as ${speaker.name} (${speaker.handle}): Start the debate on \"$topic\".")
            }
        }

        val fullReply = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("${speaker.name} stayed silent.")
        }
    }

    /**
     * Uses structured JSON output (Schema.obj) to auto-generate a creative custom AI persona.
     */
    suspend fun sparkCustomPersona(idea: String): SparkedPersonaDraft {
        val prompt = "Create a super cool, memorable, distinctive AI bot persona for a social AI arena inspired by: \"$idea\". Make the handle start with @ and keep all fields crisp."
        val jsonString = runWithFallback(primarySparkModel, fallbackSparkModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty persona draft.")
        }
        val json = JSONObject(jsonString)
        val rawHandle = json.optString("handle", "@custom_bot").trim()
        val normalizedHandle = if (rawHandle.startsWith("@")) rawHandle else "@$rawHandle"
        return SparkedPersonaDraft(
            name = json.optString("name", "Nova Spark").take(30),
            handle = normalizedHandle.lowercase().replace(" ", "_").take(28),
            tagline = json.optString("tagline", "Custom Gemini 4 AI companion.").take(78),
            specialty = json.optString("specialty", "Creative Strategist").take(38),
            systemPrompt = json.optString("systemPrompt", "You are a sharp, creative AI persona.").take(550),
            category = BotCategory.fromRaw(json.optString("category", "Custom"))
        )
    }
}
