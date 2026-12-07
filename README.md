# OpenRaphael

OpenRaphael is an Android-first personal AI assistant adapted from reusable OpenJarvis architecture. The implementation lives in this repository; OpenJarvis is an upstream reference only.

## Current Android capabilities

- Kotlin + Jetpack Compose app, application ID `ai.openraphael`, minimum Android API 26.
- Cloud providers: Gemini, OpenAI and OpenRouter. No Claude provider and no local LLM inference/fallback.
- Provider credentials encrypted with Android Keystore-backed AES-GCM.
- Streaming chat, bounded retries, provider fallback and selectable role-specific agent profiles.
- Emotional response guidance based on tentative phrase-based sentiment cues; never claims consciousness or human feelings.
- Manual, searchable, editable and deletable long-term memory for preferences, projects, tasks and notes.
- Memory and opted-in conversation history encrypted at rest. Conversation history is OFF by default.
- Likely credentials and sensitive identifiers are blocked from memory/history storage.
- Four primary destinations (Home, Chat, Voice, Tasks) with a labeled navigation drawer for secondary modules.
- JARVIS-inspired interface: animated reactor dashboard, voice visualizer, four primary destinations, and a labeled drawer for Agent/Automation/Permissions/Activity centers, Feature Configuration, Custom Prompt Center and Settings.
- Projects, tasks, WorkManager reminders, execution reports and Raphael-owned activity logs.
- Confirmed launching of visible installed apps; browser-based research handoff.
- User-selected text/source/Markdown/JSON file analysis (80 KB cap) and Markdown response export.
- Explicit microphone foreground service for the wake phrases “Hey Raphael” and “Raphael, wake up”; Android STT, selectable system TTS voices and interrupt controls.

## Build

Requirements:
- JDK 17
- Android SDK platform 36
- Gradle 8.13

Commands:
```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`. CI publishes it as the `openraphael-debug-apk` artifact for 14 days.

## Signed release APK

A signed release workflow is available under **Actions → Signed Android release → Run workflow**. Before running it, configure these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded contents of your own Android signing keystore.
- `ANDROID_KEYSTORE_PASSWORD`: keystore password.
- `ANDROID_KEY_ALIAS`: signing key alias.
- `ANDROID_KEY_PASSWORD`: key password.

Create and retain your own keystore securely; never commit it or paste passwords into chat. Keep a protected backup: losing the keystore can prevent future updates from being accepted as updates to the same Play-distributed app. The workflow checks the APK signature before publishing the artifact. Until all four secrets are configured and the workflow succeeds, there is no signed release APK.

## Important limits

- Users must provide their own provider API key and exact model ID.
- Emotion cues are estimates from message text, not reliable mind-reading or diagnosis.
- Only user-submitted memory entries are saved; relevant matches may be sent to the selected cloud provider with a chat request.
- Conversation history requires explicit opt-in and is stored only on this device.
- Agent profiles are not autonomous execution tools. Web research, arbitrary file access, Android actions and automation execution need separate permissioned integrations.
- No consciousness, human emotions, or personal attachment is claimed.

Reminder timing is deferrable, offline speech recognition is not guaranteed, and physical-device voice testing remains required. See [docs/FOUNDATION.md](docs/FOUNDATION.md), [docs/CLOUD_ENGINE.md](docs/CLOUD_ENGINE.md) and [docs/OPERATOR_VOICE.md](docs/OPERATOR_VOICE.md) and [docs/DEVICE_TEST_CHECKLIST.md](docs/DEVICE_TEST_CHECKLIST.md).
