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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OperatorScreen(onOpenAndroidActions: () -> Unit = {}) {
    val context = LocalContext.current
    val store = remember { OperatorStore(context) }
    var snapshot by remember { mutableStateOf(OperatorSnapshot()) }
    var dialog by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableStateOf("10") }
    var taskDueMinutes by remember { mutableStateOf("0") }
    var editingProjectId by remember { mutableStateOf<String?>(null) }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }
    var projectMenu by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Operator data is encrypted and stored on this device.") }
    var pendingDelete by remember { mutableStateOf<Pair<String, String>?>(null) }
    var mutationBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var projectPage by remember { mutableIntStateOf(1) }
    var taskPage by remember { mutableIntStateOf(1) }
    var reminderPage by remember { mutableIntStateOf(1) }

    LaunchedEffect(Unit) {
        snapshot = withContext(Dispatchers.IO) { store.snapshot() }
    }

    val orderedProjects = remember(snapshot.projects) {
        snapshot.projects.sortedWith(compareByDescending<OperatorProject> { it.createdAt }.thenBy { it.id })
    }
    val orderedTasks = remember(snapshot.tasks) {
        snapshot.tasks.sortedWith(compareByDescending<OperatorTask> { it.createdAt }.thenBy { it.id })
    }
    val orderedReminders = remember(snapshot.reminders) {
        snapshot.reminders.filter { it.enabled }
            .sortedWith(compareBy<OperatorReminder> { it.triggerAtEpochMs }.thenBy { it.id })
    }
    val visibleProjects = LocalPagination.page(orderedProjects, projectPage)
    val visibleTasks = LocalPagination.page(orderedTasks, taskPage)
    val visibleReminders = LocalPagination.page(orderedReminders, reminderPage)

    fun refresh() {
        scope.launch {
            snapshot = withContext(Dispatchers.IO) { store.snapshot() }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("PERSONAL OPERATOR", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(status, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { title = ""; details = ""; dialog = "project" }, enabled = !mutationBusy, modifier = Modifier.weight(1f)) { Text("New project") }
            Button(onClick = { title = ""; details = ""; selectedProjectId = null; taskDueMinutes = "0"; dialog = "task" }, enabled = !mutationBusy, modifier = Modifier.weight(1f)) { Text("New task") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { title = ""; details = ""; delayMinutes = "10"; dialog = "reminder" }, enabled = !mutationBusy, modifier = Modifier.weight(1f)) { Text("Reminder") }
            OutlinedButton(onClick = onOpenAndroidActions, enabled = !mutationBusy, modifier = Modifier.weight(1f)) { Text("Android actions") }
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("Projects · ${snapshot.projects.size}", style = MaterialTheme.typography.titleMedium) }
            items(visibleProjects, key = { "project-${it.id}" }) { project ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(project.name, style = MaterialTheme.typography.titleSmall)
                        if (project.description.isNotBlank()) Text(project.description, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(enabled = !mutationBusy, onClick = {
                                editingProjectId = project.id
                                title = project.name
                                details = project.description
                                dialog = "editProject"
                            }) { Text("Edit") }
                            OutlinedButton(enabled = !mutationBusy, onClick = { pendingDelete = "project" to project.id }) { Text("Delete") }
                        }
                    }
                }
            }
            if (LocalPagination.hasMore(orderedProjects, projectPage)) {
                item { TextButton(onClick = { projectPage++ }) { Text("Load more projects") } }
            }

            item { Text("Tasks · ${snapshot.tasks.size}", style = MaterialTheme.typography.titleMedium) }
            items(visibleTasks, key = { "task-${it.id}" }) { task ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall)
                        if (task.details.isNotBlank()) Text(task.details, style = MaterialTheme.typography.bodySmall)
                        Text("Status: ${task.status.name.replace('_', ' ')}", style = MaterialTheme.typography.labelSmall)
                        task.dueAtEpochMs?.let { due ->
                            Text("Due: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(due))}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (task.status != OperatorTaskStatus.COMPLETED) {
                                OutlinedButton(onClick = {
                                    val previous = snapshot
                                    val next = OperatorCore.updateTask(snapshot, task.id, OperatorTaskStatus.COMPLETED, System.currentTimeMillis())
                                    mutationBusy = true
                                    scope.runOptimisticMutation(previous, next, { snapshot = it }, {
                                        store.updateTask(task.id, OperatorTaskStatus.COMPLETED)
                                    }, {
                                        status = "Task marked complete."
                                        mutationBusy = false
                                    }, {
                                        status = "Update failed; previous state restored. " + (it.message ?: "")
                                        mutationBusy = false
                                    })
                                }) { Text("Complete") }
                            }
                            OutlinedButton(enabled = !mutationBusy, onClick = { pendingDelete = "task" to task.id }) { Text("Delete") }
                        }
                    }
                }
            }
            if (LocalPagination.hasMore(orderedTasks, taskPage)) {
                item { TextButton(onClick = { taskPage++ }) { Text("Load more tasks") } }
            }

            item { Text("Upcoming reminders · ${orderedReminders.size}", style = MaterialTheme.typography.titleMedium) }
            items(visibleReminders, key = { "reminder-${it.id}" }) { reminder ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(reminder.title, style = MaterialTheme.typography.titleSmall)
                        Text("Due: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(reminder.triggerAtEpochMs))}", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(enabled = !mutationBusy, onClick = { pendingDelete = "reminder" to reminder.id }) { Text("Cancel reminder") }
                    }
                }
            }
            if (LocalPagination.hasMore(orderedReminders, reminderPage)) {
                item { TextButton(onClick = { reminderPage++ }) { Text("Load more reminders") } }
            }

            item {
                Text("Recent activity", style = MaterialTheme.typography.titleMedium)
                snapshot.activity.takeLast(8).reversed().forEach {
                    Text("${it.action} — ${it.result}", style = MaterialTheme.typography.bodySmall)
                }
                Text("Execution reports · ${snapshot.reports.size}", style = MaterialTheme.typography.titleMedium)
                snapshot.reports.takeLast(5).reversed().forEach {
                    Text("${it.operation}: ${it.status} — ${it.summary}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    pendingDelete?.let { target ->
        val (kind, id) = target
        val label = when (kind) {
            "project" -> "project"
            "task" -> "task"
            else -> "reminder"
        }
        AlertDialog(
            onDismissRequest = { if (!mutationBusy) pendingDelete = null },
            title = { Text(if (kind == "reminder") "Cancel reminder?" else "Delete $label?") },
            text = {
                Text(when (kind) {
                    "project" -> "This permanently removes the project if no tasks are linked to it."
                    "task" -> "This permanently removes this task."
                    else -> "This stops the scheduled reminder and removes its record."
                })
            },
            confirmButton = {
                TextButton(enabled = !mutationBusy, onClick = {
                    mutationBusy = true
                    status = if (kind == "reminder") "Cancelling reminder…" else "Deleting $label…"
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                when (kind) {
                                    "project" -> store.deleteProject(id)
                                    "task" -> store.deleteTask(id)
                                    else -> {
                                        ReminderScheduler.cancel(context, id)
                                        store.deleteReminder(id)
                                    }
                                }
                            }
                        }
                        result.onSuccess {
                            snapshot = withContext(Dispatchers.IO) { store.snapshot() }
                            status = if (kind == "reminder") "Reminder cancelled." else "${label.replaceFirstChar { it.uppercase() }} deleted."
                            pendingDelete = null
                        }.onFailure {
                            status = it.message ?: "Could not update this item."
                        }
                        mutationBusy = false
                    }
                }) { Text(if (kind == "reminder") "Cancel reminder" else "Delete") }
            },
            dismissButton = {
                TextButton(enabled = !mutationBusy, onClick = { pendingDelete = null }) { Text("Keep") }
            }
        )
    }

    if (dialog.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(when (dialog) {
                "project" -> "Create project"
                "editProject" -> "Edit project"
                "task" -> "Create task"
                else -> "Schedule reminder"
            }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") })
                    if (dialog == "reminder") {
                        OutlinedTextField(value = delayMinutes, onValueChange = { delayMinutes = it.filter(Char::isDigit).take(5) }, label = { Text("Minutes from now") }, singleLine = true)
                    }
                    if (dialog == "task") {
                        OutlinedTextField(value = taskDueMinutes, onValueChange = { taskDueMinutes = it.filter(Char::isDigit).take(6) }, label = { Text("Due in minutes (0 = no due date)") }, singleLine = true)
                    }
                    if (dialog == "task" && snapshot.projects.isNotEmpty()) {
                        Box {
                            OutlinedButton(onClick = { projectMenu = true }) {
                                Text("Project: " + (snapshot.projects.firstOrNull { it.id == selectedProjectId }?.name ?: "Unassigned"))
                            }
                            DropdownMenu(expanded = projectMenu, onDismissRequest = { projectMenu = false }) {
                                DropdownMenuItem(text = { Text("Unassigned") }, onClick = { selectedProjectId = null; projectMenu = false })
                                snapshot.projects.forEach { project ->
                                    DropdownMenuItem(text = { Text(project.name) }, onClick = { selectedProjectId = project.id; projectMenu = false })
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !mutationBusy, onClick = {
                    runCatching {
                        when (dialog) {
                            "project" -> {
                                val project = OperatorCore.createProject(title, details, System.currentTimeMillis())
                                val previous = snapshot
                                val next = previous.copy(projects = (previous.projects + project).takeLast(200))
                                dialog = ""
                                mutationBusy = true
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, { store.upsertProject(project) },
                                    { status = "Project saved."; mutationBusy = false },
                                    { status = "Save failed; previous project list restored. " + (it.message ?: ""); mutationBusy = false })
                            }
                            "editProject" -> {
                                val id = editingProjectId ?: error("Project not selected.")
                                val current = snapshot.projects.firstOrNull { it.id == id } ?: error("Project not found.")
                                val updated = current.copy(name = title.trim(), description = details.trim(), updatedAt = System.currentTimeMillis())
                                require(updated.name.isNotBlank() && updated.name.length <= 100 && updated.description.length <= 2000)
                                val previous = snapshot
                                val next = previous.copy(projects = previous.projects.map { if (it.id == id) updated else it })
                                dialog = ""
                                mutationBusy = true
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, { store.upsertProject(updated) },
                                    { status = "Project updated."; mutationBusy = false },
                                    { status = "Update failed; previous project restored. " + (it.message ?: ""); mutationBusy = false })
                            }
                            "task" -> {
                                val dueMinutes = taskDueMinutes.toLongOrNull() ?: error("Enter due minutes.")
                                require(dueMinutes in 0..525600) { "Choose 0 (no due date) or up to one year." }
                                val now = System.currentTimeMillis()
                                val dueAt = if (dueMinutes == 0L) null else now + dueMinutes * 60_000L
                                val task = OperatorCore.createTask(selectedProjectId, title, details, dueAt, now)
                                val reminder = dueAt?.let { OperatorCore.createReminder("Task due: " + title, details, it, now) }
                                val previous = snapshot
                                val next = previous.copy(
                                    tasks = (previous.tasks + task).takeLast(500),
                                    reminders = if (reminder == null) previous.reminders else (previous.reminders + reminder).takeLast(300)
                                )
                                dialog = ""
                                mutationBusy = true
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, {
                                    try {
                                        store.upsertTask(task)
                                        reminder?.let { store.upsertReminder(it); ReminderScheduler.schedule(context, it) }
                                    } catch (error: Throwable) {
                                        store.deleteTask(task.id)
                                        reminder?.let { store.deleteReminder(it.id); ReminderScheduler.cancel(context, it.id) }
                                        throw error
                                    }
                                }, { status = "Task saved."; mutationBusy = false }, {
                                    status = "Save failed; previous task state restored. " + (it.message ?: "")
                                    mutationBusy = false
                                })
                            }
                            "reminder" -> {
                                val minutes = delayMinutes.toLongOrNull() ?: error("Enter reminder minutes.")
                                require(minutes in 1..525600) { "Choose 1 minute to 1 year." }
                                val now = System.currentTimeMillis()
                                val reminder = OperatorCore.createReminder(title, details, now + minutes * 60_000L, now)
                                val previous = snapshot
                                val next = previous.copy(reminders = (previous.reminders + reminder).takeLast(300))
                                dialog = ""
                                mutationBusy = true
                                scope.runOptimisticMutation(previous, next, { snapshot = it }, {
                                    try {
                                        store.upsertReminder(reminder)
                                        ReminderScheduler.schedule(context, reminder)
                                    } catch (error: Throwable) {
                                        store.deleteReminder(reminder.id)
                                        ReminderScheduler.cancel(context, reminder.id)
                                        throw error
                                    }
                                }, { status = "Reminder scheduled. Android may deliver it later than requested."; mutationBusy = false }, {
                                    status = "Reminder save failed; previous state restored. " + (it.message ?: "")
                                    mutationBusy = false
                                })
                            }
                        }
                    }.onFailure { status = it.message ?: "Could not save." }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
        )
    }
}
