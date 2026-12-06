# Shared frontend modules

The `message-text.ts` module is a platform-neutral utility adapted from the OpenJarvis frontend's message-text helper. It contains no Tauri imports, browser APIs, network calls, or third-party dependencies.

This is intentionally a small, verified reuse slice. The complete upstream React application is not copied into the Android app because its current entry points and chat composer depend on desktop-oriented APIs, browser storage, and a backend contract that has not yet been ported. React/WebView integration remains gated on a typed, allowlisted bridge and lifecycle/security tests.

Upstream reference: `open-jarvis/OpenJarvis/frontend/src/lib/message-text.ts`.
