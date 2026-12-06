package ai.openraphael.ai

import kotlinx.coroutines.delay

/**
 * Central cloud router. It only considers providers with both a stored credential and a model ID.
 * A stream is never failed over after its first visible token to avoid duplicated/contradictory output.
 */
class ProviderOrchestrator(
    private val settings: () -> ProviderSettings,
    private val keys: ProviderCredentialStore,
    private val providers: Map<ProviderId, CloudProvider> =
        ProviderId.entries.associateWith { HttpCloudProvider(it) },
    private val usage: UsageRecorder
) {
    fun availability(): List<ProviderAvailability> {
        val config = settings().validated()
        return config.priority.map { id ->
            val hasCredential = !keys.get(id.wireName).isNullOrBlank()
            val hasModel = !config.models[id]?.modelId.isNullOrBlank()
            ProviderAvailability(id, hasCredential && hasModel, hasCredential, hasModel)
        }
    }

    suspend fun complete(request: ChatRequest): AiResult = run(request, false) {}
    suspend fun stream(request: ChatRequest, onDelta: suspend (String) -> Unit): AiResult =
        run(request, true, onDelta)

    suspend fun test(id: ProviderId): AiResult {
        val config = settings().validated()
        val key = keys.get(id.wireName)
            ?: return AiResult.Failure("missing_key", "Save this provider API key first.", false)
        val model = config.models[id] ?: ModelConfig()
        if (model.modelId.isBlank()) {
            return AiResult.Failure("missing_model", "Set a verified model ID for this provider.", false)
        }
        val result = providers.getValue(id).testConnection(model, key)
        when (result) {
            is AiResult.Success -> result.usage?.let(usage::record)
            is AiResult.Failure -> usage.record(
                UsageRecord(id, model.modelId, null, null, System.currentTimeMillis(), "failure:" + result.code)
            )
        }
        return result
    }

    private suspend fun run(
        request: ChatRequest,
        streaming: Boolean,
        onDelta: suspend (String) -> Unit
    ): AiResult {
        val config = settings().validated()
        val order = listOf(config.selected) + config.priority.filterNot { it == config.selected }
        var last: AiResult = AiResult.Failure(
            "no_provider",
            "No configured cloud provider is available.",
            false
        )

        for (id in order) {
            val key = keys.get(id.wireName) ?: continue
            val model = config.models[id] ?: continue
            if (model.modelId.isBlank()) continue

            var attempt = 0
            var emitted = false
            while (true) {
                val result = if (streaming) {
                    providers.getValue(id).stream(request, model, key) { delta ->
                        emitted = true
                        onDelta(delta)
                    }
                } else {
                    providers.getValue(id).complete(request, model, key)
                }
                last = result

                when (result) {
                    is AiResult.Success -> {
                        result.usage?.let(usage::record)
                        return result
                    }
                    is AiResult.Failure -> {
                        // Metadata only: never persist prompts, responses, or credentials.
                        usage.record(
                            UsageRecord(id, model.modelId, null, null, System.currentTimeMillis(), "failure:" + result.code)
                        )
                        // Retry only transient errors on the same provider. Then try the next
                        // configured provider even for auth/model errors; keys are never shared.
                        if (emitted) return result
                        if (!result.retryable || attempt >= MAX_RETRIES) break
                        delay(RETRY_BASE_MS * (attempt + 1))
                        attempt++
                    }
                }
            }
        }
        return last
    }

    private companion object {
        const val MAX_RETRIES = 2
        const val RETRY_BASE_MS = 500L
    }
}
