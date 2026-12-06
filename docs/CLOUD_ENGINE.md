# OpenRaphael Cloud AI Engine

## Supported providers

The Android runtime supports exactly Gemini, OpenAI, and OpenRouter. Claude/Anthropic is not included. Local LLM inference and local-model fallback are not activated; upstream local-model source files are left untouched.

## Configuration

Open Settings → Cloud Providers. Save an API key, exact provider-issued model ID, and optional HTTPS base URL. Model identifiers intentionally default to blank: Raphael does not guess model names. Provider credentials are encrypted using an AES-GCM key held by Android Keystore; only ciphertext is stored in app-private preferences. Keys are never included in usage logs.

Primary provider is attempted first. Remaining providers follow the persisted priority order, but only when a credential and model ID are configured. Transient network, timeout, rate-limit, and server errors receive bounded retries; non-retryable authorization/configuration errors stop fallback. A stream that has already emitted text is not retried or failed over, preventing duplicated partial answers.

## Requests and agents

The central ProviderOrchestrator sends the conversation history and one of seven agent instruction profiles: general assistant, research, coding, file analysis, task management, Android operations, and automation. Agent profiles define behavior only; they do not grant file access, Android permissions, or execution tools. Android actions require separate native implementation and user permission.

Gemini uses its generateContent / streamGenerateContent API. OpenAI and OpenRouter use the OpenAI-compatible chat completions interface. Streaming is parsed as server-sent events. Usage metadata is recorded when the provider returns it; usage history is bounded to 200 records and excludes prompts and completions.

## Honest limitations

- A provider test is a real minimal generation request and may consume provider quota.
- The user must enter a currently valid model ID and their own API key.
- Model discovery/catalog sync is not implemented; no model ID is fabricated.
- Chat history is retained locally in app-private storage for this single conversation UI. It is not cloud-synced.
- Agent execution tools, research browsing, file pickers/analysis pipelines, Android actions, and automation runners are separate stages and are not claimed operational here.
- Real provider credentials and live provider calls have not been exercised by CI. CI validates compilation, unit tests, and APK packaging only.
