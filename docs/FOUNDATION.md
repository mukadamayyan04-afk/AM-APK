# OpenRaphael — Stage 1 Foundation

## Identity and product boundary
- Product identity: OpenRaphael.
- Android application ID: `ai.openraphael`.
- Android is the first delivery target.
- Approved cloud providers: Gemini, OpenAI, OpenRouter, in that priority order.
- No Claude/Anthropic provider and no local LLM inference/fallback.
- "Hybrid" means cloud intelligence plus local Android capabilities (configuration, secure storage, memory persistence, voice/device integrations when separately implemented and permissioned).
- OpenJarvis is an upstream reference. AM-APK is the implementation repository.

## Architecture
1. Android presentation: Kotlin + Jetpack Compose + Navigation Compose.
2. App configuration: versioned `AppConfig` contract, persisted through Preferences DataStore.
3. Platform services: Android-native adapters, added only behind explicit interfaces and permissions.
4. Backend integration: provider-neutral HTTPS API client boundary to be added in the provider stage. The Android app must not embed provider secrets in assets or build-time frontend variables.
5. Cloud provider routing: Gemini -> OpenAI -> OpenRouter, with user-visible provider state and explicit failure reporting.
6. Observability: structured component-tagged Android logs; sensitive prompts, credentials and message contents must never be logged.

## Shared configuration contract
The Kotlin `AppConfig` is the current Android source of truth. Its schema version is explicit. Persisted fields are non-secret preferences only:
- schemaVersion
- displayName
- theme
- apiBaseUrl (HTTPS only)
- selectedProvider
- voiceEnabled

Provider credentials are intentionally excluded. A later provider implementation must use Android Keystore-backed encryption and must never write credentials to DataStore, logs, UI state snapshots, or repository files.

## Navigation
The foundation currently wires Home, Chat and Settings routes using Navigation Compose. Chat and Settings are honest integration placeholders, not claimed working product features. Additional destinations are added when their underlying feature exists.

## Frontend reuse strategy
OpenJarvis frontend is React 19 + TypeScript + Vite and contains reusable chat/layout/state components, but its desktop entry points depend on Tauri APIs, localStorage, desktop setup flows and desktop-only update/overlay behavior. Do not transplant the whole desktop app unchanged into Android.

Reuse plan:
- Preserve platform-neutral React components, styling, message rendering, and state logic as a separately buildable web UI.
- Put platform operations behind a Raphael platform adapter; Android WebView bridge/native calls must be capability-scoped and typed.
- Replace Tauri-only key storage, setup, shell, updater, global shortcut, autostart and overlay calls with Android-native adapters only when the relevant feature is implemented.
- Keep a native Compose shell as the initial Android host. A WebView/React surface is not enabled until bridge security, lifecycle, navigation, offline/error states and APK build tests are in place.
- Upstream React code has not yet been copied into AM-APK. No frontend reuse is claimed complete in this stage.

## Backend integration strategy
- Treat OpenJarvis Python/FastAPI modules as reusable source candidates, not as an Android runtime.
- Keep cloud provider calls behind a provider-neutral backend contract.
- Do not run a desktop process manager, Ollama, local inference engine, or desktop audio stack inside the Android app.
- Select and port compatible cloud/provider, agent and memory modules in later stages, preserving original source files in the upstream reference.
- Require HTTPS, explicit authentication, timeouts, typed errors, request IDs, and fail-closed authorization for deployed backend routes.

## Error and logging policy
- `RaphaelError` defines user-safe configuration, network and unexpected error categories.
- `RaphaelLogger` is component-tagged Android logging.
- Never log API keys, tokens, full prompts, private conversation text or personal data.
- User-facing errors should be actionable without exposing stack traces or secrets.

## Validation status
This is a project scaffold, not a production assistant. No provider calls, chat completion, voice service, Android actions, account login, or React frontend have been implemented by this commit. Run Android Gradle validation on a machine with Android SDK 36 and a compatible Gradle installation.
