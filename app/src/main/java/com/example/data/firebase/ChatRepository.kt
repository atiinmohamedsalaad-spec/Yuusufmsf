package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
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

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        user: FirebaseUser,
        defaultLanguage: AppLanguage
    ): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = user.displayName?.take(80)?.ifBlank { "Yuusuf User" } ?: "Yuusuf User",
                    email = user.email?.take(160) ?: "",
                    avatarUrl = user.photoUrl?.toString()?.take(1000),
                    preferredLanguage = defaultLanguage.code,
                    preferredModel = "gpt-4o-mini"
                )
                docRef.set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        language: AppLanguage,
        model: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeName = displayName.trim().take(80).ifBlank { "Yuusuf User" }
            val safeModel = if (model in listOf("gpt-4o", "gpt-4o-mini")) model else "gpt-4o-mini"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "preferredLanguage" to language.code,
                    "preferredModel" to safeModel,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        require(conversationId.isNotBlank()) { "Conversation ID cannot be blank." }
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserMessage(
        userId: String,
        existingConversationId: String?,
        content: String,
        hasImage: Boolean,
        imagePreviewBase64: String?,
        language: AppLanguage,
        currentMessageCount: Long
    ): Result<String> {
        var logPath = "users/$userId/conversations"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val convCollection = db.collection("users").document(uid).collection("conversations")
            val isNew = existingConversationId.isNullOrBlank()
            val convRef = if (isNew) convCollection.document() else convCollection.document(existingConversationId)
            logPath = convRef.path
            val msgRef = convRef.collection("messages").document()

            val safeContent = content.take(20000)
            val preview = safeContent.replace('\n', ' ').trim().take(280).ifBlank {
                if (hasImage) {
                    if (language == AppLanguage.SOMALI) "[Sawir]" else "[Photo]"
                } else {
                    "New message"
                }
            }

            val batch = db.batch()
            if (isNew) {
                val safeTitle = preview.take(64).ifBlank {
                    if (language == AppLanguage.SOMALI) "Sheeko Cusub" else "New Chat"
                }
                batch.set(
                    convRef,
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "lastMessagePreview" to preview,
                        "language" to language.code,
                        "messageCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessagePreview" to preview,
                        "language" to language.code,
                        "messageCount" to (currentMessageCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val messagePayload = mapOf(
                "userId" to uid,
                "role" to "user",
                "content" to safeContent,
                "hasImage" to hasImage,
                "imagePreviewData" to imagePreviewBase64?.take(195000),
                "language" to language.code,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            batch.set(msgRef, messagePayload)
            batch.commit().await()
            Result.success(convRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun saveAssistantMessage(
        userId: String,
        conversationId: String,
        content: String,
        modelUsed: String,
        language: AppLanguage,
        currentMessageCount: Long
    ): Result<Unit> {
        val logPath = "users/$userId/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank." }

            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()

            val safeContent = content.take(20000)
            val preview = safeContent.replace('\n', ' ').trim().take(280)

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "role" to "assistant",
                    "content" to safeContent,
                    "hasImage" to false,
                    "modelUsed" to modelUsed.take(60),
                    "language" to language.code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to preview,
                    "language" to language.code,
                    "messageCount" to (currentMessageCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> {
        val path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank." }
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)

            val messagesSnap = convRef.collection("messages").get().await()
            val batch = db.batch()
            messagesSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
