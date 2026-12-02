package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOut
import com.example.data.remote.OpenAiRepository
import com.example.localization.AppLanguage
import com.example.localization.LanguagePreferences
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainChatScreen
import com.example.ui.screens.YuusufSplashScreen
import com.example.ui.theme.YuusufAiTheme
import com.example.ui.viewmodel.YuusufViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YuusufAiTheme {
                YuusufAppRoot()
            }
        }
    }
}

@Composable
private fun YuusufAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val languagePreferences = remember(context) { LanguagePreferences(context.applicationContext) }
    val selectedLanguage by languagePreferences.languageFlow.collectAsStateWithLifecycle(
        initialValue = AppLanguage.ENGLISH
    )

    var showSplash by remember { mutableStateOf(true) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    Crossfade(targetState = showSplash, label = "splash_transition") { splashActive ->
        if (splashActive) {
            YuusufSplashScreen(onFinished = { showSplash = false })
        } else {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    selectedLanguage = selectedLanguage,
                    onSelectLanguage = { lang ->
                        scope.launch { languagePreferences.setLanguage(lang) }
                    },
                    onAuthSuccess = {}
                )
            } else {
                val uid = user.uid
                key(uid) {
                    val chatViewModel: YuusufViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                val databaseId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(databaseId)
                                YuusufViewModel(
                                    chatRepository = ChatRepository(db),
                                    openAiRepository = OpenAiRepository(),
                                    languagePreferences = LanguagePreferences(app),
                                    currentUser = user
                                )
                            }
                        }
                    )
                    MainChatScreen(
                        viewModel = chatViewModel,
                        currentUser = user,
                        onSignOut = {
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        }
                    )
                }
            }
        }
    }
}
