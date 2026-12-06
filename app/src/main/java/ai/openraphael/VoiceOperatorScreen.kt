package ai.openraphael

import ai.openraphael.voice.RaphaelWakeService
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Locale

private class VoiceSettings(context: Context) {
    private val prefs = context.getSharedPreferences("raphael_voice_settings_v1", Context.MODE_PRIVATE)
    fun selectedVoice() = prefs.getString("voice_name", null)
    fun saveVoice(name: String) { prefs.edit().putString("voice_name", name).apply() }
    fun preferFeminine() = prefs.getBoolean("prefer_feminine", true)
    fun savePreference(value: Boolean) { prefs.edit().putBoolean("prefer_feminine", value).apply() }
}

@Composable
fun VoiceOperatorScreen(onSendToChat: (String) -> Unit) {
    val context = LocalContext.current
    val settings = remember { VoiceSettings(context) }
    var command by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Microphone is off. Start voice standby only when you want it.") }
    var preferFeminine by remember { mutableStateOf(settings.preferFeminine()) }
    var voices by remember { mutableStateOf(emptyList<Voice>()) }
    var selectedVoice by remember { mutableStateOf(settings.selectedVoice().orEmpty()) }
    var menuOpen by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { result ->
            ttsReady = result == TextToSpeech.SUCCESS
            // Voice inventory is read after initialization by the composable effect.
        }
    }

    DisposableEffect(tts) {
        onDispose { tts.stop(); tts.shutdown() }
    }

    LaunchedEffect(ttsReady, preferFeminine) {
        if (ttsReady) {
            voices = tts.voices?.filter { it.locale.language in setOf("en", "hi") }?.sortedBy { it.name } ?: emptyList()
            val preferred = voices.firstOrNull { it.name == selectedVoice }
                ?: if (preferFeminine) voices.firstOrNull { it.name.contains("female", true) || it.name.contains("woman", true) || it.name.contains("fem", true) } else null
            if (preferred != null) {
                selectedVoice = preferred.name
                tts.voice = preferred
                settings.saveVoice(preferred.name)
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) { command = text; status = "Speech recognised. Review it before sending." }
        else status = "No speech was recognised."
    }

    fun startVoiceStandby() {
        runCatching { ContextCompat.startForegroundService(context, Intent(context, RaphaelWakeService::class.java)) }
            .onSuccess { status = "Voice standby started. A persistent notification provides the stop control." }
            .onFailure { status = "Android could not start microphone standby: " + (it.message ?: it.javaClass.simpleName) }
    }

    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoiceStandby()
        else status = "Microphone permission denied; voice standby was not started."
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                startVoiceStandby()
            } else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            status = "Notification permission is required for the visible voice standby control. Listening was not started."
        }
    }

    LaunchedEffect(Unit) {
        val pending = context.getSharedPreferences("raphael_voice_settings_v1", Context.MODE_PRIVATE).getString("pending_wake_command", null)
        if (!pending.isNullOrBlank()) {
            command = pending
            context.getSharedPreferences("raphael_voice_settings_v1", Context.MODE_PRIVATE).edit().remove("pending_wake_command").apply()
            status = "Wake phrase detected. Review the recognised command."
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == RaphaelWakeService.ACTION_WAKE_PHRASE) {
                    val recognized = intent.getStringExtra(RaphaelWakeService.EXTRA_COMMAND).orEmpty()
                    if (recognized.isNotBlank()) command = recognized
                    status = if (recognized.isBlank()) "Wake phrase detected. Say your request again or dictate below." else "Wake phrase detected. Review the recognised command."
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(RaphaelWakeService.ACTION_WAKE_PHRASE), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("RAPHAEL VOICE", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text("Microphone permission: " + if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) "Granted" else "Not granted", style = MaterialTheme.typography.bodySmall)
        Text("Notifications: " + if (NotificationManagerCompat.from(context).areNotificationsEnabled()) "Enabled" else "Disabled", style = MaterialTheme.typography.bodySmall)
        Text("Speech recognition uses the Android speech service available on your device. Offline recognition is not guaranteed.", style = MaterialTheme.typography.bodySmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Wake phrases", style = MaterialTheme.typography.titleMedium)
                Text("“Hey Raphael” · “Raphael, wake up”")
                Text("Listening is opt-in and visible through an ongoing foreground-service notification. Use its Stop listening action to turn the microphone off.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                        status = "Enable Raphael notifications in Android settings before starting visible voice standby."
                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        startVoiceStandby()
                    } else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                }, modifier = Modifier.fillMaxWidth()) { Text("Start voice standby") }
                OutlinedButton(onClick = {
                    context.stopService(Intent(context, RaphaelWakeService::class.java))
                    status = "Voice standby stop requested."
                }, modifier = Modifier.fillMaxWidth()) { Text("Stop voice standby") }
                if (Build.VERSION.SDK_INT >= 33) {
                    OutlinedButton(onClick = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) { Text("Allow notifications") }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Speech to text", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Raphael")
                    }
                    runCatching { speechLauncher.launch(intent) }.onFailure { status = "Speech recognizer unavailable on this device." }
                }, modifier = Modifier.fillMaxWidth()) { Text("Dictate a command") }
                OutlinedTextField(value = command, onValueChange = { command = it }, label = { Text("Recognised command") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Button(onClick = { if (command.isNotBlank()) onSendToChat(command.trim()) }, enabled = command.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Review in chat") }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Text to speech", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Prefer a feminine-sounding voice when available", modifier = Modifier.weight(1f))
                    Switch(checked = preferFeminine, onCheckedChange = { preferFeminine = it; settings.savePreference(it) })
                }
                Text("Android does not expose reliable voice-gender metadata. Voice names are only a hint; preview and choose the voice you prefer.", style = MaterialTheme.typography.bodySmall)
                Box {
                    OutlinedButton(onClick = { menuOpen = true }, enabled = voices.isNotEmpty()) { Text("Voice: ${voices.firstOrNull { it.name == selectedVoice }?.name ?: "System default"}") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        voices.forEach { voice ->
                            DropdownMenuItem(text = { Text(voice.name) }, onClick = {
                                selectedVoice = voice.name
                                settings.saveVoice(voice.name)
                                tts.voice = voice
                                menuOpen = false
                            })
                        }
                    }
                }
                OutlinedTextField(value = command, onValueChange = { command = it }, label = { Text("Text to speak") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Button(onClick = {
                    if (ttsReady && command.isNotBlank()) {
                        if (selectedVoice.isNotBlank()) voices.firstOrNull { it.name == selectedVoice }?.let { tts.voice = it }
                        tts.speak(command, TextToSpeech.QUEUE_FLUSH, null, "raphael-tts")
                    } else status = "Text-to-speech is not ready or the text is empty."
                }, modifier = Modifier.fillMaxWidth()) { Text("Speak") }
                OutlinedButton(onClick = { tts.stop(); status = "Speech interrupted." }, modifier = Modifier.fillMaxWidth()) { Text("Stop speech") }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall)
    }
}
