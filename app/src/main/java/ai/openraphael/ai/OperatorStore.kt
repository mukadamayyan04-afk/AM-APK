package ai.openraphael.ai

import android.content.Context

/** Device-local encrypted store for projects, tasks, reminders and audit metadata. */
class OperatorStore(context: Context) {
    private val vault = EncryptedLocalVault(context, "raphael_operator_v1", "raphael.operator.v1")

    @Synchronized fun snapshot(): OperatorSnapshot =
        runCatching { OperatorCodec.decode(vault.read() ?: "{}") }.getOrDefault(OperatorSnapshot())

    @Synchronized fun saveProject(name: String, description: String): OperatorProject {
        val current = snapshot()
        val project = OperatorCore.createProject(name, description, System.currentTimeMillis())
        write(current.copy(projects = (current.projects + project).takeLast(200)))
        log("Project created", project.name)
        return project
    }

    @Synchronized fun updateProject(id: String, name: String, description: String) {
        val current = snapshot()
        write(current.copy(projects = OperatorCore.updateProject(current.projects, id, name, description, System.currentTimeMillis())))
        log("Project updated", name.trim())
    }

    @Synchronized fun saveTask(projectId: String?, title: String, details: String, dueAt: Long?): OperatorTask {
        val current = snapshot()
        require(projectId == null || current.projects.any { it.id == projectId }) { "Choose an existing project." }
        val task = OperatorCore.createTask(projectId, title, details, dueAt, System.currentTimeMillis())
        write(current.copy(tasks = (current.tasks + task).takeLast(500)))
        log("Task created", task.title)
        return task
    }

    @Synchronized fun updateTask(id: String, status: OperatorTaskStatus) {
        write(OperatorCore.updateTask(snapshot(), id, status, System.currentTimeMillis()))
        log("Task status changed", status.name)
    }

    @Synchronized fun upsertProject(project: OperatorProject) {
        require(project.id.isNotBlank() && project.name.isNotBlank())
        val current = snapshot()
        write(current.copy(projects = (current.projects.filterNot { it.id == project.id } + project).takeLast(200)))
        log("Project saved", project.name)
    }

    @Synchronized fun upsertTask(task: OperatorTask) {
        require(task.id.isNotBlank() && task.title.isNotBlank())
        val current = snapshot()
        require(task.projectId == null || current.projects.any { it.id == task.projectId }) {
            "Choose an existing project."
        }
        write(current.copy(tasks = (current.tasks.filterNot { it.id == task.id } + task).takeLast(500)))
        log("Task saved", task.title)
    }

    @Synchronized fun upsertReminder(reminder: OperatorReminder) {
        require(reminder.id.isNotBlank() && reminder.title.isNotBlank())
        val current = snapshot()
        write(current.copy(reminders = (current.reminders.filterNot { it.id == reminder.id } + reminder).takeLast(300)))
        log("Reminder saved", reminder.title)
    }

    @Synchronized fun deleteTask(id: String) {
        write(OperatorCore.deleteTask(snapshot(), id))
        log("Task deleted", "Task record removed")
    }

    @Synchronized fun deleteProject(id: String) {
        write(OperatorCore.deleteProject(snapshot(), id))
        log("Project deleted", "Project record removed")
    }

    @Synchronized fun saveReminder(title: String, details: String, triggerAt: Long): OperatorReminder {
        val current = snapshot()
        val reminder = OperatorCore.createReminder(title, details, triggerAt, System.currentTimeMillis())
        write(current.copy(reminders = (current.reminders + reminder).takeLast(300)))
        log("Reminder scheduled", reminder.title)
        return reminder
    }

    @Synchronized fun setReminderEnabled(id: String, enabled: Boolean) {
        val current = snapshot()
        require(current.reminders.any { it.id == id }) { "Reminder not found." }
        write(current.copy(reminders = current.reminders.map { if (it.id == id) it.copy(enabled = enabled) else it }))
        log(if (enabled) "Reminder enabled" else "Reminder disabled", "Reminder state updated")
    }

    @Synchronized fun deleteReminder(id: String) {
        val current = snapshot()
        write(current.copy(reminders = current.reminders.filterNot { it.id == id }))
        log("Reminder deleted", "Reminder record removed")
    }

    @Synchronized fun report(operation: String, status: String, summary: String) {
        write(OperatorCore.addReport(snapshot(), operation, status, summary, System.currentTimeMillis()))
        log("Execution report", status)
    }

    @Synchronized fun log(action: String, result: String, level: OperatorLogLevel = OperatorLogLevel.ACTION) {
        write(OperatorCore.addActivity(snapshot(), level, action, result, System.currentTimeMillis()))
    }

    @Synchronized fun clearAll() = vault.clear()

    private fun write(value: OperatorSnapshot) {
        vault.write(OperatorCodec.encode(value))
    }
}
