package ai.openraphael

import ai.openraphael.ai.OperatorLogLevel
import ai.openraphael.ai.OperatorStore
import android.content.Intent
import android.Manifest
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private data class LaunchableApp(val packageName: String, val label: String)

@Composable
fun AndroidActionsScreen() {
    val context = LocalContext.current
    val store = remember { OperatorStore(context) }
    var apps by remember { mutableStateOf(emptyList<LaunchableApp>()) }
    var selected by remember { mutableStateOf<LaunchableApp?>(null) }
    var status by remember { mutableStateOf("App launching is limited to activities exposed by Android's launcher query.") }
    var researchQuery by remember { mutableStateOf("") }
    var appPage by remember { mutableIntStateOf(1) }
    val orderedApps = remember(apps) { apps.sortedWith(compareBy<LaunchableApp> { it.label.lowercase() }.thenBy { it.packageName }) }

    fun refreshApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .map { LaunchableApp(it.activityInfo.packageName, it.loadLabel(context.packageManager).toString()) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    LaunchedEffect(Unit) { refreshApps() }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("PERMISSIONS CENTER", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text("Only user-visible app launches are supported here. Raphael does not read other apps' private data or execute arbitrary shell commands.", style = MaterialTheme.typography.bodySmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val notifications = NotificationManagerCompat.from(context).areNotificationsEnabled()
                Text("Microphone: " + if (mic) "Granted" else "Not granted")
                Text("Notifications: " + if (notifications) "Enabled" else "Disabled")
                Text("App access: visible launcher activities only", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))) }
                        .onFailure { status = "Could not open Android app settings." }
                }, modifier = Modifier.fillMaxWidth()) { Text("Open Android permission settings") }
            }
        }
        OutlinedButton(onClick = { refreshApps(); status = "Visible launcher apps refreshed." }) { Text("Refresh supported apps") }
        Text("Launchable apps · ${apps.size}", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LocalPagination.page(orderedApps, appPage), key = { it.packageName }) { app ->
                OutlinedButton(onClick = { selected = app }, modifier = Modifier.fillMaxWidth()) { Text(app.label) }
            }
        }
        if (LocalPagination.hasMore(orderedApps, appPage)) TextButton(onClick = { appPage++ }, modifier = Modifier.fillMaxWidth()) { Text("Load more apps") }
        Divider()
        Text("Research handoff", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(value = researchQuery, onValueChange = { researchQuery = it }, label = { Text("Search topic") }, modifier = Modifier.fillMaxWidth())
        Button(enabled = researchQuery.isNotBlank(), onClick = {
            val url = "https://www.google.com/search?q=" + Uri.encode(researchQuery.trim())
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onSuccess { store.log("Browser research handoff", "Opened external search for user-entered query", OperatorLogLevel.ACTION); status = "Search opened in your browser. Results are external; Raphael has not independently verified them." }
                .onFailure { status = "No browser could handle this search." }
        }, modifier = Modifier.fillMaxWidth()) { Text("Search in browser") }
        Text(status, style = MaterialTheme.typography.bodySmall)
    }

    selected?.let { app ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("Launch ${app.label}?") },
            text = { Text("This will open the selected installed app. No other action will be taken.") },
            confirmButton = {
                TextButton(onClick = {
                    val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
                    if (launch == null) status = "Android did not provide a launch intent for this app."
                    else runCatching { context.startActivity(launch) }
                        .onSuccess { store.log("App launched", app.label); status = "Launch request submitted for ${app.label}." }
                        .onFailure { store.log("App launch failed", it.javaClass.simpleName, OperatorLogLevel.ERROR); status = "Android refused to launch this app." }
                    selected = null
                }) { Text("Confirm launch") }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Cancel") } }
        )
    }
}
