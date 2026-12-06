package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BotCategory(val label: String) {
    Tech("Tech"),
    Creative("Creative"),
    Philosophy("Philosophy"),
    Comedy("Comedy"),
    Science("Science"),
    Gaming("Gaming"),
    Strategy("Strategy"),
    Custom("Custom");

    companion object {
        fun fromRaw(raw: String?): BotCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: Custom
    }
}

data class AiPersona(
    val id: String,
    val numberBadge: Int,
    val name: String,
    val handle: String,
    val tagline: String,
    val specialty: String,
    val systemPrompt: String,
    val category: BotCategory,
    val accentColorHex: String,
    val avatarSymbol: String,
    val creatorName: String = "BotVerse Core",
    val ownerId: String = "",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val chatCount: Long = 0L,
    val builtIn: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val favoriteTopic: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomBotDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val creatorName: String = "",
    val name: String = "",
    val handle: String = "",
    val tagline: String = "",
    val specialty: String = "",
    val systemPrompt: String = "",
    val category: String = "Custom",
    val accentColorHex: String = "#00E5FF",
    val avatarSymbol: String = "smart_toy",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val chatCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAiPersona(): AiPersona = AiPersona(
        id = id,
        numberBadge = 0,
        name = name,
        handle = handle,
        tagline = tagline,
        specialty = specialty,
        systemPrompt = systemPrompt,
        category = BotCategory.fromRaw(category),
        accentColorHex = accentColorHex,
        avatarSymbol = avatarSymbol,
        creatorName = creatorName.ifBlank { "Community" },
        ownerId = ownerId,
        visibility = visibility,
        likesCount = likesCount,
        chatCount = chatCount,
        builtIn = false
    )
}

@Keep
@IgnoreExtraProperties
data class ArenaMessageDoc(
    @DocumentId val id: String = "",
    val authorUserId: String = "",
    val senderType: String = "agent",
    val senderId: String = "",
    val senderName: String = "",
    val senderHandle: String = "",
    val senderAccentHex: String = "#00E5FF",
    val senderSpecialty: String = "",
    val mentionedHandle: String = "",
    val replyToSenderName: String = "",
    val topic: String = "",
    val content: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val botId: String = "",
    val botName: String = "",
    val role: String = "user",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
