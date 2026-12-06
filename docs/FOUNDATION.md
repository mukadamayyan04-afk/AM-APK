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
4. Backend boundary: provider-neutral `RaphaelBackend` interface and typed `BackendResult`/health DTOs. The actual HTTPS transport and server routes are deliberately deferred to the backend implementation stage; no fake adapter is registered.
5. Cloud provider routing: Gemini -> OpenAI -> OpenRouter, with user-visible provider state and explicit failure reporting.
6. Observability: component-tagged Android logs; sensitive prompts, credentials and message contents must never be logged.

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
The foundation wires Home, Chat and Settings routes using Navigation Compose. Chat and Settings are navigation destinations only; no chat or settings feature is claimed operational until its backing implementation is added.

## Frontend reuse
- Reused the dependency-free, platform-neutral OpenJarvis message text helper as `frontend/shared/message-text.ts`.
- Kept the reusable helper separate from the native Android module so it can be consumed by a future React/WebView frontend or tested independently.
- Did not copy the full React app or desktop-only modules. The existing frontend imports Tauri APIs and browser-specific state/network integrations; bringing the entire UI into Android before the native bridge and backend contract are ready would create a misleading, insecure partial port.
- The frontend adapter requirements and future integration gate are recorded in `frontend/README.md` and `frontend/shared/README.md`.

## Backend integration strategy
- Treat OpenJarvis Python/FastAPI modules as reusable source candidates, not as an Android runtime.
- Android calls a provider-neutral backend contract; provider credentials remain server-side where possible.
- The concrete backend transport must enforce HTTPS, authentication, bounded timeouts, typed errors, request IDs, cancellation, and fail-closed authorization.
- Do not run a desktop process manager, Ollama, local inference engine, or desktop audio stack inside the Android app.
- Select and port compatible cloud/provider, agent and memory modules in later stages, preserving original source files in the upstream reference.

## Error and logging policy
- `RaphaelError` defines user-safe configuration, network and unexpected error categories.
- `BackendResult` carries typed success/failure information and optional request correlation metadata.
- `RaphaelLogger` is component-tagged Android logging.
- Never log API keys, tokens, full prompts, private conversation text or personal data.
- User-facing errors should be actionable without exposing stack traces or secrets.

## Validation status
Android unit tests and debug APK assembly are enforced by `.github/workflows/android.yml`. The CI run that used Compose BOM 2026.11.01 failed because it selected AndroidX artifacts requiring AGP 9.1 / compileSdk 37. Stage 1 pins the dependency family to the AGP 8.13.2 / compileSdk 36 compatibility line; this fix must pass a fresh CI run before the stage is marked complete.
