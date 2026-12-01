package com.quickrevive.app.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.quickrevive.app.feature.chat.ChatScreen
import com.quickrevive.app.feature.chats.ChatsScreen
import com.quickrevive.app.feature.deleted.DeletedScreen
import com.quickrevive.app.feature.onboarding.OnboardingScreen
import com.quickrevive.app.feature.onboarding.rememberCaptureStatus
import com.quickrevive.app.feature.settings.SettingsScreen
import com.quickrevive.app.feature.update.UpdatePrompt
import com.quickrevive.app.ui.appContainer
import com.quickrevive.app.ui.theme.QrColors

private object Routes {
    const val DELETED = "deleted"
    const val CHATS = "chats"
    const val SETTINGS = "settings"
    const val SETUP = "setup"
    const val CHAT = "chat"

    fun chat(name: String) = "$CHAT/${Uri.encode(name)}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.CHATS, "Conversas", Icons.Rounded.Forum),
    Tab(Routes.DELETED, "Apagadas", Icons.Rounded.AutoDelete),
    Tab(Routes.SETTINGS, "Ajustes", Icons.Rounded.Settings),
)

private fun NavHostController.goToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun QuickReviveRoot() {
    val status = rememberCaptureStatus()
    // O passo a passo aparece enquanto a captura estiver desligada, até o usuário dispensar nesta sessão.
    var setupDismissed by rememberSaveable { mutableStateOf(false) }

    if (!status.listenerEnabled && !setupDismissed) {
        Box(Modifier.fillMaxSize()) {
            OnboardingScreen(onSkip = { setupDismissed = true })
            UpdatePrompt(Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    } else {
        MainShell()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainShell() {
    val container = appContainer()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val pendingChat by container.pendingOpenChat.collectAsStateWithLifecycle()

    // Toque na notificação "Fulano apagou uma mensagem": abre a conversa.
    LaunchedEffect(pendingChat) {
        val chat = pendingChat ?: return@LaunchedEffect
        container.pendingOpenChat.value = null
        nav.navigate(Routes.chat(chat)) { launchSingleTop = true }
    }

    val showBar = tabs.any { it.route == currentRoute }

    Scaffold(
        containerColor = QrColors.Background,
        // O Scaffold põe este espaço logo acima da barra de abas: é onde aparece o aviso de atualização.
        snackbarHost = { UpdatePrompt() },
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = QrColors.Surface, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { nav.goToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = QrColors.Text,
                                selectedTextColor = QrColors.Accent,
                                indicatorColor = QrColors.AccentDeep,
                                unselectedIconColor = QrColors.TextDim,
                                unselectedTextColor = QrColors.TextDim,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.CHATS,
            // Consome os insets já aplicados, para telas com statusBarsPadding não somarem duas vezes.
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Routes.DELETED) {
                DeletedScreen(
                    onOpenChat = { nav.navigate(Routes.chat(it)) { launchSingleTop = true } },
                    onOpenSetup = { nav.navigate(Routes.SETUP) { launchSingleTop = true } },
                )
            }
            composable(Routes.CHATS) {
                ChatsScreen(
                    onOpenChat = { nav.navigate(Routes.chat(it)) { launchSingleTop = true } },
                    onOpenSetup = { nav.navigate(Routes.SETUP) { launchSingleTop = true } },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(onOpenSetup = { nav.navigate(Routes.SETUP) { launchSingleTop = true } })
            }
            composable(Routes.SETUP) {
                OnboardingScreen(onSkip = { nav.popBackStack() })
            }
            composable(
                route = "${Routes.CHAT}/{name}",
                arguments = listOf(navArgument("name") { type = NavType.StringType }),
            ) { entry ->
                ChatScreen(
                    chat = entry.arguments?.getString("name").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}
