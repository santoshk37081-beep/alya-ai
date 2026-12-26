package com.Lia.assistant

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.fx.ListeningEdgeGlow
import com.Lia.assistant.ui.screens.AboutScreen
import com.Lia.assistant.ui.screens.DebugScreen
import com.Lia.assistant.ui.screens.HistoryScreen
import com.Lia.assistant.ui.screens.HomeScreen
import com.Lia.assistant.ui.screens.OnboardingScreen
import com.Lia.assistant.ui.screens.OrbStyleScreen
import com.Lia.assistant.ui.screens.PermissionsScreen
import com.Lia.assistant.ui.screens.PersonalityScreen
import com.Lia.assistant.ui.screens.PrivacyScreen
import com.Lia.assistant.ui.screens.ProfileScreen
import com.Lia.assistant.ui.screens.QuickActionsScreen
import com.Lia.assistant.ui.screens.SettingsScreen
import com.Lia.assistant.ui.screens.VoiceScreen
import com.Lia.assistant.ui.screens.chat.ChatScreen
import com.Lia.assistant.ui.screens.forge.ForgeScreen
import com.Lia.assistant.ui.screens.splash.LiaSplash3D
import com.Lia.assistant.ui.screens.splash.SplashSession
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.NovaTheme
import com.Lia.assistant.ui.theme.depthSurface
import com.Lia.assistant.ui.theme.nightSky
import com.Lia.assistant.voice.VoiceSessionManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleForgeIntent(intent)

        setContent {
            val appState = remember { NovaAppState(applicationContext) }
            var showSplash by remember { mutableStateOf(!SplashSession.played) }
            val voiceState by VoiceSessionManager.state.collectAsState()
            val voiceActive by VoiceSessionManager.isActive.collectAsState()

            NovaTheme(mode = appState.themeMode, reducedMotion = appState.reducedMotion) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nightSky()
                ) {
                    NovaApp(appState = appState)
                    if (showSplash) {
                        LiaSplash3D(
                            assistantName = appState.assistantName,
                            onFinished = { showSplash = false }
                        )
                    }
                    ListeningEdgeGlow(
                        state = voiceState,
                        active = voiceActive
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleForgeIntent(intent)
    }

    private fun handleForgeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ForgeController.EXTRA_OPEN_FORGE, false) == true) {
            ForgeController.requestOpen()
        }
    }
}

@Composable
private fun NovaApp(appState: NovaAppState) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val pendingForge by ForgeController.pendingOpen.collectAsState()

    val bottomRoutes = remember { setOf("home", "chat", "history", "settings") }
    val showBottomBar = currentRoute in bottomRoutes

    LaunchedEffect(pendingForge) {
        if (pendingForge) {
            ForgeController.consumePendingOpen()
            navController.navigate("forge") {
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBottomBar) {
                LiaBottomNavigation(
                    currentRoute = currentRoute,
                    appState = appState,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenVoice = {
                        navController.navigate("voice") { launchSingleTop = true }
                    }
                )
            }
        }
    ) { _ ->
        CompositionLocalProvider(
            LocalBottomBarInset provides if (showBottomBar) 92.dp else 0.dp
        ) {
            NavHost(
                navController = navController,
                startDestination = if (appState.hasOnboarded) "home" else "onboarding",
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                composable("onboarding") {
                    OnboardingScreen(
                        appState = appState,
                        onDone = {
                            navController.navigate("home") {
                                popUpTo("onboarding") { inclusive = true }
                            }
                        }
                    )
                }
                composable("home") {
                    HomeScreen(
                        appState = appState,
                        onOpenVoice = { navController.navigate("voice") { launchSingleTop = true } },
                        onOpenChat = { navController.navigate("chat") { launchSingleTop = true } },
                        onOpenProfile = { navController.navigate("profile") },
                        onOpenQuickActions = { navController.navigate("quick_actions") },
                        onOpenSettings = { navController.navigate("settings") }
                    )
                }
                composable("voice") {
                    VoiceScreen(
                        appState = appState,
                        onClose = { navController.popBackStack() }
                    )
                }
                composable("chat") {
                    ChatScreen(
                        appState = appState,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("history") {
                    HistoryScreen(appState = appState)
                }
                composable("quick_actions") {
                    QuickActionsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenVoice = { navController.navigate("voice") },
                        onOpenChat = { navController.navigate("chat") },
                        onOpenPermissions = { navController.navigate("permissions") }
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        appState = appState,
                        onOpenPersonality = { navController.navigate("personality") },
                        onOpenOrbStyle = { navController.navigate("orb_style") },
                        onOpenPermissions = { navController.navigate("permissions") },
                        onOpenProfile = { navController.navigate("profile") },
                        onOpenPrivacy = { navController.navigate("privacy") },
                        onOpenAbout = { navController.navigate("about") },
                        onOpenDebug = { navController.navigate("debug") }
                    )
                }
                composable("personality") {
                    PersonalityScreen(appState = appState, onBack = { navController.popBackStack() })
                }
                composable("orb_style") {
                    OrbStyleScreen(appState = appState, onBack = { navController.popBackStack() })
                }
                composable("permissions") {
                    PermissionsScreen(onBack = { navController.popBackStack() })
                }
                composable("profile") {
                    ProfileScreen(appState = appState, onBack = { navController.popBackStack() })
                }
                composable("privacy") {
                    PrivacyScreen(onBack = { navController.popBackStack() })
                }
                composable("about") {
                    AboutScreen(appState = appState, onBack = { navController.popBackStack() })
                }
                composable("debug") {
                    DebugScreen(onBack = { navController.popBackStack() })
                }
                composable("forge") {
                    ForgeScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

@Composable
private fun LiaBottomNavigation(
    currentRoute: String?,
    appState: NovaAppState,
    onNavigate: (String) -> Unit,
    onOpenVoice: () -> Unit
) {
    val c = LocalNovaColors.current
    val voiceState by VoiceSessionManager.state.collectAsState()
    val amp by VoiceSessionManager.amplitude.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = NovaSpacing.md, vertical = NovaSpacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .depthSurface(shape = NovaShapes.pill, elevation = 14.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onNavigate("home") }, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Rounded.Home,
                    contentDescription = "Home",
                    tint = if (currentRoute == "home") c.accent else c.textSecondary
                )
            }
            IconButton(onClick = { onNavigate("chat") }, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "Chat",
                    tint = if (currentRoute == "chat") c.accent else c.textSecondary
                )
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clickable(onClick = onOpenVoice),
                contentAlignment = Alignment.Center
            ) {
                LiaOrb3D(
                    state = if (voiceState == NovaOrbState.IDLE) NovaOrbState.IDLE else voiceState,
                    style = appState.orbStyle,
                    size = 50.dp,
                    amplitude = amp,
                    assistantName = appState.assistantName
                )
            }
            IconButton(onClick = { onNavigate("history") }, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = "History",
                    tint = if (currentRoute == "history") c.accent else c.textSecondary
                )
            }
            IconButton(onClick = { onNavigate("settings") }, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = if (currentRoute == "settings") c.accent else c.textSecondary
                )
            }
        }
    }
}
