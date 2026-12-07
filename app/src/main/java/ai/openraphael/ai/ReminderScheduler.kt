package ai.openraphael.ai

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val PREFIX = "raphael-reminder-"

    fun schedule(context: Context, reminder: OperatorReminder) {
        val delay = (reminder.triggerAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(workDataOf(ReminderWorker.KEY_ID to reminder.id))
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(PREFIX + reminder.id, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context, reminderId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(PREFIX + reminderId)
    }

    fun scheduleEnabled(context: Context) {
        OperatorStore(context).snapshot().reminders.filter { it.enabled && it.triggerAtEpochMs > System.currentTimeMillis() }
            .forEach { schedule(context, it) }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        val store = OperatorStore(applicationContext)
        val reminder = store.snapshot().reminders.firstOrNull { it.id == id && it.enabled }
            ?: return Result.success()
        if (reminder.triggerAtEpochMs > System.currentTimeMillis()) {
            ReminderScheduler.schedule(applicationContext, reminder)
            return Result.success()
        }
        return try {
            ensureChannel()
            val granted = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                store.report("Reminder: " + reminder.title, "NOT_DELIVERED", "Notification permission is disabled.")
                return Result.success()
            }
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(reminder.title)
                .setContentText(reminder.details.ifBlank { "Your Raphael reminder is due." })
                .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.details.ifBlank { "Your Raphael reminder is due." }))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(applicationContext).notify(id.hashCode(), notification)
            store.report("Reminder: " + reminder.title, "DELIVERED_TO_NOTIFICATION_MANAGER", "Notification submitted; display depends on Android notification settings.")
            Result.success()
        } catch (_: SecurityException) {
            store.report("Reminder: " + reminder.title, "NOT_DELIVERED", "Android denied notification access.")
            Result.success()
        } catch (error: Exception) {
            store.report("Reminder: " + reminder.title, "ERROR", error.javaClass.simpleName)
            Result.retry()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Raphael reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    companion object {
        const val KEY_ID = "reminder_id"
        const val CHANNEL_ID = "raphael_reminders"
    }
}
