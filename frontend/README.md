# Frontend reuse boundary

The OpenJarvis React 19 + TypeScript + Vite frontend is a reuse candidate, not a drop-in Android UI. The desktop app contains Tauri-dependent modules and browser-specific state/network code.

## Reuse delivered in Stage 1
- `shared/message-text.ts`: dependency-free message text and speech-formatting helpers adapted from the upstream frontend.
- The helper is intentionally isolated from Tauri, DOM, storage, and network dependencies.

## Android integration gate
Before embedding the full React application in an Android WebView:
1. Audit every Tauri-dependent import and desktop feature gate.
2. Keep platform-neutral React components, message rendering, styles and state logic.
3. Route platform operations through a typed Raphael platform adapter.
4. Implement an Android WebView bridge with origin checks, a narrow allowlist, explicit runtime permissions, lifecycle handling, and request/response correlation.
5. Replace desktop-only APIs (shell, updater, autostart, global shortcuts, overlay, desktop keychain and local server startup) with Android-native implementations only when genuinely supported.
6. Run frontend typecheck, unit tests, production build and Android WebView integration tests.

Never expose provider keys to JavaScript, localStorage, bundled assets or analytics.
