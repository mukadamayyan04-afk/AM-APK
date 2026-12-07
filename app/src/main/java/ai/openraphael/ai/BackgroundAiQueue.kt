package ai.openraphael.ai

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.BackoffPolicy
import androidx.work.workDataOf
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class BackgroundAiStatus { QUEUED, RUNNING, SUCCEEDED, FAILED;
    val isTerminal: Boolean get() = this == SUCCEEDED || this == FAILED
}

data class BackgroundAiTask(
    val id: String,
    val prompt: String,
    val agent: AgentType,
    val status: BackgroundAiStatus,
    val result: String,
    val error: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** Encrypted task payload/result store. WorkManager receives only an opaque task ID. */
class BackgroundAiTaskStore(context: Context) {
    private val vault = EncryptedLocalVault(context, "raphael_background_ai_v1", "raphael.background.ai.v1")

    @Synchronized fun all(): List<BackgroundAiTask> = runCatching {
        val array = JSONArray(vault.read() ?: "[]")
        (0 until array.length()).mapNotNull { i ->
            runCatching {
                val item = array.getJSONObject(i)
                BackgroundAiTask(
                    item.getString("id"), item.getString("prompt"),
                    AgentType.valueOf(item.getString("agent")),
                    BackgroundAiStatus.valueOf(item.getString("status")),
                    item.optString("result"), item.optString("error"),
                    item.getLong("created"), item.getLong("updated")
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    @Synchronized fun get(id: String): BackgroundAiTask? = all().firstOrNull { it.id == id }

    @Synchronized fun save(task: BackgroundAiTask) {
        val next = (all().filterNot { it.id == task.id } + task).takeLast(50)
        val array = JSONArray()
        next.forEach { item ->
            array.put(JSONObject()
                .put("id", item.id).put("prompt", item.prompt).put("agent", item.agent.name)
                .put("status", item.status.name).put("result", item.result).put("error", item.error)
                .put("created", item.createdAt).put("updated", item.updatedAt))
        }
        vault.write(array.toString())
    }
}

object BackgroundAiQueue {
    const val INPUT_TASK_ID = "background_ai_task_id"
    private const val TAG = "raphael-background-ai"

    fun enqueue(context: Context, prompt: String, agent: AgentType): String {
        val safePrompt = prompt.trim()
        require(safePrompt.isNotEmpty() && safePrompt.length <= 12_000) {
            "Background task must contain 1–12,000 characters."
        }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        BackgroundAiTaskStore(context).save(
            BackgroundAiTask(id, safePrompt, agent, BackgroundAiStatus.QUEUED, "", "", now, now)
        )
        val request = OneTimeWorkRequestBuilder<BackgroundAiWorker>()
            .setInputData(workDataOf(INPUT_TASK_ID to id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "raphael-ai-" + id, ExistingWorkPolicy.KEEP, request
        )
        return id
    }
}

class BackgroundAiWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(BackgroundAiQueue.INPUT_TASK_ID) ?: return Result.failure()
        val store = BackgroundAiTaskStore(applicationContext)
        val task = store.get(id) ?: return Result.failure()
        if (task.status.isTerminal) return if (task.status == BackgroundAiStatus.SUCCEEDED) Result.success() else Result.failure()
        val now = System.currentTimeMillis()
        store.save(task.copy(status = BackgroundAiStatus.RUNNING, error = "", updatedAt = now))
        return try {
            val settings = ProviderSettingsRepository(applicationContext).settings.first()
            val keys = ai.openraphael.security.ProviderKeyStore(applicationContext)
            val usage = UsageLogger(applicationContext)
            val orchestrator = ProviderOrchestrator({ settings }, keys, usage = usage)
            val response = orchestrator.complete(
                ChatRequest(messages = listOf(ChatMessage("user", task.prompt)), agent = task.agent)
            )
            when (response) {
                is AiResult.Success -> {
                    store.save(task.copy(
                        status = BackgroundAiStatus.SUCCEEDED, result = response.text,
                        error = "", updatedAt = System.currentTimeMillis()
                    ))
                    OperatorStore(applicationContext).report(
                        "Background AI task", "SUCCEEDED", "Task completed; result is stored in encrypted local storage."
                    )
                    Result.success()
                }
                is AiResult.Failure -> {
                    if (response.retryable && runAttemptCount < 2) {
                        store.save(task.copy(status = BackgroundAiStatus.QUEUED, error = response.code, updatedAt = System.currentTimeMillis()))
                        Result.retry()
                    } else {
                        store.save(task.copy(
                            status = BackgroundAiStatus.FAILED, error = response.code,
                            updatedAt = System.currentTimeMillis()
                        ))
                        OperatorStore(applicationContext).report("Background AI task", "FAILED", response.code)
                        Result.failure()
                    }
                }
            }
        } catch (error: Exception) {
            if (runAttemptCount < 2) {
                store.save(task.copy(status = BackgroundAiStatus.QUEUED, error = error.javaClass.simpleName, updatedAt = System.currentTimeMillis()))
                Result.retry()
            } else {
                store.save(task.copy(status = BackgroundAiStatus.FAILED, error = error.javaClass.simpleName, updatedAt = System.currentTimeMillis()))
                OperatorStore(applicationContext).report("Background AI task", "FAILED", error.javaClass.simpleName)
                Result.failure()
            }
        }
    }
}
