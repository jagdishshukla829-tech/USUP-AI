package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.QuizAttempt
import com.example.model.StudyNote
import com.example.model.StudyPlan
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

/**
 * Local file-backed repository used exclusively in Guest Mode (zero Firestore calls).
 */
class LocalLearningRepository(context: Context) : LearningRepository {
    private val storageFile = File(context.applicationContext.filesDir, "usup_guest_store.json")
    private val mutex = Mutex()

    private val profileFlow = MutableStateFlow<UserProfile?>(null)
    private val conversationsFlow = MutableStateFlow<List<Conversation>>(emptyList())
    private val messagesFlow = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val quizzesFlow = MutableStateFlow<List<QuizAttempt>>(emptyList())
    private val notesFlow = MutableStateFlow<List<StudyNote>>(emptyList())
    private val plansFlow = MutableStateFlow<List<StudyPlan>>(emptyList())

    override val isCloudBacked: Boolean = false

    init {
        loadFromDisk()
    }

    private fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(20)
    private fun nowTs(): Timestamp = Timestamp(Date())

    private fun loadFromDisk() {
        try {
            if (!storageFile.exists()) {
                profileFlow.value = UserProfile(id = "guest", userId = "guest", displayName = "Guest Student")
                return
            }
            val root = JSONObject(storageFile.readText())
            val pObj = root.optJSONObject("profile")
            profileFlow.value = if (pObj != null) {
                val subs = pObj.optJSONArray("subjects")?.let { arr ->
                    (0 until arr.length()).map { arr.getString(it) }
                } ?: listOf("Mathematics", "Science", "English")
                UserProfile(
                    id = "guest",
                    userId = "guest",
                    displayName = pObj.optString("displayName", "Guest Student"),
                    gradeLevel = pObj.optString("gradeLevel", "Class 10"),
                    preferredLanguage = pObj.optString("preferredLanguage", "English"),
                    explanationStyle = pObj.optString("explanationStyle", "Step-by-Step"),
                    subjects = subs,
                    dailyGoalMinutes = pObj.optLong("dailyGoalMinutes", 45L),
                    totalQuizzesCompleted = pObj.optLong("totalQuizzesCompleted", 0L),
                    totalQuestionsAsked = pObj.optLong("totalQuestionsAsked", 0L),
                    createdAt = Timestamp(Date(pObj.optLong("createdAtMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(pObj.optLong("updatedAtMs", System.currentTimeMillis())))
                )
            } else {
                UserProfile(id = "guest", userId = "guest", displayName = "Guest Student")
            }

            val convsArr = root.optJSONArray("conversations") ?: JSONArray()
            val convList = (0 until convsArr.length()).map { idx ->
                val o = convsArr.getJSONObject(idx)
                Conversation(
                    id = o.getString("id"),
                    userId = "guest",
                    title = o.optString("title", "Learning Chat"),
                    subject = o.optString("subject", "General"),
                    mode = o.optString("mode", "Chat"),
                    lastMessagePreview = o.optString("lastMessagePreview", ""),
                    messageCount = o.optLong("messageCount", 0L),
                    createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                )
            }
            conversationsFlow.value = convList.sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }

            val msgsObj = root.optJSONObject("messages") ?: JSONObject()
            val msgMap = mutableMapOf<String, List<ChatMessage>>()
            val keys = msgsObj.keys()
            while (keys.hasNext()) {
                val convId = keys.next()
                val arr = msgsObj.optJSONArray(convId) ?: JSONArray()
                msgMap[convId] = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    ChatMessage(
                        id = o.getString("id"),
                        userId = "guest",
                        role = o.optString("role", "user"),
                        text = o.optString("text", ""),
                        hasAttachment = o.optBoolean("hasAttachment", false),
                        attachmentName = o.optString("attachmentName", "").takeIf { it.isNotEmpty() },
                        createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis())))
                    )
                }
            }
            messagesFlow.value = msgMap

