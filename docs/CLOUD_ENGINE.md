# OpenRaphael Cloud AI Engine

## Supported providers
The Android runtime supports exactly Gemini, OpenAI, and OpenRouter, in that default priority order. Claude/Anthropic is excluded. Local LLM inference and local-model fallback are not activated; original local-model source files are preserved.

## Credentials and configuration
Open Settings → Cloud Providers. Enter the provider-issued API key and exact model ID, then save. Model IDs are blank by default: Raphael never invents or silently substitutes model names. Optional endpoint overrides must use HTTPS. API credentials are encrypted with AES-GCM using a non-exportable Android Keystore key; only ciphertext is stored in app-private preferences. Keys are never included in logs.

## Routing and availability
The selected provider is attempted first, followed by the persisted provider priority. A provider is considered configured only when both a credential and model ID exist. The availability snapshot is a local configuration check, not a claim that the provider's servers are reachable. Use Test connection for a real minimal generation request; this may consume provider quota.

Transient network, timeout, rate-limit, and server failures receive bounded retries. After retries, the orchestrator tries the next configured provider, including when a credential or model is rejected. Credentials are never copied between providers. Streaming stops failover after the first emitted token to prevent duplicate partial answers.

## Requests, context, streaming and agents
The central ProviderOrchestrator sends the retained conversation context and one of seven instruction profiles: general assistant, research, coding, file analysis, task management, Android operations, and automation. Gemini uses generateContent / streamGenerateContent; OpenAI and OpenRouter use the OpenAI-compatible chat completions interface. Streaming is parsed as server-sent events. Usage metadata is recorded when returned by the provider; failures also create metadata-only outcome records. Usage history is bounded to 200 records.

Agent profiles are instruction presets, not execution permissions. They do not independently browse the web, access files, invoke Android APIs, or run automations. Those capabilities require separate tool implementations and explicit permissions in later stages.

## Honest limitations
- The user must supply a valid provider key and exact model ID.
- Model catalog discovery is not implemented.
- Chat history is local to the app and this single conversation UI; it is not cloud-synced.
- CI uses a local MockWebServer to verify provider request paths, credential header placement, response parsing and retryable HTTP errors; it never uses real API credentials or consumes provider quota.
- Agent profiles are instruction presets, not autonomous tool agents. Research browsing, file-system access, Android actions and automation execution are separate permissioned integrations and are not claimed as implemented by this cloud-engine stage.
