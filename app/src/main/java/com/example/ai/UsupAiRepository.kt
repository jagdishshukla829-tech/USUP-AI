package com.example.ai

import android.graphics.BitmapFactory
import android.util.Log
import com.example.model.AttachmentPayload
import com.example.model.ChatMessage
import com.example.model.GeneratedQuiz
import com.example.model.GeneratedQuizQuestion
import com.example.model.QuizDifficulty
import com.example.model.SmartToolType
import com.example.model.UserProfile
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

private const val TAG = "UsupAiRepo"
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
    "deadline exceeded"
)

class UsupAiRepository {

    private val quizSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short descriptive title for the quiz"),
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Clear multiple-choice question"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 answer choices"
                            ),
                            "correctIndex" to Schema.integer(description = "Zero-based index (0..3) of the correct option"),
                            "explanation" to Schema.string(description = "Clear student-friendly step-by-step explanation of why the answer is right"),
                            "topicTag" to Schema.string(description = "Short topic tag for weak-area tracking")
                        )
                    ),
                    description = "List of generated multiple-choice questions"
                )
            )
        )
    }

    private fun buildSystemInstruction(
        profile: UserProfile?,
        subject: String,
        mode: String
    ): Content {
        val name = profile?.displayName?.ifBlank { "Student" } ?: "Student"
        val grade = profile?.gradeLevel?.ifBlank { "High School" } ?: "High School"
        val language = profile?.preferredLanguage?.ifBlank { "English" } ?: "English"
        val style = profile?.explanationStyle?.ifBlank { "Step-by-Step" } ?: "Step-by-Step"

        val prompt = """
            You are U S U P AI ("Learn More. Think Better. Grow Smarter."), an intelligent, patient, and encouraging educational AI companion for students.
            
            Student Context:
            - Name: $name
            - Grade / Level: $grade
            - Preferred Language: $language (Understand English, Hindi, and Hinglish seamlessly; reply primarily in $language unless the student asks in another language)
            - Preferred Teaching Style: $style
            - Active Subject Focus: $subject
            - Active Mode: $mode
            
            Pedagogical & Formatting Rules:
            1. Explain difficult concepts clearly in age-appropriate, supportive language. Encourage understanding rather than blind copying.
            2. For Mathematics & Science: show every calculation step-by-step, state formulas clearly, and explain why each formula applies.
            3. Use clean markdown-style headings, bullet points, numbered steps, and structured tables when helpful.
            4. Correct misconceptions politely and constructively.
            5. Never fabricate facts, exam dates, or citations. If uncertain or if an image/document is unclear, state that honestly.
            6. Keep explanations focused, well-paced, and easy to read on mobile screens.
        """.trimIndent()
        return content("system") { text(prompt) }
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private fun createStructuredQuizModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = quizSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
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

    fun streamChatReply(
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        attachment: AttachmentPayload?,
        profile: UserProfile?,
        subject: String,
        mode: String,
        conciseMode: Boolean = false
    ): Flow<String> = flow {
        val sys = buildSystemInstruction(profile, subject, mode)
        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)

        val history = historyMessages
            .filter { it.text.isNotBlank() }
            .takeLast(20)
            .map { msg ->
                content(if (msg.role == "model") "model" else "user") {
                    text(msg.text)
                }
            }

        val finalPromptText = buildString {
            if (conciseMode) {
                append("[Student requested a short, concise answer]\n")
            }
            if (attachment != null && !attachment.extractedText.isNullOrBlank()) {
                append("Attached document (${attachment.name}):\n")
                append(attachment.extractedText.take(24000))
                append("\n\n")
            }
            append(userPrompt)
        }

        val turnContent = content("user") {
            if (attachment != null && attachment.isImage) {
                val bitmap = BitmapFactory.decodeByteArray(attachment.bytes, 0, attachment.bytes.size)
                if (bitmap != null) {
                    image(bitmap)
                }
            } else if (attachment != null && attachment.mimeType == "application/pdf") {
                inlineData(attachment.bytes, "application/pdf")
            }
            text(finalPromptText)
        }

        val accumulated = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            accumulated.clear()
            val chat = model.startChat(history = history)
            chat.sendMessageStream(turnContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("The AI returned an empty response. Please try rephrasing your question.")
        }
    }

    fun streamSmartTool(
        toolType: SmartToolType,
        topicOrInput: String,
        subject: String,
        targetLanguage: String,
        profile: UserProfile?
    ): Flow<String> = flow {
        val sys = buildSystemInstruction(profile, subject, toolType.label)
        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)

        val prompt = when (toolType) {
            SmartToolType.NOTES ->
                "Create clean, well-organized revision notes on the topic: \"$topicOrInput\" for subject $subject. Include Key Concepts, Important Formulas/Definitions, Real-world Examples, and Quick Revision Takeaways."
            SmartToolType.SUMMARY ->
                "Summarize the following educational content clearly for a student. Provide a 2-sentence Overview, Bullet Key Points, and Important Terms:\n\n$topicOrInput"
            SmartToolType.TRANSLATION ->
                "Translate the following text into $targetLanguage and also provide a brief student-friendly explanation of key idioms or difficult words:\n\n$topicOrInput"
            SmartToolType.WRITING ->
                "Assist the student with this writing task ($topicOrInput). Provide a well-structured, original draft with an engaging opening, clear body paragraphs, strong conclusion, and 3 quick writing tips."
            SmartToolType.CODE ->
                "Explain and demonstrate this programming concept or problem for a student: \"$topicOrInput\". Include clean code, line-by-line explanation, time/space intuition, and a practice tip."
        }

        val accumulated = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            accumulated.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Unable to generate content right now. Please try again.")
        }
    }

    fun streamStudyPlan(
        examOrGoal: String,
        subjects: String,
        dailyHours: Int,
        daysCount: Int,
        profile: UserProfile?
    ): Flow<String> = flow {
        val sys = buildSystemInstruction(profile, subjects, "AI Study Planner")
        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)

        val prompt = """
            Create a realistic, balanced $daysCount-day study plan for a student.
            - Target Exam / Goal: $examOrGoal
            - Subjects to cover: $subjects
            - Daily available time: $dailyHours hours/day
            
            Include daily time blocks, short breaks, active recall / practice quiz slots, and revision milestones. Format clearly by Day 1..Day $daysCount with actionable checklist items.
        """.trimIndent()

        val accumulated = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            accumulated.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Unable to generate study plan right now.")
        }
    }

    suspend fun generateQuiz(
        topic: String,
        subject: String,
        gradeLevel: String,
        difficulty: QuizDifficulty,
        questionCount: Int,
        profile: UserProfile?
    ): GeneratedQuiz {
        val sys = buildSystemInstruction(profile, subject, "Exam Preparation & Quiz Generator")
        val primary = createStructuredQuizModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val fallback = createStructuredQuizModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)

        val prompt = """
            Generate a $questionCount-question multiple-choice practice quiz.
            - Topic: $topic
            - Subject: $subject
            - Student Level: $gradeLevel
            - Difficulty: ${difficulty.label}
            
            Each question must have exactly 4 distinct options, a valid correctIndex (0 to 3), a clear educational explanation, and a concise topicTag.
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Quiz generator returned an empty response.")
        }

        val json = JSONObject(rawJson)
        val title = json.optString("title", "$subject: $topic").ifBlank { "$subject: $topic" }
        val qArr = json.getJSONArray("questions")
        val parsedQuestions = (0 until qArr.length()).map { idx ->
            val qObj = qArr.getJSONObject(idx)
            val optsArr = qObj.getJSONArray("options")
            val opts = (0 until optsArr.length()).map { oIdx -> optsArr.getString(oIdx) }
            val safeOpts = if (opts.size >= 4) opts.take(4) else opts + List(4 - opts.size) { "Option ${it + 1}" }
            GeneratedQuizQuestion(
                question = qObj.getString("question"),
                options = safeOpts,
                correctIndex = qObj.optInt("correctIndex", 0).coerceIn(0, 3),
                explanation = qObj.optString("explanation", ""),
                topicTag = qObj.optString("topicTag", topic).take(60)
            )
        }
        if (parsedQuestions.isEmpty()) {
            throw IllegalStateException("No quiz questions were generated. Please try again.")
        }
        return GeneratedQuiz(title = title.take(120), questions = parsedQuestions)
    }

    suspend fun generateQuizFeedback(
        quizTitle: String,
        subject: String,
        score: Int,
        total: Int,
        weakTopics: List<String>,
        profile: UserProfile?
    ): String {
        val sys = buildSystemInstruction(profile, subject, "Exam Evaluator")
        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)

        val prompt = """
            A student just completed the quiz "$quizTitle" ($subject) scoring $score out of $total.
            Topics missed: ${if (weakTopics.isEmpty()) "None! All topics mastered." else weakTopics.joinToString(", ")}.
            Write concise, encouraging constructive feedback (max 3-4 sentences) highlighting strengths and next study steps.
        """.trimIndent()

        return try {
            val buffer = StringBuilder()
            runWithFallback(primary, fallback) { model ->
                buffer.clear()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
            }
            buffer.toString().trim().ifBlank {
                "You scored $score/$total on $quizTitle. Review the explanations below to strengthen your concepts!"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Feedback generation fallback", e)
            "You scored $score/$total on $quizTitle. Review the explanations below to strengthen your concepts!"
        }
    }
}
