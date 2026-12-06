package ai.openraphael

import ai.openraphael.ai.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun OperatorScreen(onOpenAndroidActions: () -> Unit = {}) {
    val context = LocalContext.current
    val store = remember { OperatorStore(context) }
    var snapshot by remember { mutableStateOf(store.snapshot()) }
    var dialog by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableStateOf("10") }\n    var taskDueMinutes by remember { mutableStateOf("0") }
    var editingProjectId by remember { mutableStateOf<String?>(null) }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }
    var projectMenu by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Operator data is encrypted and stored on this device.") }

    fun refresh() { snapshot = store.snapshot() }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("PERSONAL OPERATOR", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(status, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { title = ""; details = ""; dialog = "project" }, modifier = Modifier.weight(1f)) { Text("New project") }
            Button(onClick = { title = ""; details = ""; selectedProjectId = null; taskDueMinutes = "0"; dialog = "task" }, modifier = Modifier.weight(1f)) { Text("New task") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { title = ""; details = ""; delayMinutes = "10"; dialog = "reminder" }, modifier = Modifier.weight(1f)) { Text("Reminder") }
            OutlinedButton(onClick = onOpenAndroidActions, modifier = Modifier.weight(1f)) { Text("Android actions") }
        }
        Text("Projects · ${snapshot.projects.size}", style = MaterialTheme.typography.titleMedium)
        snapshot.projects.forEach { project ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(project.name, style = MaterialTheme.typography.titleSmall)
                    if (project.description.isNotBlank()) Text(project.description, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingProjectId = project.id; title = project.name; details = project.description; dialog = "editProject" }) { Text("Edit") }
                        OutlinedButton(onClick = {
                            runCatching { store.deleteProject(project.id) }
                                .onSuccess { refresh(); status = "Project deleted." }
                                .onFailure { status = it.message ?: "Could not delete project." }
                        }) { Text("Delete") }
                    }
                }
            }
        }
        Text("Tasks · ${snapshot.tasks.size}", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(snapshot.tasks, key = { it.id }) { task ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall)
                        if (task.details.isNotBlank()) Text(task.details, style = MaterialTheme.typography.bodySmall)
                        Text("Status: ${task.status.name.replace('_',' ')}", style = MaterialTheme.typography.labelSmall)
                        task.dueAtEpochMs?.let { due ->
                            Text("Due: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(due))}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (task.status != OperatorTaskStatus.COMPLETED) {
                                OutlinedButton(onClick = { store.updateTask(task.id, OperatorTaskStatus.COMPLETED); refresh(); status = "Task marked complete." }) { Text("Complete") }
                            }
                            OutlinedButton(onClick = { store.deleteTask(task.id); refresh(); status = "Task deleted." }) { Text("Delete") }
                        }
                    }
                }
            }
            item {
                Text("Upcoming reminders · ${snapshot.reminders.count { it.enabled }}", style = MaterialTheme.typography.titleMedium)
            }
            items(snapshot.reminders.filter { it.enabled }, key = { it.id }) { reminder ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(reminder.title, style = MaterialTheme.typography.titleSmall)
                        Text("Due: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(reminder.triggerAtEpochMs))}", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { ReminderScheduler.cancel(context, reminder.id); store.setReminderEnabled(reminder.id, false); refresh(); status = "Reminder cancelled." }) { Text("Cancel reminder") }
                    }
                }
            }
            item {
                Text("Recent activity", style = MaterialTheme.typography.titleMedium)
                snapshot.activity.takeLast(8).reversed().forEach { Text("${it.action} — ${it.result}", style = MaterialTheme.typography.bodySmall) }
                Text("Execution reports · ${snapshot.reports.size}", style = MaterialTheme.typography.titleMedium)
                snapshot.reports.takeLast(5).reversed().forEach { Text("${it.operation}: ${it.status} — ${it.summary}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }

    if (dialog.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(when(dialog) { "project" -> "Create project"; "editProject" -> "Edit project"; "task" -> "Create task"; else -> "Schedule reminder" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") })
                    if (dialog == "reminder") OutlinedTextField(value = delayMinutes, onValueChange = { delayMinutes = it.filter(Char::isDigit).take(5) }, label = { Text("Minutes from now") }, singleLine = true)
                    if (dialog == "task") {
                        OutlinedTextField(
                            value = taskDueMinutes,
                            onValueChange = { taskDueMinutes = it.filter(Char::isDigit).take(6) },
                            label = { Text("Due in minutes (0 = no due date)") },
                            singleLine = true
                        )
                    }
                    if (dialog == "task" && snapshot.projects.isNotEmpty()) {
                        Box {
                            OutlinedButton(onClick = { projectMenu = true }) { Text("Project: " + (snapshot.projects.firstOrNull { it.id == selectedProjectId }?.name ?: "Unassigned")) }
                            DropdownMenu(expanded = projectMenu, onDismissRequest = { projectMenu = false }) {
                                DropdownMenuItem(text = { Text("Unassigned") }, onClick = { selectedProjectId = null; projectMenu = false })
                                snapshot.projects.forEach { project -> DropdownMenuItem(text = { Text(project.name) }, onClick = { selectedProjectId = project.id; projectMenu = false }) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        when(dialog) {
                            "project" -> store.saveProject(title, details)
                            "editProject" -> store.updateProject(editingProjectId ?: error("Project not selected."), title, details)
                            "task" -> {
                                val dueMinutes = taskDueMinutes.toLongOrNull() ?: error("Enter due minutes.")
                                require(dueMinutes in 0..525600) { "Choose 0 (no due date) or up to one year." }
                                val dueAt = if (dueMinutes == 0L) null else System.currentTimeMillis() + dueMinutes * 60_000L
                                store.saveTask(selectedProjectId, title, details, dueAt)
                                if (dueAt != null) {
                                    val reminder = store.saveReminder("Task due: $title", details, dueAt)
                                    ReminderScheduler.schedule(context, reminder)
                                }
                            }
                            "reminder" -> {
                                val minutes = delayMinutes.toLongOrNull() ?: error("Enter reminder minutes.")
                                require(minutes in 1..525600) { "Choose 1 minute to 1 year." }
                                val reminder = store.saveReminder(title, details, System.currentTimeMillis() + minutes * 60_000L)
                                ReminderScheduler.schedule(context, reminder)
                            }
                        }
                    }.onSuccess {
                        refresh()
                        status = when(dialog) { "project" -> "Project saved."; "editProject" -> "Project updated."; "task" -> "Task saved."; else -> "Reminder scheduled. Android may deliver it later than requested." }
                        dialog = ""
                    }.onFailure { status = it.message ?: "Could not save." }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
        )
    }
}
