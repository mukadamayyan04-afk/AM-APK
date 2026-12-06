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
    var delayMinutes by remember { mutableStateOf("10") }
    var taskDueMinutes by remember { mutableStateOf("0") }
    var editingProjectId by remember { mutableStateOf<String?>(null) }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }
    var projectMenu by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Operator data is encrypted and stored on this device.") }
    val scope = rememberCoroutineScope()
    var projectPage by remember { mutableIntStateOf(1) }
    var taskPage by remember { mutableIntStateOf(1) }
    var reminderPage by remember { mutableIntStateOf(1) }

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
        snapshot.projects.sortedWith(compareByDescending<OperatorProject> { it.createdAt }.thenBy { it.id }).take(projectPage * LocalPagination.DEFAULT_PAGE_SIZE).forEach { project ->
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
        if (snapshot.projects.size > projectPage * LocalPagination.DEFAULT_PAGE_SIZE) TextButton(onClick = { projectPage++ }) { Text("Load more projects") }
        Text("Tasks · ${snapshot.tasks.size}", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(snapshot.tasks.sortedWith(compareByDescending<OperatorTask> { it.createdAt }.thenBy { it.id }).take(taskPage * LocalPagination.DEFAULT_PAGE_SIZE), key = { it.id }) { task ->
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
                                OutlinedButton(onClick = {
                                    val previous = snapshot
                                    val next = OperatorCore.updateTask(snapshot, task.id, OperatorTaskStatus.COMPLETED, System.currentTimeMillis())
                                    scope.runOptimisticMutation(previous, next, { snapshot = it }, {
                                        store.updateTask(task.id, OperatorTaskStatus.COMPLETED)
                                    }, { status = "Task marked complete." }, { status = "Update failed; previous state restored. " + (it.message ?: "") })
                                }) { Text("Complete") }
                            }
                            OutlinedButton(onClick = { store.deleteTask(task.id); refresh(); status = "Task deleted." }) { Text("Delete") }
                        }
                    }
                }
            }
            item {
                Text("Upcoming reminders · ${snapshot.reminders.count { it.enabled }}", style = MaterialTheme.typography.titleMedium)
                if (snapshot.tasks.size > taskPage * LocalPagination.DEFAULT_PAGE_SIZE) TextButton(onClick = { taskPage++ }) { Text("Load more tasks") }
                if (snapshot.reminders.count { it.enabled } > reminderPage * LocalPagination.DEFAULT_PAGE_SIZE) TextButton(onClick = { reminderPage++ }) { Text("Load more reminders") }
                if (snapshot.tasks.size > taskPage * 26) TextButton(onClick = { taskPage++ }) { Text("Load more tasks") }
                if (snapshot.reminders.count { it.enabled } > reminderPage * 26) TextButton(onClick = { reminderPage++ }) { Text("Load more reminders") }
            }
            items(snapshot.reminders.filter { it.enabled }.sortedWith(compareByDescending<OperatorReminder> { it.createdAt }.thenBy { it.id }).take(reminderPage * LocalPagination.DEFAULT_PAGE_SIZE), key = { it.id }) { reminder ->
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
                        when (dialog) {
                            "project" -> {
                                val project = OperatorCore.createProject(title, details, System.currentTimeMillis())
                                val previous = snapshot
                                val next = previous.copy(projects = (previous.projects + project).takeLast(200))
                                dialog = ""
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, { store.upsertProject(project) },
                                    { status = "Project saved." }, { status = "Save failed; previous project list restored. " + (it.message ?: "") })
                            }
                            "editProject" -> {
                                val id = editingProjectId ?: error("Project not selected.")
                                val current = snapshot.projects.firstOrNull { it.id == id } ?: error("Project not found.")
                                val updated = current.copy(name = title.trim(), description = details.trim(), updatedAt = System.currentTimeMillis())
                                require(updated.name.isNotBlank() && updated.name.length <= 100 && updated.description.length <= 2000)
                                val previous = snapshot
                                val next = previous.copy(projects = previous.projects.map { if (it.id == id) updated else it })
                                dialog = ""
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, { store.upsertProject(updated) },
                                    { status = "Project updated." }, { status = "Update failed; previous project restored. " + (it.message ?: "") })
                            }
                            "task" -> {
                                val dueMinutes = taskDueMinutes.toLongOrNull() ?: error("Enter due minutes.")
                                require(dueMinutes in 0..525600) { "Choose 0 (no due date) or up to one year." }
                                val now = System.currentTimeMillis()
                                val dueAt = if (dueMinutes == 0L) null else now + dueMinutes * 60_000L
                                val task = OperatorCore.createTask(selectedProjectId, title, details, dueAt, now)
                                val reminder = dueAt?.let { OperatorCore.createReminder("Task due: " + title, details, it, now) }
                                val previous = snapshot
                                val next = previous.copy(tasks = (previous.tasks + task).takeLast(500),
                                    reminders = if (reminder == null) previous.reminders else (previous.reminders + reminder).takeLast(300))
                                dialog = ""
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, {
                                    try {
                                        store.upsertTask(task)
                                        reminder?.let { store.upsertReminder(it); ReminderScheduler.schedule(context, it) }
                                    } catch (error: Throwable) {
                                        store.deleteTask(task.id)
                                        reminder?.let { store.deleteReminder(it.id); ReminderScheduler.cancel(context, it.id) }
                                        throw error
                                    }
                                }, { status = "Task saved." }, { status = "Save failed; previous task state restored. " + (it.message ?: "") })
                            }
                            "reminder" -> {
                                val minutes = delayMinutes.toLongOrNull() ?: error("Enter reminder minutes.")
                                require(minutes in 1..525600) { "Choose 1 minute to 1 year." }
                                val now = System.currentTimeMillis()
                                val reminder = OperatorCore.createReminder(title, details, now + minutes * 60_000L, now)
                                val previous = snapshot
                                val next = previous.copy(reminders = (previous.reminders + reminder).takeLast(300))
                                dialog = ""
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, {
                                    try {
                                        store.upsertReminder(reminder)
                                        ReminderScheduler.schedule(context, reminder)
                                    } catch (error: Throwable) {
                                        store.deleteReminder(reminder.id)
                                        ReminderScheduler.cancel(context, reminder.id)
                                        throw error
                                    }
                                }, { status = "Reminder scheduled. Android may deliver it later than requested." },
                                    { status = "Reminder save failed; previous state restored. " + (it.message ?: "") })
                            }
                        }
                    }.onFailure { status = it.message ?: "Could not save." }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
        )
    }
}
