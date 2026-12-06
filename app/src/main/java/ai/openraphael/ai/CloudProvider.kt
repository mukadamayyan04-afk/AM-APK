package ai.openraphael.ai

interface ProviderCredentialStore {
    fun get(provider: String): String?
}

interface UsageRecorder {
    fun record(record: UsageRecord)
}

data class ProviderAvailability(
    val provider: ProviderId,
    val configured: Boolean,
    val hasCredential: Boolean,
    val hasModel: Boolean
)

interface CloudProvider {
    val id: ProviderId
    suspend fun complete(request: ChatRequest, model: ModelConfig, apiKey: String): AiResult
    suspend fun stream(
        request: ChatRequest,
        model: ModelConfig,
        apiKey: String,
        onDelta: suspend (String) -> Unit
    ): AiResult
    suspend fun testConnection(model: ModelConfig, apiKey: String): AiResult
}
