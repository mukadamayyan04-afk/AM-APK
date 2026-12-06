# Frontend reuse boundary

The upstream OpenJarvis React frontend is a reuse candidate, not yet copied into this repository.

Before bringing it across:
1. Audit each Tauri-dependent import and feature gate.
2. Keep platform-neutral React UI, message rendering, styles and state logic.
3. Route platform-specific work through a typed Raphael adapter.
4. Implement an Android WebView bridge with an allowlisted command surface, origin checks, lifecycle handling and explicit runtime permissions before enabling it.
5. Replace desktop-only APIs (shell, updater, autostart, global shortcuts, overlay, desktop keychain and local server startup) with Android implementations only when the feature is genuinely supported.
6. Run frontend typecheck, unit tests, production build and Android WebView integration tests.

Do not expose provider keys to JavaScript, localStorage, bundled assets or analytics.
