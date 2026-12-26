package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.ThemePreferences
import com.example.core.configureAppCheck
import com.example.data.ModelGateway
import com.example.data.XrnRepository
import com.example.data.signOutFromXrn
import com.example.ui.screens.AdminConsoleOverviewScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatWorkspaceScreen
import com.example.ui.screens.LandingScreen
import com.example.ui.screens.LegalScreen
import com.example.ui.screens.MemoryManagerScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.UsageDashboardScreen
import com.example.ui.theme.XrnTheme
import com.example.viewmodel.ChatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

const val ROUTE_LANDING = "landing"
const val ROUTE_AUTH = "auth"
const val ROUTE_CHAT = "chat"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_MEMORY = "memory"
const val ROUTE_USAGE = "usage"
const val ROUTE_ADMIN = "admin"
const val ROUTE_LEGAL = "legal"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before Compose UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge layout
        enableEdgeToEdge()

        setContent {
            val context = applicationContext
            val preferences = remember { ThemePreferences(context) }
            val isDarkTheme by preferences.darkThemeEnabled.collectAsStateWithLifecycle(initialValue = true)
            val scope = rememberCoroutineScope()

            XrnTheme(darkTheme = isDarkTheme) {
                XrnAppRoot(
                    preferences = preferences,
                    isDarkTheme = isDarkTheme,
                    onSetDarkTheme = { enabled ->
                        scope.launch { preferences.setDarkTheme(enabled) }
                    }
                )
            }
        }
    }
}

@Composable
private fun XrnAppRoot(
    preferences: ThemePreferences,
    isDarkTheme: Boolean,
    onSetDarkTheme: (Boolean) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        val unauthNav = rememberNavController()
        NavHost(navController = unauthNav, startDestination = ROUTE_LANDING) {
            composable(ROUTE_LANDING) {
                LandingScreen(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { onSetDarkTheme(!isDarkTheme) },
                    onGetStarted = {
                        unauthNav.navigate(ROUTE_AUTH) {
                            launchSingleTop = true
                        }
                    },
                    onOpenLegal = { unauthNav.navigate(ROUTE_LEGAL) }
                )
            }
            composable(ROUTE_AUTH) {
                AuthScreen(
                    onBackToLanding = { unauthNav.popBackStack() },
                    onOpenLegal = { unauthNav.navigate(ROUTE_LEGAL) },
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )
            }
            composable(ROUTE_LEGAL) {
                LegalScreen(onBack = { unauthNav.popBackStack() })
            }
        }
    } else {
        val uid = user.uid
        // Key entire authenticated subtree by UID so account switches tear down listeners cleanly
        key(uid) {
            AuthenticatedXrnApp(
                uid = uid,
                preferences = preferences,
                isDarkTheme = isDarkTheme,
                onSetDarkTheme = onSetDarkTheme
            )
        }
    }
}

@Composable
private fun AuthenticatedXrnApp(
    uid: String,
    preferences: ThemePreferences,
    isDarkTheme: Boolean,
    onSetDarkTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()

    val chatViewModel: ChatViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                ChatViewModel(
                    repository = XrnRepository(context.applicationContext),
                    gateway = ModelGateway(),
                    preferences = preferences
                )
            }
        }
    )

    NavHost(navController = navController, startDestination = ROUTE_CHAT) {
        composable(ROUTE_CHAT) {
            ChatWorkspaceScreen(
                viewModel = chatViewModel,
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                onOpenMemories = { navController.navigate(ROUTE_MEMORY) },
                onOpenUsage = { navController.navigate(ROUTE_USAGE) },
                onOpenAdmin = { navController.navigate(ROUTE_ADMIN) },
                onOpenLegal = { navController.navigate(ROUTE_LEGAL) }
            )
        }
        composable(ROUTE_SETTINGS) {
            ProfileSettingsScreen(
                viewModel = chatViewModel,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onSetDarkTheme,
                onBack = { navController.popBackStack() },
                onOpenLegal = { navController.navigate(ROUTE_LEGAL) },
                onSignOut = {
                    signOutFromXrn(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
        composable(ROUTE_MEMORY) {
            MemoryManagerScreen(
                viewModel = chatViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_USAGE) {
            UsageDashboardScreen(
                viewModel = chatViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_ADMIN) {
            AdminConsoleOverviewScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_LEGAL) {
            LegalScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
