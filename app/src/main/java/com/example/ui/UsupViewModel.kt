package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.UsupAiRepository
import com.example.data.LearningRepository
import com.example.model.AttachmentPayload
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.GeneratedQuiz
import com.example.model.QuizAttempt
import com.example.model.QuizDifficulty
import com.example.model.SmartToolType
import com.example.model.StudyNote
import com.example.model.StudyPlan
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "UsupViewModel"

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface QuizSessionState {
    data object Idle : QuizSessionState
    data object Generating : QuizSessionState
    data class Active(
        val quiz: GeneratedQuiz,
        val subject: String,
        val gradeLevel: String,
        val difficulty: QuizDifficulty,
        val selectedAnswers: Map<Int, Int> = emptyMap(),
        val submitted: Boolean = false,
        val isEvaluating: Boolean = false,
        val score: Int = 0,
        val feedback: String = ""
    ) : QuizSessionState
    data class Error(val message: String) : QuizSessionState
}

enum class AppDestination(val label: String) {
    DASHBOARD("Dashboard"),
    CHAT("AI Chat"),
    LEARN("Learn Mode"),
    QUIZ("Quiz Lab"),
    TOOLS("Smart Studio"),
    PLANNER("Study Plan"),
    HISTORY("History"),
    PROFILE("Profile"),
    SETTINGS("Settings"),
    ABOUT("About")
}

