package ai.openraphael.ai

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class OperatorTaskStatus { OPEN, IN_PROGRESS, COMPLETED, CANCELLED }
enum class OperatorLogLevel { INFO, WARNING, ERROR, ACTION }

data class OperatorProject(
    val id: String,
    val name: String,
    val description: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class OperatorTask(
    val id: String,
    val projectId: String?,
    val title: String,
    val details: String,
    val status: OperatorTaskStatus,
    val dueAtEpochMs: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

data class OperatorReminder(
    val id: String,
    val title: String,
    val details: String,
    val triggerAtEpochMs: Long,
    val enabled: Boolean,
    val createdAt: Long
)

data class OperatorActivity(
    val id: String,
    val level: OperatorLogLevel,
    val action: String,
    val result: String,
    val timestampEpochMs: Long
)

data class ExecutionReport(
    val id: String,
    val operation: String,
    val status: String,
    val summary: String,
    val createdAt: Long
)

data class OperatorSnapshot(
    val projects: List<OperatorProject> = emptyList(),
    val tasks: List<OperatorTask> = emptyList(),
    val reminders: List<OperatorReminder> = emptyList(),
    val activity: List<OperatorActivity> = emptyList(),
    val reports: List<ExecutionReport> = emptyList()
)

object OperatorCore {
    fun createProject(name: String, description: String, now: Long): OperatorProject {
        val safeName = name.trim()
        val safeDescription = description.trim()
        require(safeName.isNotEmpty() && safeName.length <= 100)
        require(safeDescription.length <= 2000)
        require(!SensitiveContentGuard.containsLikelySensitiveData("$safeName $safeDescription"))
        return OperatorProject(UUID.randomUUID().toString(), safeName, safeDescription, now, now)
    }

    fun updateProject(projects: List<OperatorProject>, id: String, name: String, description: String, now: Long): List<OperatorProject> {
        val safeName = name.trim()
        val safeDescription = description.trim()
        require(safeName.isNotEmpty() && safeName.length <= 100 && safeDescription.length <= 2000)
        require(!SensitiveContentGuard.containsLikelySensitiveData("$safeName $safeDescription"))
        require(projects.any { it.id == id }) { "Project not found." }
        return projects.map { if (it.id == id) it.copy(name = safeName, description = safeDescription, updatedAt = now) else it }
    }

    fun createTask(projectId: String?, title: String, details: String, dueAt: Long?, now: Long): OperatorTask {
        val safeTitle = title.trim()
        val safeDetails = details.trim()
        require(safeTitle.isNotEmpty() && safeTitle.length <= 120)
        require(safeDetails.length <= 3000)
        require(!SensitiveContentGuard.containsLikelySensitiveData("$safeTitle $safeDetails"))
        return OperatorTask(UUID.randomUUID().toString(), projectId, safeTitle, safeDetails, OperatorTaskStatus.OPEN, dueAt, now, now)
    }

    fun createReminder(title: String, details: String, triggerAt: Long, now: Long): OperatorReminder {
        val safeTitle = title.trim()
        val safeDetails = details.trim()
        require(safeTitle.isNotEmpty() && safeTitle.length <= 120)
        require(safeDetails.length <= 1000)
        require(triggerAt > now) { "Reminder time must be in the future." }
        require(!SensitiveContentGuard.containsLikelySensitiveData("$safeTitle $safeDetails"))
        return OperatorReminder(UUID.randomUUID().toString(), safeTitle, safeDetails, triggerAt, true, now)
    }

    fun addActivity(snapshot: OperatorSnapshot, level: OperatorLogLevel, action: String, result: String, now: Long): OperatorSnapshot {
        val rawAction = action.trim().take(120)
        val safeAction = if (SensitiveContentGuard.containsLikelySensitiveData(rawAction)) "Sensitive action omitted" else rawAction
        val safeResult = result.trim().take(240)
        val safeLog = if (SensitiveContentGuard.containsLikelySensitiveData("$safeAction $safeResult")) "Sensitive content omitted" else safeResult
        return snapshot.copy(activity = (snapshot.activity + OperatorActivity(UUID.randomUUID().toString(), level, safeAction, safeLog, now)).takeLast(300))
    }

    fun addReport(snapshot: OperatorSnapshot, operation: String, status: String, summary: String, now: Long): OperatorSnapshot {
        val safeSummary = summary.trim().take(1000)
        require(!SensitiveContentGuard.containsLikelySensitiveData("$operation $safeSummary"))
        val report = ExecutionReport(UUID.randomUUID().toString(), operation.take(120), status.take(40), safeSummary, now)
        return snapshot.copy(reports = (snapshot.reports + report).takeLast(100))
    }

    fun updateTask(snapshot: OperatorSnapshot, id: String, status: OperatorTaskStatus, now: Long): OperatorSnapshot {
        require(snapshot.tasks.any { it.id == id }) { "Task not found." }
        return snapshot.copy(tasks = snapshot.tasks.map { if (it.id == id) it.copy(status = status, updatedAt = now) else it })
    }

    fun deleteTask(snapshot: OperatorSnapshot, id: String): OperatorSnapshot =
        snapshot.copy(tasks = snapshot.tasks.filterNot { it.id == id })

    fun deleteProject(snapshot: OperatorSnapshot, id: String): OperatorSnapshot {
        require(snapshot.tasks.none { it.projectId == id }) { "Move or delete this project's tasks first." }
        return snapshot.copy(projects = snapshot.projects.filterNot { it.id == id })
    }
}

object OperatorCodec {
    fun encode(value: OperatorSnapshot): String {
        val projects = JSONArray().apply { value.projects.takeLast(200).forEach { put(JSONObject().put("id",it.id).put("name",it.name).put("description",it.description).put("created",it.createdAt).put("updated",it.updatedAt)) } }
        val tasks = JSONArray().apply { value.tasks.takeLast(500).forEach { put(JSONObject().put("id",it.id).put("projectId",it.projectId).put("title",it.title).put("details",it.details).put("status",it.status.name).put("due",it.dueAtEpochMs).put("created",it.createdAt).put("updated",it.updatedAt)) } }
        val reminders = JSONArray().apply { value.reminders.takeLast(300).forEach { put(JSONObject().put("id",it.id).put("title",it.title).put("details",it.details).put("trigger",it.triggerAtEpochMs).put("enabled",it.enabled).put("created",it.createdAt)) } }
        val activity = JSONArray().apply { value.activity.takeLast(300).forEach { put(JSONObject().put("id",it.id).put("level",it.level.name).put("action",it.action).put("result",it.result).put("time",it.timestampEpochMs)) } }
        val reports = JSONArray().apply { value.reports.takeLast(100).forEach { put(JSONObject().put("id",it.id).put("operation",it.operation).put("status",it.status).put("summary",it.summary).put("created",it.createdAt)) } }
        return JSONObject().put("projects",projects).put("tasks",tasks).put("reminders",reminders).put("activity",activity).put("reports",reports).toString()
    }

    fun decode(raw: String): OperatorSnapshot {
        val root = JSONObject(raw)
        fun array(key: String) = root.optJSONArray(key) ?: JSONArray()
        val projects = (0 until array("projects").length()).mapNotNull { i -> runCatching { array("projects").getJSONObject(i).let { OperatorProject(it.getString("id"),it.getString("name"),it.optString("description"),it.getLong("created"),it.getLong("updated")) } }.getOrNull() }
        val tasks = (0 until array("tasks").length()).mapNotNull { i -> runCatching { array("tasks").getJSONObject(i).let { OperatorTask(it.getString("id"),it.optString("projectId").takeIf(String::isNotBlank),it.getString("title"),it.optString("details"),OperatorTaskStatus.valueOf(it.getString("status")),if(it.isNull("due")) null else it.getLong("due"),it.getLong("created"),it.getLong("updated")) } }.getOrNull() }
        val reminders = (0 until array("reminders").length()).mapNotNull { i -> runCatching { array("reminders").getJSONObject(i).let { OperatorReminder(it.getString("id"),it.getString("title"),it.optString("details"),it.getLong("trigger"),it.optBoolean("enabled"),it.getLong("created")) } }.getOrNull() }
        val activity = (0 until array("activity").length()).mapNotNull { i -> runCatching { array("activity").getJSONObject(i).let { OperatorActivity(it.getString("id"),OperatorLogLevel.valueOf(it.getString("level")),it.getString("action"),it.getString("result"),it.getLong("time")) } }.getOrNull() }
        val reports = (0 until array("reports").length()).mapNotNull { i -> runCatching { array("reports").getJSONObject(i).let { ExecutionReport(it.getString("id"),it.getString("operation"),it.getString("status"),it.getString("summary"),it.getLong("created")) } }.getOrNull() }
        return OperatorSnapshot(projects,tasks,reminders,activity,reports)
    }
}
