# Stage 6 — Final Android Verification

## Build configuration
- Application ID: `ai.openraphael`
- Minimum SDK: 26
- Target / compile SDK: 36
- Java: 17
- Gradle: 8.13

## Reproducible build commands
From the repository root:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The debug APK output is:

`app/build/outputs/apk/debug/app-debug.apk`

Android emulator instrumentation tests:

```bash
gradle :app:connectedDebugAndroidTest
```

## Automated coverage
- JVM unit tests cover provider configuration and HTTP adapter behavior, retry/fallback rules, SSE streaming, memory privacy and codec behavior, task/project/reminder core logic, file-analysis policy, emotional-intelligence rules and wake-phrase parsing.
- MockWebServer tests exercise request formatting and error handling without using real API credentials or consuming provider quota.
- Android instrumentation tests launch MainActivity, open the navigation drawer, then navigate to Settings and Custom Prompt Center, and verify prompt/feature persistence plus Android Keystore-backed memory and provider credential persistence.
- CI runs JVM tests, assembles the debug APK, boots an Android emulator and runs connected instrumentation tests before uploading the APK artifact.

## Verification boundaries
- No login/account or remote session system is implemented; the app is currently device-local.
- Live Gemini/OpenAI/OpenRouter credentials are not available to CI. Provider connectivity is tested with mocked HTTP responses, not live vendor endpoints.
- Wake phrase parsing is unit-tested. Actual microphone recognition, speech service behavior, interruption and OEM background behavior require physical-device testing; the current recognizer is not a dedicated low-power wake-word engine.
- Task, memory and prompt stores are local. Reminders use WorkManager and can be delayed by Android power-management policies.
- Agent profiles are cloud prompt presets, not autonomous agents that execute external tools.
- Android actions are limited to user-confirmed visible app launches and settings handoff.
- A successful emulator launch test verifies installation/startup in the CI emulator, not every OEM-specific behavior on a Redmi device.

## Security and storage
- Provider credentials use AES-GCM with a non-exportable Android Keystore key.
- Memory, operator data, opt-in chat history and custom prompts use the Android Keystore-backed encrypted local vault.
- Chat history is off by default and is cleared when disabled; likely sensitive content blocks persistence.
- Usage/activity records are metadata-only and bounded.
- Android app backup is disabled.
- Feature flags and non-secret UI preferences are app-private local preferences. Android runtime permissions remain controlled by the OS.

## Release signing
No release signing configuration or keystore is present in the repository's Gradle configuration. A signed release APK is therefore not produced by this workflow. Do not add signing credentials to source control. Configure signing through protected CI secrets and a secure keystore before distributing a release build.

## Physical-device QA still required
On a real target device, verify permission grant/revocation, speech recognizer availability, microphone foreground-service lifecycle, TTS voice availability, keyboard/IME resizing, WorkManager delivery under battery restrictions, network transitions and long-session stability.
