package ai.openraphael.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.Manifest
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import ai.openraphael.MainActivity
import ai.openraphael.R
import java.util.Locale

/**
 * Explicitly started, user-visible microphone foreground service.
 * Android's installed speech recognition service performs recognition; this is not a guaranteed
 * offline or always-available wake-word engine. Users stop it from the persistent notification.
 */
class RaphaelWakeService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var consecutiveErrors = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopListening()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Waiting for “Hey Raphael” or “Raphael, wake up”."))
        if (!active) startListening()
        return START_NOT_STICKY
    }

    private fun startListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            updateNotification("Microphone permission is missing. Listening stopped.")
            stopListening()
            stopSelf()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Speech recognition is unavailable on this device.")
            stopSelf()
            return
        }
        active = true
        runCatching {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onResults(results: Bundle?) {
                        consecutiveErrors = 0
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        text?.let(::handleTranscript)
                        scheduleRestart(350)
                    }
                    override fun onError(error: Int) {
                        if (active && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            consecutiveErrors++
                            if (consecutiveErrors >= 8) {
                                updateNotification("Speech service repeatedly failed. Listening stopped; reopen Voice to retry.")
                                stopListening()
                            } else {
                                val backoff = (1000L shl (consecutiveErrors - 1).coerceAtMost(5)).coerceAtMost(30000L)
                                scheduleRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) maxOf(backoff, 3000L) else backoff)
                            }
                        } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            updateNotification("Microphone permission was revoked. Listening stopped.")
                            stopListening()
                        }
                    }
                })
            }
            listen()
        }.onFailure {
            updateNotification("Could not start speech recognition.")
            stopListening()
        }
    }

    private fun listen() {
        if (!active) return
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        recognizer?.startListening(request)
    }

    private fun handleTranscript(raw: String) {
        val result = WakePhraseMatcher.extractCommand(raw) ?: return
        getSharedPreferences("raphael_voice_settings_v1", MODE_PRIVATE).edit().putString("pending_wake_command", result).apply()
        updateNotification(if (result.isBlank()) "Wake phrase detected. Open Raphael to continue." else "Wake phrase detected.")
        sendBroadcast(Intent(ACTION_WAKE_PHRASE).setPackage(packageName).putExtra(EXTRA_COMMAND, result))
    }

    private fun scheduleRestart(delay: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ if (active) runCatching { listen() }.onFailure { scheduleRestart(1000) } }, delay)
    }

    private fun updateNotification(message: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(message))
    }

    private fun buildNotification(message: String): Notification {
        val stop = PendingIntent.getService(
            this, 2, Intent(this, RaphaelWakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Raphael voice standby")
            .setContentText(message)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop listening", stop)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Raphael voice standby", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun stopListening() {
        active = false
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel(); recognizer?.destroy() }
        recognizer = null
    }

    override fun onDestroy() {
        stopListening()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "ai.openraphael.voice.STOP"
        const val ACTION_WAKE_PHRASE = "ai.openraphael.voice.WAKE_PHRASE"
        const val EXTRA_COMMAND = "command"
        const val CHANNEL_ID = "raphael_voice_standby"
        const val NOTIFICATION_ID = 4701
    }
}

object WakePhraseMatcher {
    fun extractCommand(transcript: String): String? {
        val normalized = transcript.trim().lowercase(Locale.ROOT)
        val patterns = listOf("hey raphael", "raphael wake up", "raphael, wake up")
        val match = patterns.firstNotNullOfOrNull { phrase ->
            val index = normalized.indexOf(phrase)
            if (index >= 0) index + phrase.length else null
        } ?: return null
        return transcript.trim().substring(match.coerceAtMost(transcript.trim().length)).trim(' ', ',', '.', '!', '?')
    }
}