            val quizzesArr = root.optJSONArray("quizzes") ?: JSONArray()
            quizzesFlow.value = (0 until quizzesArr.length()).map { idx ->
                val o = quizzesArr.getJSONObject(idx)
                val weakArr = o.optJSONArray("weakTopics") ?: JSONArray()
                QuizAttempt(
                    id = o.getString("id"),
                    userId = "guest",
                    title = o.optString("title", "Quiz"),
                    subject = o.optString("subject", "General"),
                    gradeLevel = o.optString("gradeLevel", "Class 10"),
                    difficulty = o.optString("difficulty", "Medium"),
                    totalQuestions = o.optLong("totalQuestions", 5L),
                    score = o.optLong("score", 0L),
                    feedbackSummary = o.optString("feedbackSummary", ""),
                    weakTopics = (0 until weakArr.length()).map { weakArr.getString(it) },
                    completed = o.optBoolean("completed", false),
                    createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                )
            }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }

            val notesArr = root.optJSONArray("notes") ?: JSONArray()
            notesFlow.value = (0 until notesArr.length()).map { idx ->
                val o = notesArr.getJSONObject(idx)
                StudyNote(
                    id = o.getString("id"),
                    userId = "guest",
                    title = o.optString("title", "Note"),
                    subject = o.optString("subject", "General"),
                    toolType = o.optString("toolType", "Notes"),
                    content = o.optString("content", ""),
                    createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                )
            }.sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }

            val plansArr = root.optJSONArray("plans") ?: JSONArray()
            plansFlow.value = (0 until plansArr.length()).map { idx ->
                val o = plansArr.getJSONObject(idx)
                StudyPlan(
                    id = o.getString("id"),
                    userId = "guest",
                    title = o.optString("title", "Study Plan"),
                    examOrGoal = o.optString("examOrGoal", "Goal"),
                    dailyHours = o.optLong("dailyHours", 2L),
                    scheduleText = o.optString("scheduleText", ""),
                    completedTasks = o.optLong("completedTasks", 0L),
                    totalTasks = o.optLong("totalTasks", 7L),
                    createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                )
            }.sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
        } catch (e: Exception) {
            Log.e("LocalGuestRepo", "Failed to load guest storage", e)
            profileFlow.value = UserProfile(id = "guest", userId = "guest", displayName = "Guest Student")
        }
    }

    private suspend fun persistToDisk() = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject()
            profileFlow.value?.let { p ->
                root.put("profile", JSONObject().apply {
                    put("displayName", p.displayName)
                    put("gradeLevel", p.gradeLevel)
                    put("preferredLanguage", p.preferredLanguage)
                    put("explanationStyle", p.explanationStyle)
                    put("subjects", JSONArray(p.subjects))
                    put("dailyGoalMinutes", p.dailyGoalMinutes)
                    put("totalQuizzesCompleted", p.totalQuizzesCompleted)
                    put("totalQuestionsAsked", p.totalQuestionsAsked)
                    put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                })
            }

            root.put("conversations", JSONArray().apply {
                conversationsFlow.value.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("subject", c.subject)
                        put("mode", c.mode)
                        put("lastMessagePreview", c.lastMessagePreview)
                        put("messageCount", c.messageCount)
                        put("createdAtMs", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedAtMs", c.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    })
                }
            })

            root.put("messages", JSONObject().apply {
                messagesFlow.value.forEach { (convId, msgs) ->
                    put(convId, JSONArray().apply {
                        msgs.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("role", m.role)
                                put("text", m.text)
                                put("hasAttachment", m.hasAttachment)
                                put("attachmentName", m.attachmentName ?: "")
                                put("createdAtMs", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            })
                        }
                    })
                }
            })

            root.put("quizzes", JSONArray().apply {
                quizzesFlow.value.forEach { q ->
                    put(JSONObject().apply {
                        put("id", q.id)
                        put("title", q.title)
                        put("subject", q.subject)
                        put("gradeLevel", q.gradeLevel)
                        put("difficulty", q.difficulty)
                        put("totalQuestions", q.totalQuestions)
                        put("score", q.score)
                        put("feedbackSummary", q.feedbackSummary)
                        put("weakTopics", JSONArray(q.weakTopics))
                        put("completed", q.completed)
                        put("createdAtMs", q.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedAtMs", q.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    })
                }
            })

            root.put("notes", JSONArray().apply {
                notesFlow.value.forEach { n ->
                    put(JSONObject().apply {
                        put("id", n.id)
                        put("title", n.title)
                        put("subject", n.subject)
                        put("toolType", n.toolType)
                        put("content", n.content)
                        put("createdAtMs", n.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedAtMs", n.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    })
                }
            })

            root.put("plans", JSONArray().apply {
                plansFlow.value.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("title", p.title)
                        put("examOrGoal", p.examOrGoal)
                        put("dailyHours", p.dailyHours)
                        put("scheduleText", p.scheduleText)
                        put("completedTasks", p.completedTasks)
                        put("totalTasks", p.totalTasks)
                        put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    })
                }
            })

            storageFile.writeText(root.toString())
        } catch (e: Exception) {
            Log.e("LocalGuestRepo", "Failed to save guest storage", e)
        }
    }

    override fun observeProfile(): Flow<UserProfile?> = profileFlow
    override fun observeConversations(): Flow<List<Conversation>> = conversationsFlow
    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        messagesFlow.map { it[conversationId].orEmpty() }
    override fun observeQuizzes(): Flow<List<QuizAttempt>> = quizzesFlow
    override fun observeNotes(): Flow<List<StudyNote>> = notesFlow
    override fun observeStudyPlans(): Flow<List<StudyPlan>> = plansFlow

    override suspend fun ensureProfile(
        defaultDisplayName: String,
        defaultGradeLevel: String
    ): Result<Unit> = mutex.withLock {
        val safeName = defaultDisplayName.trim().ifBlank { "Student" }.take(60)
        val safeGrade = defaultGradeLevel.trim().ifBlank { "Class 10" }.take(40)
        val existing = profileFlow.value
        if (existing == null) {
            profileFlow.value = UserProfile(
                id = "guest",
                userId = "guest",
                displayName = safeName,
                gradeLevel = safeGrade,
                createdAt = nowTs(),
                updatedAt = nowTs()
            )
            persistToDisk()
        } else if (existing.displayName == "Guest Student" && safeName != "Guest Student") {
            profileFlow.value = existing.copy(
                displayName = safeName,
                gradeLevel = safeGrade,
                updatedAt = nowTs()
            )
            persistToDisk()
        }
        Result.success(Unit)
    }

    override suspend fun updateProfile(profile: UserProfile): Result<Unit> = mutex.withLock {
        profileFlow.value = profile.copy(id = "guest", userId = "guest", updatedAt = nowTs())
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun incrementQuestionsAsked(): Result<Unit> = mutex.withLock {
        val cur = profileFlow.value ?: UserProfile(id = "guest", userId = "guest")
        profileFlow.value = cur.copy(
            totalQuestionsAsked = cur.totalQuestionsAsked + 1L,
            updatedAt = nowTs()
        )
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun incrementQuizzesCompleted(): Result<Unit> = mutex.withLock {
        val cur = profileFlow.value ?: UserProfile(id = "guest", userId = "guest")
        profileFlow.value = cur.copy(
            totalQuizzesCompleted = cur.totalQuizzesCompleted + 1L,
            updatedAt = nowTs()
        )
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun createConversation(
        title: String,
        subject: String,
        mode: String
    ): Result<String> = mutex.withLock {
        val id = newId()
        val now = nowTs()
        val conv = Conversation(
            id = id,
            userId = "guest",
            title = title.trim().ifBlank { "New Learning Chat" }.take(120),
            subject = subject.trim().ifBlank { "General" }.take(50),
            mode = mode.trim().ifBlank { "Chat" }.take(40),
            lastMessagePreview = "",
            messageCount = 0L,
            createdAt = now,
            updatedAt = now
        )
        conversationsFlow.value = listOf(conv) + conversationsFlow.value
        persistToDisk()
        Result.success(id)
    }

    override suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> =
        mutex.withLock {
            conversationsFlow.value = conversationsFlow.value.map {
                if (it.id == conversationId) it.copy(title = newTitle.trim().take(120), updatedAt = nowTs())
                else it
            }.sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            persistToDisk()
            Result.success(Unit)
        }

    override suspend fun deleteConversation(conversationId: String): Result<Unit> = mutex.withLock {
        conversationsFlow.value = conversationsFlow.value.filterNot { it.id == conversationId }
        messagesFlow.value = messagesFlow.value - conversationId
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun clearConversation(conversationId: String): Result<Unit> = mutex.withLock {
        messagesFlow.value = messagesFlow.value - conversationId
        conversationsFlow.value = conversationsFlow.value.map {
            if (it.id == conversationId) it.copy(lastMessagePreview = "", messageCount = 0L, updatedAt = nowTs())
            else it
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun addMessage(
        conversationId: String,
        role: String,
        text: String,
        hasAttachment: Boolean,
        attachmentName: String?
    ): Result<String> = mutex.withLock {
        val id = newId()
        val now = nowTs()
        val msg = ChatMessage(
            id = id,
            userId = "guest",
            role = if (role == "model") "model" else "user",
            text = text.take(32000),
            hasAttachment = hasAttachment,
            attachmentName = attachmentName?.take(120),
            createdAt = now
        )
        val existing = messagesFlow.value[conversationId].orEmpty()
        messagesFlow.value = messagesFlow.value + (conversationId to (existing + msg))
        val preview = text.replace("\n", " ").trim().take(280)
        conversationsFlow.value = conversationsFlow.value.map {
            if (it.id == conversationId) {
                it.copy(
                    lastMessagePreview = preview,
                    messageCount = it.messageCount + 1L,
                    updatedAt = now
                )
            } else it
        }.sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
        persistToDisk()
        Result.success(id)
    }

    override suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit> = mutex.withLock {
        val now = nowTs()
        val updated = messagesFlow.value[conversationId].orEmpty().map {
            if (it.id == messageId) it.copy(text = newText.take(32000)) else it
        }
        messagesFlow.value = messagesFlow.value + (conversationId to updated)
        conversationsFlow.value = conversationsFlow.value.map {
            if (it.id == conversationId) {
                it.copy(lastMessagePreview = newText.replace("\n", " ").trim().take(280), updatedAt = now)
            } else it
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> =
        mutex.withLock {
            val updated = messagesFlow.value[conversationId].orEmpty().filterNot { it.id == messageId }
            messagesFlow.value = messagesFlow.value + (conversationId to updated)
            persistToDisk()
            Result.success(Unit)
        }

    override suspend fun createQuizAttempt(attempt: QuizAttempt): Result<String> = mutex.withLock {
        val id = newId()
        val now = nowTs()
        val saved = attempt.copy(id = id, userId = "guest", createdAt = now, updatedAt = now)
        quizzesFlow.value = listOf(saved) + quizzesFlow.value
        persistToDisk()
        Result.success(id)
    }

    override suspend fun completeQuizAttempt(
        quizId: String,
        score: Long,
        feedbackSummary: String,
        weakTopics: List<String>
    ): Result<Unit> = mutex.withLock {
        quizzesFlow.value = quizzesFlow.value.map {
            if (it.id == quizId && !it.completed) {
                it.copy(
                    score = score,
                    feedbackSummary = feedbackSummary,
                    weakTopics = weakTopics,
                    completed = true,
                    updatedAt = nowTs()
                )
            } else it
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun deleteQuizAttempt(quizId: String): Result<Unit> = mutex.withLock {
        quizzesFlow.value = quizzesFlow.value.filterNot { it.id == quizId }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun saveNote(note: StudyNote): Result<String> = mutex.withLock {
        val id = newId()
        val now = nowTs()
        notesFlow.value = listOf(note.copy(id = id, userId = "guest", createdAt = now, updatedAt = now)) + notesFlow.value
        persistToDisk()
        Result.success(id)
    }

    override suspend fun updateNote(
        noteId: String,
        title: String,
        subject: String,
        content: String
    ): Result<Unit> = mutex.withLock {
        notesFlow.value = notesFlow.value.map {
            if (it.id == noteId) it.copy(title = title, subject = subject, content = content, updatedAt = nowTs())
            else it
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun deleteNote(noteId: String): Result<Unit> = mutex.withLock {
        notesFlow.value = notesFlow.value.filterNot { it.id == noteId }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun saveStudyPlan(plan: StudyPlan): Result<String> = mutex.withLock {
        val id = newId()
        val now = nowTs()
        plansFlow.value = listOf(plan.copy(id = id, userId = "guest", createdAt = now, updatedAt = now)) + plansFlow.value
        persistToDisk()
        Result.success(id)
    }

    override suspend fun updateStudyPlanProgress(
        planId: String,
        completedTasks: Long,
        totalTasks: Long
    ): Result<Unit> = mutex.withLock {
        plansFlow.value = plansFlow.value.map {
            if (it.id == planId) it.copy(completedTasks = completedTasks, totalTasks = totalTasks, updatedAt = nowTs())
            else it
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun deleteStudyPlan(planId: String): Result<Unit> = mutex.withLock {
        plansFlow.value = plansFlow.value.filterNot { it.id == planId }
        persistToDisk()
        Result.success(Unit)
    }
}
