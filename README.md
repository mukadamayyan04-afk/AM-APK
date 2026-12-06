# OpenRaphael

OpenRaphael is an Android-first personal AI assistant project adapted from reusable OpenJarvis architecture.

## Current foundation

- Native Android app: Kotlin + Jetpack Compose
- Application ID: `ai.openraphael`
- Minimum Android version: API 26
- Navigation: Home, Chat, Settings
- Persistent non-secret preferences: Android Preferences DataStore
- Approved cloud provider order: Gemini, OpenAI, OpenRouter
- Provider secrets are not part of app configuration and must be stored through Android Keystore-backed storage in the provider implementation stage.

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

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Scope honesty

This repository currently contains the Android foundation only. Chat, cloud provider calls, voice, Android actions, account sign-in, and the upstream React UI have not yet been integrated. The frontend reuse boundary and backend integration strategy are documented in [docs/FOUNDATION.md](docs/FOUNDATION.md) and [frontend/README.md](frontend/README.md).

OpenJarvis is an upstream reference; implementation changes belong in this repository. Original upstream local-model source files are not modified or deleted.
