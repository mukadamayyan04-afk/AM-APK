package ai.openraphael.ai

import org.junit.Assert.*
import org.junit.Test

class OperatorCoreTest {
    @Test fun projectCanBeEditedWithoutChangingItsIdentity() {
        val project = OperatorCore.createProject("Raphael", "Initial", 10L)
        val updated = OperatorCore.updateProject(listOf(project), project.id, "OpenRaphael", "Updated", 20L).single()
        assertEquals(project.id, updated.id)
        assertEquals("OpenRaphael", updated.name)
        assertEquals(20L, updated.updatedAt)
    }

    @Test fun createsProjectsTasksAndFutureReminders() {
        val project = OperatorCore.createProject("Raphael", "Android assistant", 100L)
        val task = OperatorCore.createTask(project.id, "Add voice", "STT and TTS", null, 101L)
        val reminder = OperatorCore.createReminder("Test reminder", "", 200L, 102L)
        assertEquals(project.id, task.projectId)
        assertEquals(OperatorTaskStatus.OPEN, task.status)
        assertTrue(reminder.enabled)
    }

    @Test fun rejectsInvalidAndSensitiveContent() {
        assertThrows(IllegalArgumentException::class.java) { OperatorCore.createProject(" ", "", 1L) }
        assertThrows(IllegalArgumentException::class.java) { OperatorCore.createTask(null, "API key", "api_key: sk-example-secret", null, 1L) }
        assertThrows(IllegalArgumentException::class.java) { OperatorCore.createReminder("Past", "", 1L, 2L) }
    }

    @Test fun taskStateAndDeletionAreDeterministic() {
        val task = OperatorCore.createTask(null, "Review tests", "", null, 10L)
        val snapshot = OperatorSnapshot(tasks = listOf(task))
        val completed = OperatorCore.updateTask(snapshot, task.id, OperatorTaskStatus.COMPLETED, 20L)
        assertEquals(OperatorTaskStatus.COMPLETED, completed.tasks.single().status)
        assertEquals(20L, completed.tasks.single().updatedAt)
        assertTrue(OperatorCore.deleteTask(completed, task.id).tasks.isEmpty())
    }

    @Test fun projectCannotBeDeletedWhileTasksRemainLinked() {
        val project = OperatorCore.createProject("Build", "", 1L)
        val task = OperatorCore.createTask(project.id, "Build feature", "", null, 2L)
        assertThrows(IllegalArgumentException::class.java) {
            OperatorCore.deleteProject(OperatorSnapshot(projects = listOf(project), tasks = listOf(task)), project.id)
        }
    }

    @Test fun activityAndReportsAreBoundedAndSanitized() {
        var snapshot = OperatorSnapshot()
        repeat(350) { snapshot = OperatorCore.addActivity(snapshot, OperatorLogLevel.INFO, "status", "ok", it.toLong()) }
        assertEquals(300, snapshot.activity.size)
        val sanitized = OperatorCore.addActivity(snapshot, OperatorLogLevel.INFO, "api_key: hidden", "password: hidden", 999L).activity.last()
        assertFalse(sanitized.result.contains("password"))
        assertFalse(sanitized.action.contains("api_key"))
        repeat(110) { snapshot = OperatorCore.addReport(snapshot, "operation", "SUCCESS", "complete", it.toLong()) }
        assertEquals(100, snapshot.reports.size)
    }

    @Test fun operatorCodecRoundTripsSnapshot() {
        val project = OperatorCore.createProject("Raphael", "App", 1L)
        val task = OperatorCore.createTask(project.id, "Add task list", "Details", 100L, 2L)
        val reminder = OperatorCore.createReminder("Reminder", "Details", 200L, 3L)
        val original = OperatorSnapshot(projects = listOf(project), tasks = listOf(task), reminders = listOf(reminder))
        assertEquals(original, OperatorCodec.decode(OperatorCodec.encode(original)))
    }
}