@OptIn(ExperimentalCoroutinesApi::class)
class UsupViewModel(
    private val repository: LearningRepository,
    private val aiRepository: UsupAiRepository,
    private val defaultDisplayName: String,
    private val defaultGradeLevel: String = "Class 10"
) : ViewModel() {

    val isCloudBacked: Boolean get() = repository.isCloudBacked

    private fun <T> kotlinx.coroutines.flow.Flow<T>.toDataState(
        fallbackError: String
    ): StateFlow<DataState<T>> =
        map<T, DataState<T>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(DataState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataState.Loading
            )

    val profileState: StateFlow<DataState<UserProfile?>> =
        repository.observeProfile().toDataState("Unable to load student profile")

    val conversationsState: StateFlow<DataState<List<Conversation>>> =
        repository.observeConversations().toDataState("Unable to load conversations")

    val quizzesState: StateFlow<DataState<List<QuizAttempt>>> =
        repository.observeQuizzes().toDataState("Unable to load quiz history")

    val notesState: StateFlow<DataState<List<StudyNote>>> =
        repository.observeNotes().toDataState("Unable to load saved notes")

    val plansState: StateFlow<DataState<List<StudyPlan>>> =
        repository.observeStudyPlans().toDataState("Unable to load study plans")

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val messagesState: StateFlow<DataState<List<ChatMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    repository.observeMessages(convId)
                }
            }
            .toDataState("Unable to load messages")

    private val _activeSubject = MutableStateFlow("General")
    val activeSubject: StateFlow<String> = _activeSubject.asStateFlow()

    private val _activeMode = MutableStateFlow("Chat")
    val activeMode: StateFlow<String> = _activeMode.asStateFlow()

    private val _conciseMode = MutableStateFlow(false)
    val conciseMode: StateFlow<Boolean> = _conciseMode.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<AttachmentPayload?>(null)
    val pendingAttachment: StateFlow<AttachmentPayload?> = _pendingAttachment.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isGeneratingChat = MutableStateFlow(false)
    val isGeneratingChat: StateFlow<Boolean> = _isGeneratingChat.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _quizSession = MutableStateFlow<QuizSessionState>(QuizSessionState.Idle)
    val quizSession: StateFlow<QuizSessionState> = _quizSession.asStateFlow()

    private val _toolOutput = MutableStateFlow("")
    val toolOutput: StateFlow<String> = _toolOutput.asStateFlow()

    private val _isGeneratingTool = MutableStateFlow(false)
    val isGeneratingTool: StateFlow<Boolean> = _isGeneratingTool.asStateFlow()

    private val _toolError = MutableStateFlow<String?>(null)
    val toolError: StateFlow<String?> = _toolError.asStateFlow()

    private val _plannerOutput = MutableStateFlow("")
    val plannerOutput: StateFlow<String> = _plannerOutput.asStateFlow()

    private val _isGeneratingPlan = MutableStateFlow(false)
    val isGeneratingPlan: StateFlow<Boolean> = _isGeneratingPlan.asStateFlow()

    private val _plannerError = MutableStateFlow<String?>(null)
    val plannerError: StateFlow<String?> = _plannerError.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var chatJob: Job? = null
    private var toolJob: Job? = null
    private var planJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureProfile(defaultDisplayName, defaultGradeLevel)
        }
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? DataState.Success)?.data

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun setSubjectAndMode(subject: String, mode: String) {
        _activeSubject.value = subject
        _activeMode.value = mode
    }

    fun toggleConciseMode() {
        _conciseMode.value = !_conciseMode.value
    }

    fun setPendingAttachment(payload: AttachmentPayload?) {
        _pendingAttachment.value = payload
    }

    fun selectConversation(conversation: Conversation) {
        stopChatGeneration()
        _activeConversationId.value = conversation.id
        _activeSubject.value = conversation.subject
        _activeMode.value = conversation.mode
        _chatError.value = null
    }

    fun startNewChat(subject: String = "General", mode: String = "Chat") {
        stopChatGeneration()
        _activeConversationId.value = null
        _activeSubject.value = subject
        _activeMode.value = mode
        _pendingAttachment.value = null
        _chatError.value = null
    }

    fun sendChatMessage(promptText: String) {
        val cleanPrompt = promptText.trim()
        val attachment = _pendingAttachment.value
        if (cleanPrompt.isEmpty() && attachment == null) return
        if (_isGeneratingChat.value) return

        val effectivePrompt = if (cleanPrompt.isNotEmpty()) {
            cleanPrompt
        } else {
            "Please analyze this attached material (${attachment?.name ?: "file"}) and explain it clearly step by step."
        }

        _chatError.value = null
        _pendingAttachment.value = null
        _isGeneratingChat.value = true
        _streamingReply.value = ""

        chatJob = viewModelScope.launch {
            try {
                val existingConvId = _activeConversationId.value
                val convId = if (existingConvId.isNullOrBlank()) {
                    val autoTitle = effectivePrompt.take(48).let {
                        if (effectivePrompt.length > 48) "$it..." else it
                    }
                    repository.createConversation(
                        title = autoTitle,
                        subject = _activeSubject.value,
                        mode = _activeMode.value
                    ).getOrThrow()
                } else {
                    existingConvId
                }
                _activeConversationId.value = convId

                val historyBeforeTurn =
                    (messagesState.value as? DataState.Success)?.data.orEmpty()

                repository.addMessage(
                    conversationId = convId,
                    role = "user",
                    text = effectivePrompt,
                    hasAttachment = attachment != null,
                    attachmentName = attachment?.name
                ).getOrThrow()

                repository.incrementQuestionsAsked()

                var latestAccumulated = ""
                aiRepository.streamChatReply(
                    historyMessages = historyBeforeTurn,
                    userPrompt = effectivePrompt,
                    attachment = attachment,
                    profile = currentProfile(),
                    subject = _activeSubject.value,
                    mode = _activeMode.value,
                    conciseMode = _conciseMode.value
                ).collect { partial ->
                    latestAccumulated = partial
                    _streamingReply.value = partial
                }

                if (latestAccumulated.isNotBlank()) {
                    repository.addMessage(
                        conversationId = convId,
                        role = "model",
                        text = latestAccumulated,
                        hasAttachment = false,
                        attachmentName = null
                    )
                }
            } catch (e: CancellationException) {
                val partial = _streamingReply.value
                val convId = _activeConversationId.value
                if (!partial.isNullOrBlank() && !convId.isNullOrBlank()) {
                    // Save partial response cleanly on user stop
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        repository.addMessage(
                            conversationId = convId,
                            role = "model",
                            text = "$partial\n\n*(Stopped by student)*"
                        )
                    }
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation error", e)
                _chatError.value = e.localizedMessage ?: "Unable to reach U S U P AI right now. Please try again."
            } finally {
                _streamingReply.value = null
                _isGeneratingChat.value = false
            }
        }
    }

    fun stopChatGeneration() {
        chatJob?.cancel()
        chatJob = null
        _isGeneratingChat.value = false
        _streamingReply.value = null
    }

    fun regenerateLastResponse() {
        val convId = _activeConversationId.value ?: return
        val messages = (messagesState.value as? DataState.Success)?.data.orEmpty()
        val lastUserMsg = messages.lastOrNull { it.role == "user" } ?: return
        val lastModelMsg = messages.lastOrNull { it.role == "model" }
        if (_isGeneratingChat.value) return

        _chatError.value = null
        _isGeneratingChat.value = true
        _streamingReply.value = ""

        chatJob = viewModelScope.launch {
            try {
                val historyUpToUser = messages.takeWhile { it.id != lastUserMsg.id }
                var latestAccumulated = ""
                aiRepository.streamChatReply(
                    historyMessages = historyUpToUser,
                    userPrompt = lastUserMsg.text,
                    attachment = null,
                    profile = currentProfile(),
                    subject = _activeSubject.value,
                    mode = _activeMode.value,
                    conciseMode = _conciseMode.value
                ).collect { partial ->
                    latestAccumulated = partial
                    _streamingReply.value = partial
                }

                if (latestAccumulated.isNotBlank()) {
                    if (lastModelMsg != null && lastModelMsg.id.isNotBlank()) {
                        repository.updateMessageText(convId, lastModelMsg.id, latestAccumulated)
                    } else {
                        repository.addMessage(convId, "model", latestAccumulated)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Regenerate failed", e)
                _chatError.value = e.localizedMessage ?: "Could not regenerate response."
            } finally {
                _streamingReply.value = null
                _isGeneratingChat.value = false
            }
        }
    }

    fun continueLastResponse() {
        if (_isGeneratingChat.value) return
        sendChatMessage("Please continue your previous explanation in more detail with another example.")
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            val res = repository.renameConversation(conversationId, newTitle)
            if (res.isFailure) {
                _statusMessage.value = "Could not rename conversation."
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            val res = repository.deleteConversation(conversationId)
            if (res.isFailure) {
                _statusMessage.value = "Could not delete conversation."
            }
        }
    }

    fun clearActiveConversation() {
        val convId = _activeConversationId.value ?: return
        stopChatGeneration()
        viewModelScope.launch {
            repository.clearConversation(convId)
        }
    }

    // --- QUIZ LAB ---
    fun generateQuiz(
        topic: String,
        subject: String,
        gradeLevel: String,
        difficulty: QuizDifficulty,
        questionCount: Int
    ) {
        if (topic.isBlank()) {
            _quizSession.value = QuizSessionState.Error("Please enter a topic for your practice quiz.")
            return
        }
        viewModelScope.launch {
            _quizSession.value = QuizSessionState.Generating
            try {
                val quiz = aiRepository.generateQuiz(
                    topic = topic.trim(),
                    subject = subject,
                    gradeLevel = gradeLevel,
                    difficulty = difficulty,
                    questionCount = questionCount.coerceIn(3, 15),
                    profile = currentProfile()
                )
                _quizSession.value = QuizSessionState.Active(
                    quiz = quiz,
                    subject = subject,
                    gradeLevel = gradeLevel,
                    difficulty = difficulty
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _quizSession.value = QuizSessionState.Error(
                    e.localizedMessage ?: "Failed to generate quiz. Please check connection and try again."
                )
            }
        }
    }

    fun selectQuizAnswer(questionIndex: Int, optionIndex: Int) {
        val current = _quizSession.value as? QuizSessionState.Active ?: return
        if (current.submitted) return
        _quizSession.value = current.copy(
            selectedAnswers = current.selectedAnswers + (questionIndex to optionIndex)
        )
    }

    fun submitQuiz() {
        val current = _quizSession.value as? QuizSessionState.Active ?: return
        if (current.submitted || current.isEvaluating) return

        val questions = current.quiz.questions
        var score = 0
        val missedTopics = mutableListOf<String>()
        questions.forEachIndexed { idx, q ->
            if (current.selectedAnswers[idx] == q.correctIndex) {
                score++
            } else if (q.topicTag.isNotBlank()) {
                missedTopics.add(q.topicTag)
            }
        }
        val distinctWeak = missedTopics.distinct().take(10)

        viewModelScope.launch {
            _quizSession.value = current.copy(isEvaluating = true, score = score)
            val feedback = aiRepository.generateQuizFeedback(
                quizTitle = current.quiz.title,
                subject = current.subject,
                score = score,
                total = questions.size,
                weakTopics = distinctWeak,
                profile = currentProfile()
            )
            _quizSession.value = current.copy(
                submitted = true,
                isEvaluating = false,
                score = score,
                feedback = feedback
            )

            val attempt = QuizAttempt(
                title = current.quiz.title,
                subject = current.subject,
                gradeLevel = current.gradeLevel,
                difficulty = current.difficulty.label,
                totalQuestions = questions.size.toLong(),
                score = score.toLong(),
                feedbackSummary = feedback.take(1000),
                weakTopics = distinctWeak,
                completed = true
            )
            repository.createQuizAttempt(attempt)
            repository.incrementQuizzesCompleted()
        }
    }

    fun resetQuizSession() {
        _quizSession.value = QuizSessionState.Idle
    }

    fun deleteQuizAttempt(quizId: String) {
        viewModelScope.launch {
            repository.deleteQuizAttempt(quizId)
        }
    }

    // --- SMART TOOLS (NOTES / SUMMARIZER / TRANSLATOR / WRITING / CODING) ---
    fun runSmartTool(
        toolType: SmartToolType,
        input: String,
        subject: String,
        targetLanguage: String
    ) {
        if (input.isBlank()) {
            _toolError.value = "Please enter a topic or text first."
            return
        }
        toolJob?.cancel()
        _toolError.value = null
        _toolOutput.value = ""
        _isGeneratingTool.value = true

        toolJob = viewModelScope.launch {
            try {
                aiRepository.streamSmartTool(
                    toolType = toolType,
                    topicOrInput = input.trim(),
                    subject = subject,
                    targetLanguage = targetLanguage,
                    profile = currentProfile()
                ).collect { text ->
                    _toolOutput.value = text
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart tool failed", e)
                _toolError.value = e.localizedMessage ?: "Failed to generate content."
            } finally {
                _isGeneratingTool.value = false
            }
        }
    }

    fun stopSmartTool() {
        toolJob?.cancel()
        _isGeneratingTool.value = false
    }

    fun saveToolOutputAsNote(
        title: String,
        subject: String,
        toolType: SmartToolType,
        content: String
    ) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val res = repository.saveNote(
                StudyNote(
                    title = title.ifBlank { "${toolType.label} Note" }.take(140),
                    subject = subject,
                    toolType = toolType.firestoreValue,
                    content = content.take(32000)
                )
            )
            _statusMessage.value = if (res.isSuccess) "Saved to Study Notes!" else "Failed to save note."
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    // --- STUDY PLANNER ---
    fun generateStudyPlan(
        examOrGoal: String,
        subjects: String,
        dailyHours: Int,
        daysCount: Int
    ) {
        if (examOrGoal.isBlank()) {
            _plannerError.value = "Please enter an exam or learning goal."
            return
        }
        planJob?.cancel()
        _plannerError.value = null
        _plannerOutput.value = ""
        _isGeneratingPlan.value = true

        planJob = viewModelScope.launch {
            try {
                aiRepository.streamStudyPlan(
                    examOrGoal = examOrGoal.trim(),
                    subjects = subjects.ifBlank { "All Core Subjects" },
                    dailyHours = dailyHours.coerceIn(1, 16),
                    daysCount = daysCount.coerceIn(1, 30),
                    profile = currentProfile()
                ).collect { text ->
                    _plannerOutput.value = text
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study planner failed", e)
                _plannerError.value = e.localizedMessage ?: "Failed to generate study plan."
            } finally {
                _isGeneratingPlan.value = false
            }
        }
    }

    fun saveGeneratedStudyPlan(
        title: String,
        examOrGoal: String,
        dailyHours: Int,
        daysCount: Int,
        scheduleText: String
    ) {
        if (scheduleText.isBlank()) return
        viewModelScope.launch {
            val res = repository.saveStudyPlan(
                StudyPlan(
                    title = title.ifBlank { examOrGoal }.take(120),
                    examOrGoal = examOrGoal.take(160),
                    dailyHours = dailyHours.toLong().coerceIn(1L, 16L),
                    scheduleText = scheduleText.take(32000),
                    completedTasks = 0L,
                    totalTasks = daysCount.toLong().coerceIn(1L, 500L)
                )
            )
            _statusMessage.value = if (res.isSuccess) "Study plan saved!" else "Failed to save study plan."
        }
    }

    fun incrementPlanProgress(plan: StudyPlan, delta: Int) {
        val next = (plan.completedTasks + delta).coerceIn(0L, plan.totalTasks.coerceAtLeast(1L))
        viewModelScope.launch {
            repository.updateStudyPlanProgress(plan.id, next, plan.totalTasks)
        }
    }

    fun deleteStudyPlan(planId: String) {
        viewModelScope.launch {
            repository.deleteStudyPlan(planId)
        }
    }

    // --- STUDENT PROFILE ---
    fun saveProfile(profile: UserProfile) {
        viewModelScope.launch {
            val res = repository.updateProfile(profile)
            _statusMessage.value = if (res.isSuccess) "Profile updated!" else "Could not update profile."
        }
    }
}
