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

## Stage 3 — emotional context and memory
- The chat client adds an explicit, bounded conversation-guidance field to provider requests. The guidance is generated from transparent phrase-based sentiment/emotion cues and is not a diagnosis or certainty.
- Signals include positive, sadness, frustration, confusion and stress; response style adapts to the cue. Light humor is optional and limited to positive, low-stakes messages.
- The prompt explicitly prohibits claims of consciousness, human feelings, personal attachment, or pressure to continue chatting.
- Long-term memory is separate from conversation history. Only manually submitted memory entries are stored, categorized as preferences, projects, tasks or notes. Search results are retrieved only when relevant to the current user query.
- Memory and opted-in chat history are encrypted with AES-GCM using non-exportable Android Keystore keys. Conversation history is OFF by default. Turning it OFF clears stored history. The prior silently persisted plaintext history preference file is cleared when the new store is initialized.
- Likely credentials, bearer tokens, private-key headers, payment-card-like numbers, email addresses and phone-number-like strings are blocked from memory writes and history snapshots. If a sensitive-looking item appears in a conversation snapshot, the entire snapshot is cleared rather than retaining adjacent turns.
- Memory UI supports explicit create, search, edit, delete and delete-all. Relevant saved notes may be included in requests to the configured cloud provider; this is disclosed in the Memory screen. No memory item is auto-created from chat.
- The memory and context features are local-device persistence; no account sync or cross-device restore is claimed.
