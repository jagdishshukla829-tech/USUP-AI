package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.ExplanationStyle
import com.example.model.PreferredLanguage
import com.example.model.QuizAttempt
import com.example.model.QuizDifficulty
import com.example.model.SmartToolType
import com.example.model.StudyNote
import com.example.model.StudyPlan
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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

class FirestoreLearningRepository(
    private val db: FirebaseFirestore,
    private val userId: String,
    private val auth: FirebaseAuth = Firebase.auth
) : LearningRepository {

    constructor(context: Context, userId: String) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        userId = userId
    )

    override val isCloudBacked: Boolean = true

    private fun requireUserId(): String {
        val currentUid = auth.currentUser?.uid
        check(!currentUid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        check(currentUid == userId) {
            "Signed-in user changed; refusing cross-user Firestore operation."
        }
        return currentUid
    }

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.handleSnapshotErrors(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    override fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDocRef(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .handleSnapshotErrors(uid, OperationType.GET, path)
        )
    }

    override fun observeConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            userDocRef(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            userDocRef(uid).collection("conversations")
                .document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    override fun observeQuizzes(): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/quizzes"
        emitAll(
            userDocRef(uid).collection("quizzes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    override fun observeNotes(): Flow<List<StudyNote>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            userDocRef(uid).collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudyNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    override fun observeStudyPlans(): Flow<List<StudyPlan>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/studyPlans"
        emitAll(
            userDocRef(uid).collection("studyPlans")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudyPlan::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    override suspend fun ensureProfile(
        defaultDisplayName: String,
        defaultGradeLevel: String
    ): Result<Unit> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "Student" }.take(60)
                val safeGrade = defaultGradeLevel.trim().ifBlank { "Class 10" }.take(40)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "gradeLevel" to safeGrade,
                    "preferredLanguage" to PreferredLanguage.ENGLISH.label,
                    "explanationStyle" to ExplanationStyle.STEP_BY_STEP.label,
                    "subjects" to listOf("Mathematics", "Science", "English"),
                    "dailyGoalMinutes" to 45L,
                    "totalQuizzesCompleted" to 0L,
                    "totalQuestionsAsked" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(profile: UserProfile): Result<Unit> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val safeName = profile.displayName.trim().ifBlank { "Student" }.take(60)
            val safeGrade = profile.gradeLevel.trim().ifBlank { "Class 10" }.take(40)
            val safeLang = PreferredLanguage.fromLabel(profile.preferredLanguage).label
            val safeStyle = ExplanationStyle.fromLabel(profile.explanationStyle).label
            val safeSubjects = profile.subjects.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12)
            val safeGoal = profile.dailyGoalMinutes.coerceIn(5L, 600L)

            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "gradeLevel" to safeGrade,
                    "preferredLanguage" to safeLang,
                    "explanationStyle" to safeStyle,
                    "subjects" to safeSubjects,
                    "dailyGoalMinutes" to safeGoal,
                    "totalQuizzesCompleted" to profile.totalQuizzesCompleted.coerceIn(0L, 100000L),
                    "totalQuestionsAsked" to profile.totalQuestionsAsked.coerceIn(0L, 1000000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                ref.update(
                    mapOf(
                        "displayName" to safeName,
                        "gradeLevel" to safeGrade,
                        "preferredLanguage" to safeLang,
                        "explanationStyle" to safeStyle,
                        "subjects" to safeSubjects,
                        "dailyGoalMinutes" to safeGoal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun incrementQuestionsAsked(): Result<Unit> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "totalQuestionsAsked" to FieldValue.increment(1L),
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

    override suspend fun incrementQuizzesCompleted(): Result<Unit> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "totalQuizzesCompleted" to FieldValue.increment(1L),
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

    override suspend fun createConversation(
        title: String,
        subject: String,
        mode: String
    ): Result<String> {
        var path = "users/$userId/conversations"
        return try {
            val uid = requireUserId()
            val docRef = userDocRef(uid).collection("conversations").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Learning Chat" }.take(120),
                "subject" to subject.trim().ifBlank { "General" }.take(50),
                "mode" to mode.trim().ifBlank { "Chat" }.take(40),
                "lastMessagePreview" to "",
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> {
        var path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
            val ref = userDocRef(uid).collection("conversations").document(conversationId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to newTitle.trim().ifBlank { "Learning Chat" }.take(120),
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

    override suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
            val convRef = userDocRef(uid).collection("conversations").document(conversationId)
            path = convRef.path
            val messages = convRef.collection("messages").get().await()
            for (chunk in messages.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearConversation(conversationId: String): Result<Unit> {
        var path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
            val convRef = userDocRef(uid).collection("conversations").document(conversationId)
            path = convRef.path
            val messages = convRef.collection("messages").get().await()
            for (chunk in messages.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convRef.update(
                mapOf(
                    "lastMessagePreview" to "",
                    "messageCount" to 0L,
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

    override suspend fun addMessage(
        conversationId: String,
        role: String,
        text: String,
        hasAttachment: Boolean,
        attachmentName: String?
    ): Result<String> {
        var path = "users/$userId/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
            val safeRole = if (role == "model") "model" else "user"
            val safeText = text.take(32000)
            val convRef = userDocRef(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = buildMap<String, Any> {
                put("userId", uid)
                put("role", safeRole)
                put("text", safeText)
                put("hasAttachment", hasAttachment)
                val cleanAttachment = attachmentName?.trim()?.take(120)
                if (!cleanAttachment.isNullOrEmpty()) {
                    put("attachmentName", cleanAttachment)
                }
                put("createdAt", FieldValue.serverTimestamp())
            }
            msgRef.set(msgPayload).await()

            val preview = safeText.replace("\n", " ").trim().take(280)
            convRef.update(
                mapOf(
                    "lastMessagePreview" to preview,
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        var path = "users/$userId/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank() && messageId.isNotBlank())
            val safeText = newText.take(32000)
            val convRef = userDocRef(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(messageId)
            path = msgRef.path
            msgRef.update("text", safeText).await()
            convRef.update(
                mapOf(
                    "lastMessagePreview" to safeText.replace("\n", " ").trim().take(280),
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

    override suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        var path = "users/$userId/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank() && messageId.isNotBlank())
            val msgRef = userDocRef(uid).collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
            path = msgRef.path
            msgRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createQuizAttempt(attempt: QuizAttempt): Result<String> {
        var path = "users/$userId/quizzes"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("quizzes").document()
            path = ref.path
            val totalQ = attempt.totalQuestions.coerceIn(1L, 30L)
            val safeDiff = QuizDifficulty.entries.firstOrNull { it.label == attempt.difficulty }?.label
                ?: QuizDifficulty.MEDIUM.label
            val payload = mapOf(
                "userId" to uid,
                "title" to attempt.title.trim().ifBlank { "Practice Quiz" }.take(120),
                "subject" to attempt.subject.trim().ifBlank { "General" }.take(50),
                "gradeLevel" to attempt.gradeLevel.trim().ifBlank { "Class 10" }.take(40),
                "difficulty" to safeDiff,
                "totalQuestions" to totalQ,
                "score" to attempt.score.coerceIn(0L, totalQ),
                "feedbackSummary" to attempt.feedbackSummary.take(1000),
                "weakTopics" to attempt.weakTopics.map { it.trim().take(60) }.filter { it.isNotEmpty() }.take(10),
                "completed" to attempt.completed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun completeQuizAttempt(
        quizId: String,
        score: Long,
        feedbackSummary: String,
        weakTopics: List<String>
    ): Result<Unit> {
        var path = "users/$userId/quizzes/$quizId"
        return try {
            val uid = requireUserId()
            require(quizId.isNotBlank())
            val ref = userDocRef(uid).collection("quizzes").document(quizId)
            path = ref.path
            val safeWeak = weakTopics.map { it.trim().take(60) }.filter { it.isNotEmpty() }.take(10)
            ref.update(
                mapOf(
                    "score" to score.coerceAtLeast(0L),
                    "feedbackSummary" to feedbackSummary.take(1000),
                    "weakTopics" to safeWeak,
                    "completed" to true,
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

    override suspend fun deleteQuizAttempt(quizId: String): Result<Unit> {
        var path = "users/$userId/quizzes/$quizId"
        return try {
            val uid = requireUserId()
            require(quizId.isNotBlank())
            val ref = userDocRef(uid).collection("quizzes").document(quizId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveNote(note: StudyNote): Result<String> {
        var path = "users/$userId/notes"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("notes").document()
            path = ref.path
            val safeTool = SmartToolType.fromFirestore(note.toolType).firestoreValue
            val payload = mapOf(
                "userId" to uid,
                "title" to note.title.trim().ifBlank { "Study Note" }.take(140),
                "subject" to note.subject.trim().ifBlank { "General" }.take(50),
                "toolType" to safeTool,
                "content" to note.content.trim().ifBlank { "Empty note" }.take(32000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateNote(
        noteId: String,
        title: String,
        subject: String,
        content: String
    ): Result<Unit> {
        var path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank())
            val ref = userDocRef(uid).collection("notes").document(noteId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to title.trim().ifBlank { "Study Note" }.take(140),
                    "subject" to subject.trim().ifBlank { "General" }.take(50),
                    "content" to content.trim().ifBlank { "Empty note" }.take(32000),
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

    override suspend fun deleteNote(noteId: String): Result<Unit> {
        var path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank())
            val ref = userDocRef(uid).collection("notes").document(noteId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveStudyPlan(plan: StudyPlan): Result<String> {
        var path = "users/$userId/studyPlans"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("studyPlans").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to plan.title.trim().ifBlank { "Study Plan" }.take(120),
                "examOrGoal" to plan.examOrGoal.trim().ifBlank { "Exam Prep" }.take(160),
                "dailyHours" to plan.dailyHours.coerceIn(1L, 16L),
                "scheduleText" to plan.scheduleText.trim().ifBlank { "Study schedule" }.take(32000),
                "completedTasks" to plan.completedTasks.coerceIn(0L, 500L),
                "totalTasks" to plan.totalTasks.coerceIn(0L, 500L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateStudyPlanProgress(
        planId: String,
        completedTasks: Long,
        totalTasks: Long
    ): Result<Unit> {
        var path = "users/$userId/studyPlans/$planId"
        return try {
            val uid = requireUserId()
            require(planId.isNotBlank())
            val ref = userDocRef(uid).collection("studyPlans").document(planId)
            path = ref.path
            ref.update(
                mapOf(
                    "completedTasks" to completedTasks.coerceIn(0L, 500L),
                    "totalTasks" to totalTasks.coerceIn(0L, 500L),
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

    override suspend fun deleteStudyPlan(planId: String): Result<Unit> {
        var path = "users/$userId/studyPlans/$planId"
        return try {
            val uid = requireUserId()
            require(planId.isNotBlank())
            val ref = userDocRef(uid).collection("studyPlans").document(planId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
