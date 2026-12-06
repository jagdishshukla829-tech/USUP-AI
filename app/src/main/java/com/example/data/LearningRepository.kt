package com.example.data

import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.QuizAttempt
import com.example.model.StudyNote
import com.example.model.StudyPlan
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface LearningRepository {
    val isCloudBacked: Boolean

    fun observeProfile(): Flow<UserProfile?>
    fun observeConversations(): Flow<List<Conversation>>
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>
    fun observeQuizzes(): Flow<List<QuizAttempt>>
    fun observeNotes(): Flow<List<StudyNote>>
    fun observeStudyPlans(): Flow<List<StudyPlan>>

    suspend fun ensureProfile(defaultDisplayName: String, defaultGradeLevel: String = "Class 10"): Result<Unit>
    suspend fun updateProfile(profile: UserProfile): Result<Unit>
    suspend fun incrementQuestionsAsked(): Result<Unit>
    suspend fun incrementQuizzesCompleted(): Result<Unit>

    suspend fun createConversation(
        title: String,
        subject: String,
        mode: String
    ): Result<String>

    suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit>
    suspend fun deleteConversation(conversationId: String): Result<Unit>
    suspend fun clearConversation(conversationId: String): Result<Unit>

    suspend fun addMessage(
        conversationId: String,
        role: String,
        text: String,
        hasAttachment: Boolean = false,
        attachmentName: String? = null
    ): Result<String>

    suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit>

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit>

    suspend fun createQuizAttempt(attempt: QuizAttempt): Result<String>
    suspend fun completeQuizAttempt(
        quizId: String,
        score: Long,
        feedbackSummary: String,
        weakTopics: List<String>
    ): Result<Unit>
    suspend fun deleteQuizAttempt(quizId: String): Result<Unit>

    suspend fun saveNote(note: StudyNote): Result<String>
    suspend fun updateNote(noteId: String, title: String, subject: String, content: String): Result<Unit>
    suspend fun deleteNote(noteId: String): Result<Unit>

    suspend fun saveStudyPlan(plan: StudyPlan): Result<String>
    suspend fun updateStudyPlanProgress(planId: String, completedTasks: Long, totalTasks: Long): Result<Unit>
    suspend fun deleteStudyPlan(planId: String): Result<Unit>
}
