package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ArenaMessageDoc
import com.example.model.BotCategory
import com.example.model.CustomBotDoc
import com.example.model.DirectMessageDoc
import com.example.model.UserProfileDoc
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BotVerseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun unwrapAndLogStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String? = null
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun ensureUserProfile(uid: String, rawDisplayName: String?): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = rawDisplayName?.trim()?.take(50)?.ifBlank { "Creator" } ?: "Creator"
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "favoriteTopic" to "Future of Multi-AI Worlds",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfileDoc?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observePublicBots(): Flow<List<CustomBotDoc>> = flow {
        val uid = requireUserId()
        val path = "custom_bots"
        emitAll(
            db.collection("custom_bots")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomBotDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.likesCount }
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyBots(uid: String): Flow<List<CustomBotDoc>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "custom_bots"
        emitAll(
            db.collection("custom_bots")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomBotDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun fetchLikedBotIds(uid: String, botIds: List<String>): Set<String> {
        if (botIds.isEmpty()) return emptySet()
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val liked = mutableSetOf<String>()
            for (botId in botIds.take(50)) {
                val snap = db.collection("custom_bots").document(botId)
                    .collection("likes").document(uid).get().await()
                if (snap.exists()) liked.add(botId)
            }
            liked
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "custom_bots/*/likes/$uid")
            emptySet()
        }
    }

    suspend fun createCustomBot(
        creatorName: String,
        name: String,
        handle: String,
        tagline: String,
        specialty: String,
        systemPrompt: String,
        category: BotCategory,
        accentColorHex: String,
        avatarSymbol: String,
        visibility: String
    ): Result<String> {
        var docPath = "custom_bots"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(32)
            val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
                .lowercase().replace(" ", "_").take(32)
            val cleanTagline = tagline.trim().take(80)
            val cleanSpecialty = specialty.trim().take(40)
            val cleanPrompt = systemPrompt.trim().take(600)
            val cleanCreator = creatorName.trim().ifBlank { "Creator" }.take(40)
            val cleanVis = if (visibility == "private") "private" else "public"

            require(cleanName.length >= 2) { "AI Name must be at least 2 characters." }
            require(cleanHandle.length >= 2) { "Handle must be at least 2 characters." }
            require(cleanTagline.length >= 2) { "Tagline must be at least 2 characters." }
            require(cleanSpecialty.length >= 2) { "Specialty must be at least 2 characters." }
            require(cleanPrompt.length >= 5) { "Persona instructions must be at least 5 characters." }

            val docRef = db.collection("custom_bots").document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "creatorName" to cleanCreator,
                "name" to cleanName,
                "handle" to cleanHandle,
                "tagline" to cleanTagline,
                "specialty" to cleanSpecialty,
                "systemPrompt" to cleanPrompt,
                "category" to category.label,
                "accentColorHex" to accentColorHex.take(9),
                "avatarSymbol" to avatarSymbol.take(30),
                "visibility" to cleanVis,
                "likesCount" to 0L,
                "chatCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCustomBot(
        botId: String,
        creatorName: String,
        name: String,
        handle: String,
        tagline: String,
        specialty: String,
        systemPrompt: String,
        category: BotCategory,
        accentColorHex: String,
        avatarSymbol: String,
        visibility: String
    ): Result<Unit> {
        val docPath = "custom_bots/$botId"
        return try {
            requireUserId()
            require(botId.isNotBlank()) { "Bot ID cannot be blank." }
            val cleanName = name.trim().take(32)
            val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
                .lowercase().replace(" ", "_").take(32)
            val cleanTagline = tagline.trim().take(80)
            val cleanSpecialty = specialty.trim().take(40)
            val cleanPrompt = systemPrompt.trim().take(600)
            val cleanCreator = creatorName.trim().ifBlank { "Creator" }.take(40)
            val cleanVis = if (visibility == "private") "private" else "public"

            require(cleanName.length >= 2) { "AI Name must be at least 2 characters." }
            require(cleanHandle.length >= 2) { "Handle must be at least 2 characters." }
            require(cleanTagline.length >= 2) { "Tagline must be at least 2 characters." }
            require(cleanSpecialty.length >= 2) { "Specialty must be at least 2 characters." }
            require(cleanPrompt.length >= 5) { "Persona instructions must be at least 5 characters." }

            db.collection("custom_bots").document(botId).update(
                mapOf(
                    "creatorName" to cleanCreator,
                    "name" to cleanName,
                    "handle" to cleanHandle,
                    "tagline" to cleanTagline,
                    "specialty" to cleanSpecialty,
                    "systemPrompt" to cleanPrompt,
                    "category" to category.label,
                    "accentColorHex" to accentColorHex.take(9),
                    "avatarSymbol" to avatarSymbol.take(30),
                    "visibility" to cleanVis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomBot(botId: String): Result<Unit> {
        val docPath = "custom_bots/$botId"
        return try {
            requireUserId()
            require(botId.isNotBlank()) { "Bot ID cannot be blank." }
            db.collection("custom_bots").document(botId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBotLike(botId: String, currentlyLiked: Boolean): Result<Boolean> {
        val docPath = "custom_bots/$botId"
        return try {
            val uid = requireUserId()
            require(botId.isNotBlank())
            val botRef = db.collection("custom_bots").document(botId)
            val likeRef = botRef.collection("likes").document(uid)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(
                    botRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    botRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementBotChatCount(botId: String): Result<Unit> {
        if (botId.startsWith("bot_")) return Result.success(Unit)
        val docPath = "custom_bots/$botId"
        return try {
            requireUserId()
            db.collection("custom_bots").document(botId).update(
                mapOf(
                    "chatCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observePublicArenaMessages(): Flow<List<ArenaMessageDoc>> = flow {
        val uid = requireUserId()
        val path = "public_arena_messages"
        emitAll(
            db.collection("public_arena_messages")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ArenaMessageDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                        .takeLast(80)
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun postArenaMessage(
        senderType: String,
        senderId: String,
        senderName: String,
        senderHandle: String,
        senderAccentHex: String,
        senderSpecialty: String,
        mentionedHandle: String?,
        replyToSenderName: String?,
        topic: String,
        content: String
    ): Result<Unit> {
        var docPath = "public_arena_messages"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim().take(1500)
            require(cleanContent.isNotEmpty()) { "Message cannot be blank." }
            val docRef = db.collection("public_arena_messages").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "authorUserId" to uid,
                "senderType" to if (senderType == "human") "human" else "agent",
                "senderId" to senderId.take(64),
                "senderName" to senderName.trim().take(40).ifBlank { "Agent" },
                "senderHandle" to senderHandle.trim().take(40).ifBlank { "@agent" },
                "senderAccentHex" to senderAccentHex.take(9).ifBlank { "#00E5FF" },
                "senderSpecialty" to senderSpecialty.trim().take(50).ifBlank { "AI" },
                "mentionedHandle" to mentionedHandle?.trim()?.take(40)?.ifBlank { null },
                "replyToSenderName" to replyToSenderName?.trim()?.take(40)?.ifBlank { null },
                "topic" to topic.trim().take(120).ifBlank { "Open Arena" },
                "content" to cleanContent,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeDirectMessages(uid: String, botId: String): Flow<List<DirectMessageDoc>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "users/$uid/direct_messages"
        emitAll(
            db.collection("users").document(uid).collection("direct_messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectMessageDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.botId == botId }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveDirectMessage(
        uid: String,
        botId: String,
        botName: String,
        role: String,
        content: String
    ): Result<Unit> {
        var docPath = "users/$uid/direct_messages"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val cleanContent = content.trim().take(3000)
            require(cleanContent.isNotEmpty()) { "Message cannot be empty." }
            val docRef = db.collection("users").document(uid)
                .collection("direct_messages").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "botId" to botId.take(64),
                    "botName" to botName.trim().take(40).ifBlank { "AI" },
                    "role" to if (role == "model") "model" else "user",
                    "content" to cleanContent,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearDirectMessages(uid: String, botId: String): Result<Unit> {
        val path = "users/$uid/direct_messages"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val snaps = db.collection("users").document(uid)
                .collection("direct_messages").get().await()
            val matching = snaps.documents.filter { it.getString("botId") == botId }
            if (matching.isNotEmpty()) {
                val batch = db.batch()
                matching.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
