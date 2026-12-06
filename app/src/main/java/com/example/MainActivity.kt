package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.UsupAiRepository
import com.example.data.FirestoreLearningRepository
import com.example.data.LocalLearningRepository
import com.example.data.PreferencesManager
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutFromFirebase
import com.example.model.ThemePreference
import com.example.ui.UsupAppShell
import com.example.ui.UsupViewModel
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.UsupAiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModel, or Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            UsupAppRoot()
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun UsupAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    val prefs = remember(context) { PreferencesManager(context.applicationContext) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val isGuestMode by prefs.isGuestMode
        .collectAsStateWithLifecycle(initialValue = false)
    val quickName by prefs.quickStudentName
        .collectAsStateWithLifecycle(initialValue = "Student")
    val quickGrade by prefs.quickStudentGrade
        .collectAsStateWithLifecycle(initialValue = "Class 10")
    val themePreference by prefs.themePreference
        .collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)

    val useDarkTheme = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    // Attempt silent Google sign-in once on startup when not already signed in
    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    scope.launch { prefs.setGuestMode(false) }
                },
                onUnauthenticated = { /* Stay on Welcome or Passwordless Local */ }
            )
        }
    }

    UsupAiTheme(darkTheme = useDarkTheme) {
        Surface {
            val user = currentUser
            if (user == null && !isGuestMode) {
                WelcomeScreen(
                    onGoogleSignInSuccess = {
                        scope.launch { prefs.setGuestMode(false) }
                    },
                    onPasswordlessQuickLogin = { name, grade ->
                        scope.launch {
                            prefs.enterPasswordlessQuickLogin(name, grade)
                        }
                    }
                )
            } else {
                val sessionKey = user?.uid ?: "guest_local"
                key(sessionKey) {
                    val viewModel: UsupViewModel = viewModel(
                        key = sessionKey,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                val repository = if (user != null) {
                                    val dbId = app.getString(R.string.firestore_database_id)
                                    val db = FirebaseFirestore.getInstance(dbId)
                                    FirestoreLearningRepository(db = db, userId = user.uid)
                                } else {
                                    LocalLearningRepository(app)
                                }
                                UsupViewModel(
                                    repository = repository,
                                    aiRepository = UsupAiRepository(),
                                    defaultDisplayName = user?.displayName ?: quickName,
                                    defaultGradeLevel = quickGrade
                                )
                            }
                        }
                    )

                    UsupAppShell(
                        viewModel = viewModel,
                        userEmail = user?.email,
                        themePreference = themePreference,
                        onThemeChange = { pref ->
                            scope.launch { prefs.setThemePreference(pref) }
                        },
                        onGoogleSignInSuccess = {
                            scope.launch { prefs.setGuestMode(false) }
                        },
                        onSignOut = {
                            scope.launch { prefs.setGuestMode(false) }
                            signOutFromFirebase(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }
}
