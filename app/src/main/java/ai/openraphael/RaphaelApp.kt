package ai.openraphael

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

private data class Destination(val route: String, val label: String)

private val destinations = listOf(
    Destination("home", "Home"),
    Destination("chat", "Chat"),
    Destination("operator", "Operator"),
    Destination("voice", "Voice"),
    Destination("memory", "Memory"),
    Destination("settings", "Settings")
)

@Composable
fun RaphaelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF42D9FF),
            secondary = Color(0xFF7AAFFF),
            background = Color(0xFF07111F),
            surface = Color(0xFF101E30)
        ),
        content = content
    )
}

@Composable
fun RaphaelApp(configRepository: ConfigRepository) {
    val config by configRepository.config.collectAsState(initial = AppConfig())
    val navController = rememberNavController()
    var pendingVoiceText by remember { mutableStateOf("") }
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                destinations.forEach { destination ->
                    val icon = when (destination.route) {
                        "home" -> Icons.Default.Home
                        "chat" -> Icons.Default.Chat
                        "operator" -> Icons.Default.Assignment
                        "voice" -> Icons.Default.RecordVoiceOver
                        "memory" -> Icons.Default.Bookmark
                        else -> Icons.Default.Settings
                    }
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, contentDescription = destination.label) },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") { HomeScreen(config.displayName) }
            composable("chat") { CloudChatScreen(initialDraft = pendingVoiceText, onDraftConsumed = { pendingVoiceText = "" }) }
            composable("operator") { OperatorScreen(onOpenAndroidActions = { navController.navigate("android-actions") }) }
            composable("android-actions") { AndroidActionsScreen() }
            composable("voice") {
                VoiceOperatorScreen { text ->
                    pendingVoiceText = text
                    navController.navigate("chat") { launchSingleTop = true }
                }
            }
            composable("memory") { MemoryScreen() }
            composable("settings") { ProviderCenterScreen() }
        }
    }
}

@Composable
private fun HomeScreen(displayName: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Text("OPENRAPHAEL", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text("Your AI operator.", style = MaterialTheme.typography.headlineLarge, color = Color.White)
        Spacer(Modifier.height(8.dp))
        Text("$displayName foundation is ready.", color = Color(0xFFB7C7D9))
        Spacer(Modifier.height(24.dp))
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Core architecture initialized", color = Color.White)
            }
        }
    }
}
