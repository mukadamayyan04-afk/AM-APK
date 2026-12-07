package ai.openraphael

import androidx.compose.foundation.layout.*
import ai.openraphael.ai.AgentType
import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import kotlinx.coroutines.launch

private data class Destination(val route: String, val label: String, val feature: String)
private data class DrawerDestination(val route: String, val label: String, val feature: String, val icon: ImageVector)

private val mainDestinations = listOf(
    Destination("home", "Home", "home"),
    Destination("chat", "Chat", "chat"),
    Destination("voice", "Voice", "voice"),
    Destination("operator", "Tasks", "tasks")
)

@Composable fun RaphaelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF46DFFF), secondary = Color(0xFF7AAFFF),
            background = Color(0xFF071321), surface = Color(0xFF10243A),
            onBackground = Color.White, onSurface = Color.White
        ),
        content = content
    )
}

@Composable fun RaphaelApp(configRepository: ConfigRepository) {
    val context = LocalContext.current
    val config by configRepository.config.collectAsState(initial = AppConfig())
    val featureStore = remember { FeatureConfigStore(context) }
    val nav = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var pendingVoiceText by remember { mutableStateOf("") }
    var pendingAgent by remember { mutableStateOf(AgentType.GENERAL) }
    var featureRevision by remember { mutableIntStateOf(0) }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    val drawerDestinations = listOf(
        DrawerDestination("agents", "Agent Center", "agents", Icons.Default.Group),
        DrawerDestination("automation", "Automation & Reminders", "automation", Icons.Default.Schedule),
        DrawerDestination("memory", "Memory Center", "memory", Icons.Default.Memory),
        DrawerDestination("providers", "AI Provider Center", "providers", Icons.Default.Cloud),
        DrawerDestination("permissions", "Permissions Center", "android_actions", Icons.Default.Security),
        DrawerDestination("activity", "Activity Logs", "activity", Icons.Default.History),
        DrawerDestination("features", "Feature Configuration", "features", Icons.Default.Tune),
        DrawerDestination("prompts", "Custom Prompt Center", "prompts", Icons.Default.EditNote),
        DrawerDestination("settings", "Settings", "settings", Icons.Default.Settings),
        DrawerDestination("guide", "Quick Start Guide", "guide", Icons.Default.TipsAndUpdates)
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Color(0xFF0B1B2D), drawerContentColor = Color.White) {
                Text(
                    "OPEN RAPHAEL",
                    modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 8.dp),
                    color = Color(0xFF46DFFF), style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Assistant modules",
                    modifier = Modifier.padding(start = 24.dp, bottom = 16.dp),
                    color = Color.LightGray, style = MaterialTheme.typography.bodySmall
                )
                drawerDestinations
                    .filter {
                        it.feature == "settings" || it.feature == "providers" ||
                            it.feature == "activity" || it.feature == "features" ||
                            it.feature == "prompts" || featureStore.enabled(it.feature)
                    }
                    .forEach { destination ->
                        NavigationDrawerItem(
                            selected = route == destination.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                nav.navigate(destination.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = Color(0xFF153B54),
                                selectedIconColor = Color(0xFF46DFFF),
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.White
                            )
                        )
                    }
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Default.Menu, contentDescription = "Open navigation menu", tint = Color(0xFF46DFFF))
                    }
                    Text("OPEN RAPHAEL", color = Color(0xFF46DFFF), style = MaterialTheme.typography.titleMedium)
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF0B1B2D)) {
                    mainDestinations
                        .filter { it.route == "home" || featureStore.enabled(it.feature) }
                        .forEach { destination ->
                            val icon = when (destination.route) {
                                "home" -> Icons.Default.Home
                                "chat" -> Icons.Default.Chat
                                "voice" -> Icons.Default.RecordVoiceOver
                                else -> Icons.Default.Assignment
                            }
                            NavigationBarItem(
                                selected = route == destination.route,
                                onClick = {
                                    nav.navigate(destination.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = "Open " + destination.label) },
                                label = { Text(destination.label) }
                            )
                        }
                }
            }
        ) { padding ->
            NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
                composable("guide") { QuickStartScreen() }
                composable("home") {
                    HomeDashboard(config.displayName, context, featureRevision,
                        { nav.navigate(it) },
                        { text ->
                            pendingVoiceText = text
                            nav.navigate("chat") { launchSingleTop = true }
                        }
                    )
                }
                composable("chat") {
                    val promptStore = remember { CustomPromptStore(context) }
                    CloudChatScreen(
                        initialDraft = pendingVoiceText,
                        initialAgent = pendingAgent,
                        featureRevision = featureRevision,
                        onDraftConsumed = { pendingVoiceText = "" },
                        activeCustomPrompt = promptStore.activePrompt()?.body.orEmpty()
                    )
                }
                composable("voice") {
                    VoiceScreenWithVisualizer { text ->
                        pendingVoiceText = text
                        nav.navigate("chat") { launchSingleTop = true }
                    }
                }
                composable("operator") {
                    OperatorScreen(onOpenAndroidActions = {
                        if (featureStore.enabled("android_actions")) nav.navigate("permissions")
                    })
                }
                composable("agents") {
                    AgentCenterScreen { agent ->
                        pendingAgent = agent
                        nav.navigate("chat")
                    }
                }
                composable("automation") { AutomationCenterScreen(context) { nav.navigate("operator") } }
                composable("memory") { MemoryScreen() }
                composable("providers") { ProviderCenterScreen() }
                composable("permissions") { AndroidActionsScreen() }
                composable("activity") { ActivityLogsScreen(context) }
                composable("settings") {
                    SettingsHubScreen(
                        openFeatures = { nav.navigate("features") },
                        openPrompts = { nav.navigate("prompts") },
                        openProviders = { nav.navigate("providers") },
                        openPermissions = { nav.navigate("permissions") }
                    )
                }
                composable("features") { FeatureConfigurationScreen(context) { featureRevision++ } }
                composable("prompts") { CustomPromptCenterScreen(context) }
            }
        }
    }
}

@Composable private fun VoiceScreenWithVisualizer(onSend: (String) -> Unit) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "voice")
    val pulse by transition.animateFloat(
        0.45f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(520),
            androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "voicePulse"
    )
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(6) { index ->
                val barHeight = (12f + (index % 3) * 7f) * pulse
                Surface(
                    Modifier.padding(horizontal = 4.dp).width(5.dp).height(barHeight.dp),
                    shape = MaterialTheme.shapes.small, color = Color(0xFF46DFFF)
                ) {}
            }
        }
        VoiceOperatorScreen(onSend)
    }
}
