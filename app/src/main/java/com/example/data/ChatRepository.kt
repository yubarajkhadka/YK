package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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

class ChatRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing chat." }
        return uid
    }

    suspend fun upsertCurrentUserProfile(displayName: String, photoUrl: String = ""): Result<Unit> {
        var docPath = "chat_users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Daymark User" }.take(80)
            val safePhoto = photoUrl.trim().take(500)
            val docRef = db.collection("chat_users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto.isNotEmpty()) updatePayload["photoUrl"] = safePhoto
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto.isNotEmpty()) createPayload["photoUrl"] = safePhoto
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeDirectoryUsers(currentUserId: String): Flow<List<ChatUser>> = flow {
        val path = "chat_users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != currentUserId && it.userId.isNotBlank() }
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    logIfFirestoreError(error, OperationType.LIST, path, currentUserId)
                    throw error
                }
        )
    }

    fun observeConversations(currentUserId: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logIfFirestoreError(error, OperationType.LIST, path, currentUserId)
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, currentUserId: String): Flow<List<ChatMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logIfFirestoreError(error, OperationType.LIST, path, currentUserId)
                    throw error
                }
        )
    }

    suspend fun ensureConversation(
        otherUser: ChatUser,
        myDisplayName: String
    ): Result<Conversation> {
        var docPath = "conversations"
        return try {
            val uid = requireUserId()
            val convId = buildConversationId(uid, otherUser.userId)
            val convRef = db.collection("conversations").document(convId)
            docPath = convRef.path
            val snapshot = convRef.get().await()
            val sortedUids = listOf(uid, otherUser.userId).sorted()
            val names = mapOf(
                uid to myDisplayName.trim().ifBlank { "Daymark User" }.take(80),
                otherUser.userId to otherUser.displayName.trim().ifBlank { "Daymark User" }.take(80)
            )
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "participantUids" to sortedUids,
                    "participantNames" to names,
                    "lastMessageText" to "",
                    "lastSenderId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                convRef.set(payload).await()
                Result.success(
                    Conversation(
                        id = convId,
                        participantUids = sortedUids,
                        participantNames = names,
                        lastMessageText = "",
                        lastSenderId = uid
                    )
                )
            } else {
                val conv = snapshot.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: Conversation(id = convId, participantUids = sortedUids, participantNames = names)
                Result.success(conv)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        participantUids: List<String>,
        senderName: String,
        text: String
    ): Result<Unit> {
        var docPath = "conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            require(cleanText.length <= 1000) { "Message is too long" }
            require(participantUids.size == 2 && uid in participantUids) { "Invalid participants" }

            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val msgPayload = mapOf(
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "Daymark User" }.take(80),
                "text" to cleanText,
                "participantUids" to participantUids.sorted(),
                "createdAt" to FieldValue.serverTimestamp()
            )

            val convUpdate = mapOf(
                "lastMessageText" to cleanText,
                "lastSenderId" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(msgRef, msgPayload)
                batch.update(convRef, convUpdate)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logIfFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
