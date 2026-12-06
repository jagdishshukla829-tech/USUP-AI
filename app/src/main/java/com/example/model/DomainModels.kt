package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromName(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class PreferredLanguage(val label: String) {
    ENGLISH("English"),
    HINDI("Hindi"),
    HINGLISH("Hinglish");

    companion object {
        fun fromLabel(raw: String?): PreferredLanguage =
            entries.firstOrNull { it.label == raw } ?: ENGLISH
    }
}

enum class ExplanationStyle(val label: String) {
    STEP_BY_STEP("Step-by-Step"),
    SIMPLE_VISUAL("Simple & Visual"),
    CONCISE_EXAM("Concise Exam-Ready"),
    DEEP_CONCEPTUAL("Deep Conceptual");

    companion object {
        fun fromLabel(raw: String?): ExplanationStyle =
            entries.firstOrNull { it.label == raw } ?: STEP_BY_STEP
    }
}

enum class QuizDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

enum class SmartToolType(val label: String, val firestoreValue: String) {
    NOTES("Notes Generator", "Notes"),
    SUMMARY("AI Summarizer", "Summary"),
    TRANSLATION("AI Translator", "Translation"),
    WRITING("Writing Assistant", "Writing"),
    CODE("Coding Assistant", "Code");

    companion object {
        fun fromFirestore(raw: String?): SmartToolType =
            entries.firstOrNull { it.firestoreValue == raw } ?: NOTES
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Student",
    val gradeLevel: String = "Class 10",
    val preferredLanguage: String = PreferredLanguage.ENGLISH.label,
    val explanationStyle: String = ExplanationStyle.STEP_BY_STEP.label,
    val subjects: List<String> = listOf("Mathematics", "Science", "English"),
    val dailyGoalMinutes: Long = 45L,
    val totalQuizzesCompleted: Long = 0L,
    val totalQuestionsAsked: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Learning Chat",
    val subject: String = "General",
    val mode: String = "Chat",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user", // "user" or "model"
    val text: String = "",
    val hasAttachment: Boolean = false,
    val attachmentName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val gradeLevel: String = "Class 10",
    val difficulty: String = QuizDifficulty.MEDIUM.label,
    val totalQuestions: Long = 5L,
    val score: Long = 0L,
    val feedbackSummary: String = "",
    val weakTopics: List<String> = emptyList(),
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val toolType: String = SmartToolType.NOTES.firestoreValue,
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val examOrGoal: String = "",
    val dailyHours: Long = 2L,
    val scheduleText: String = "",
    val completedTasks: Long = 0L,
    val totalTasks: Long = 7L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GeneratedQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val topicTag: String
)

data class GeneratedQuiz(
    val title: String,
    val questions: List<GeneratedQuizQuestion>
)

data class AttachmentPayload(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
    val extractedText: String? = null,
    val isImage: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AttachmentPayload) return false
        return name == other.name && mimeType == other.mimeType && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}
