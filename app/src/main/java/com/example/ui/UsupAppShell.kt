package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.SmartToolType
import com.example.model.ThemePreference
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LearnModeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartStudioScreen
import com.example.ui.screens.StudyPlannerScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsupAppShell(
    viewModel: UsupViewModel,
    userEmail: String?,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onGoogleSignInSuccess: () -> Unit,
    onSignOut: () -> Unit
) {
    var currentDestination by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var selectedSmartTool by remember { mutableStateOf(SmartToolType.NOTES) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val quizzesState by viewModel.quizzesState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val plansState by viewModel.plansState.collectAsStateWithLifecycle()

    val activeSubject by viewModel.activeSubject.collectAsStateWithLifecycle()
    val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
    val conciseMode by viewModel.conciseMode.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGeneratingChat by viewModel.isGeneratingChat.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()

    val quizSession by viewModel.quizSession.collectAsStateWithLifecycle()
    val toolOutput by viewModel.toolOutput.collectAsStateWithLifecycle()
    val isGeneratingTool by viewModel.isGeneratingTool.collectAsStateWithLifecycle()
    val toolError by viewModel.toolError.collectAsStateWithLifecycle()

    val plannerOutput by viewModel.plannerOutput.collectAsStateWithLifecycle()
    val isGeneratingPlan by viewModel.isGeneratingPlan.collectAsStateWithLifecycle()
    val plannerError by viewModel.plannerError.collectAsStateWithLifecycle()

    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    if (currentDestination != AppDestination.DASHBOARD) {
        BackHandler {
            currentDestination = AppDestination.DASHBOARD
        }
    }

    val primaryNavItems = listOf(
        AppDestination.DASHBOARD to Icons.Default.Dashboard,
        AppDestination.CHAT to Icons.AutoMirrored.Filled.Chat,
        AppDestination.LEARN to Icons.Default.School,
        AppDestination.QUIZ to Icons.Default.Quiz,
        AppDestination.TOOLS to Icons.Default.EditNote
    )

    val allDrawerItems: List<Pair<AppDestination, ImageVector>> = listOf(
        AppDestination.DASHBOARD to Icons.Default.Dashboard,
        AppDestination.CHAT to Icons.AutoMirrored.Filled.Chat,
        AppDestination.LEARN to Icons.Default.School,
        AppDestination.QUIZ to Icons.Default.Quiz,
        AppDestination.TOOLS to Icons.Default.EditNote,
        AppDestination.PLANNER to Icons.Default.CalendarMonth,
        AppDestination.HISTORY to Icons.Default.History,
        AppDestination.PROFILE to Icons.Default.Person,
        AppDestination.SETTINGS to Icons.Default.Settings,
        AppDestination.ABOUT to Icons.Default.Info
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_usup_emblem),
                            contentDescription = "U S U P AI Emblem",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column {
                            Text(
                                text = "U S U P AI",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Learn More. Think Better.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    allDrawerItems.forEach { (dest, icon) ->
                        NavigationDrawerItem(
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(dest.label) },
                            selected = currentDestination == dest,
                            onClick = {
                                currentDestination = dest
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = currentDestination.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "U S U P AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { currentDestination = AppDestination.PROFILE },
                                modifier = Modifier.testTag("topbar_profile_button")
                            ) {
                                Icon(Icons.Default.Person, contentDescription = "Student Profile")
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar {
                            primaryNavItems.forEach { (dest, icon) ->
                                NavigationBarItem(
                                    selected = currentDestination == dest,
                                    onClick = { currentDestination = dest },
                                    icon = { Icon(icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideScreen) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.height(8.dp))
                            primaryNavItems.forEach { (dest, icon) ->
                                NavigationRailItem(
                                    selected = currentDestination == dest,
                                    onClick = { currentDestination = dest },
                                    icon = { Icon(icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 920.dp)
                        ) {
                            val profile = (profileState as? DataState.Success)?.data
                            when (currentDestination) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    profileState = profileState,
                                    conversationsState = conversationsState,
                                    quizzesState = quizzesState,
                                    plansState = plansState,
                                    isCloudBacked = viewModel.isCloudBacked,
                                    onNavigate = { currentDestination = it },
                                    onStartChatWithPreset = { subj, mode, starter ->
                                        viewModel.startNewChat(subj, mode)
                                        currentDestination = AppDestination.CHAT
                                        if (!starter.isNullOrBlank()) {
                                            viewModel.sendChatMessage(starter)
                                        }
                                    },
                                    onOpenConversation = { conv ->
                                        viewModel.selectConversation(conv)
                                        currentDestination = AppDestination.CHAT
                                    },
                                    onOpenSmartTool = { tool ->
                                        selectedSmartTool = tool
                                        currentDestination = AppDestination.TOOLS
                                    }
                                )

                                AppDestination.CHAT -> ChatScreen(
                                    messagesState = messagesState,
                                    activeSubject = activeSubject,
                                    activeMode = activeMode,
                                    conciseMode = conciseMode,
                                    pendingAttachment = pendingAttachment,
                                    streamingReply = streamingReply,
                                    isGenerating = isGeneratingChat,
                                    chatError = chatError,
                                    onSetSubjectAndMode = { s, m -> viewModel.setSubjectAndMode(s, m) },
                                    onToggleConciseMode = { viewModel.toggleConciseMode() },
                                    onAttachPayload = { viewModel.setPendingAttachment(it) },
                                    onSendMessage = { viewModel.sendChatMessage(it) },
                                    onStopGeneration = { viewModel.stopChatGeneration() },
                                    onRegenerate = { viewModel.regenerateLastResponse() },
                                    onContinue = { viewModel.continueLastResponse() },
                                    onNewChat = { viewModel.startNewChat(activeSubject, activeMode) },
                                    onClearChat = { viewModel.clearActiveConversation() },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )

                                AppDestination.LEARN -> LearnModeScreen(
                                    onStartChatWithPreset = { subj, mode, starter ->
                                        viewModel.startNewChat(subj, mode)
                                        currentDestination = AppDestination.CHAT
                                        if (!starter.isNullOrBlank()) {
                                            viewModel.sendChatMessage(starter)
                                        }
                                    },
                                    onNavigateToQuiz = { currentDestination = AppDestination.QUIZ }
                                )

                                AppDestination.QUIZ -> QuizScreen(
                                    quizSession = quizSession,
                                    quizzesState = quizzesState,
                                    defaultGrade = profile?.gradeLevel ?: "Class 10",
                                    onGenerateQuiz = { topic, subj, grade, diff, cnt ->
                                        viewModel.generateQuiz(topic, subj, grade, diff, cnt)
                                    },
                                    onSelectAnswer = { qIdx, oIdx -> viewModel.selectQuizAnswer(qIdx, oIdx) },
                                    onSubmitQuiz = { viewModel.submitQuiz() },
                                    onResetQuiz = { viewModel.resetQuizSession() },
                                    onDeleteQuizAttempt = { viewModel.deleteQuizAttempt(it) }
                                )

                                AppDestination.TOOLS -> SmartStudioScreen(
                                    selectedTool = selectedSmartTool,
                                    onSelectTool = { selectedSmartTool = it },
                                    toolOutput = toolOutput,
                                    isGenerating = isGeneratingTool,
                                    toolError = toolError,
                                    notesState = notesState,
                                    onRunTool = { tool, input, subj, lang ->
                                        viewModel.runSmartTool(tool, input, subj, lang)
                                    },
                                    onStopTool = { viewModel.stopSmartTool() },
                                    onSaveAsNote = { title, subj, tool, content ->
                                        viewModel.saveToolOutputAsNote(title, subj, tool, content)
                                    },
                                    onDeleteNote = { viewModel.deleteNote(it) },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )

                                AppDestination.PLANNER -> StudyPlannerScreen(
                                    plannerOutput = plannerOutput,
                                    isGenerating = isGeneratingPlan,
                                    plannerError = plannerError,
                                    plansState = plansState,
                                    onGeneratePlan = { goal, subjs, hrs, days ->
                                        viewModel.generateStudyPlan(goal, subjs, hrs, days)
                                    },
                                    onSavePlan = { title, goal, hrs, days, text ->
                                        viewModel.saveGeneratedStudyPlan(title, goal, hrs, days, text)
                                    },
                                    onAdjustProgress = { plan, delta ->
                                        viewModel.incrementPlanProgress(plan, delta)
                                    },
                                    onDeletePlan = { viewModel.deleteStudyPlan(it) }
                                )

                                AppDestination.HISTORY -> HistoryScreen(
                                    conversationsState = conversationsState,
                                    onOpenConversation = { conv ->
                                        viewModel.selectConversation(conv)
                                        currentDestination = AppDestination.CHAT
                                    },
                                    onNewChat = {
                                        viewModel.startNewChat()
                                        currentDestination = AppDestination.CHAT
                                    },
                                    onRenameConversation = { id, title ->
                                        viewModel.renameConversation(id, title)
                                    },
                                    onDeleteConversation = { id ->
                                        viewModel.deleteConversation(id)
                                    }
                                )

                                AppDestination.PROFILE -> ProfileScreen(
                                    profileState = profileState,
                                    isCloudBacked = viewModel.isCloudBacked,
                                    userEmail = userEmail,
                                    onSaveProfile = { viewModel.saveProfile(it) },
                                    onGoogleSignInSuccess = onGoogleSignInSuccess,
                                    onSignOut = onSignOut
                                )

                                AppDestination.SETTINGS -> SettingsScreen(
                                    themePreference = themePreference,
                                    onThemeChange = onThemeChange,
                                    isCloudBacked = viewModel.isCloudBacked,
                                    onNavigate = { currentDestination = it }
                                )

                                AppDestination.ABOUT -> AboutScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}
