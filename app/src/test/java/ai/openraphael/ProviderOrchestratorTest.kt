package ai.openraphael

import ai.openraphael.ai.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ProviderOrchestratorTest {
    private class Keys(private val values: Map<String, String>) : ProviderCredentialStore {
        override fun get(provider: String): String? = values[provider]
    }

    private class Recorder : UsageRecorder {
        val records = mutableListOf<UsageRecord>()
        override fun record(record: UsageRecord) { records += record }
    }

    private class FakeProvider(
        override val id: ProviderId,
        private val result: AiResult,
        private val streamDelta: String? = null
    ) : CloudProvider {
        var calls = 0
        override suspend fun complete(request: ChatRequest, model: ModelConfig, apiKey: String): AiResult {
            calls++
            return result
        }
        override suspend fun stream(request: ChatRequest, model: ModelConfig, apiKey: String, onDelta: suspend (String) -> Unit): AiResult {
            calls++
            streamDelta?.let { onDelta(it) }
            return result
        }
        override suspend fun testConnection(model: ModelConfig, apiKey: String): AiResult = result
    }

    private fun settings() = ProviderSettings(
        models = ProviderId.entries.associateWith { ModelConfig("test-model") }
    )

    @Test fun availabilityRequiresCredentialAndModel() {
        val router = ProviderOrchestrator({ settings() }, Keys(mapOf("gemini" to "key", "openai" to "key")), usage = Recorder())
        val states = router.availability().associateBy { it.provider }
        assertTrue(states.getValue(ProviderId.GEMINI).configured)
        assertTrue(states.getValue(ProviderId.OPENAI).configured)
        assertFalse(states.getValue(ProviderId.OPENROUTER).configured)
    }

    @Test fun selectedProviderRunsFirstThenFallsBackAfterAuthFailure() = runBlocking {
        val gemini = FakeProvider(ProviderId.GEMINI, AiResult.Failure("http_401", "Rejected", false))
        val openai = FakeProvider(ProviderId.OPENAI, AiResult.Success("answer", ProviderId.OPENAI, "test-model", null))
        val router = ProviderOrchestrator(
            { settings() },
            Keys(mapOf("gemini" to "gemini-key", "openai" to "openai-key")),
            mapOf(ProviderId.GEMINI to gemini, ProviderId.OPENAI to openai),
            Recorder()
        )
        val result = router.complete(ChatRequest(listOf(ChatMessage("user", "hello"))))
        assertTrue(result is AiResult.Success)
        assertEquals(1, gemini.calls)
        assertEquals(1, openai.calls)
    }

    @Test fun nonRetryableFailureIsRecordedWithoutSensitiveContent() = runBlocking {
        val recorder = Recorder()
        val gemini = FakeProvider(ProviderId.GEMINI, AiResult.Failure("http_401", "Rejected", false))
        val router = ProviderOrchestrator(
            { settings() }, Keys(mapOf("gemini" to "never-log-this-key")),
            mapOf(ProviderId.GEMINI to gemini), recorder
        )
        router.complete(ChatRequest(listOf(ChatMessage("user", "private prompt"))))
        assertEquals(1, recorder.records.size)
        assertEquals("failure:http_401", recorder.records.single().outcome)
        assertNull(recorder.records.single().inputTokens)
    }

    @Test fun connectionTestRejectsMissingModelBeforeNetwork() = runBlocking {
        val gemini = FakeProvider(ProviderId.GEMINI, AiResult.Success("OK", ProviderId.GEMINI, "test-model", null))
        val noModel = ProviderSettings()
        val router = ProviderOrchestrator(
            { noModel }, Keys(mapOf("gemini" to "key")), mapOf(ProviderId.GEMINI to gemini), Recorder()
        )
        val result = router.test(ProviderId.GEMINI)
        assertTrue(result is AiResult.Failure)
        assertEquals("missing_model", (result as AiResult.Failure).code)
        assertEquals(0, gemini.calls)
    }

    @Test fun transientFailureRetriesTwiceBeforeFailover() = runBlocking {
        val gemini = FakeProvider(ProviderId.GEMINI, AiResult.Failure("network_error", "offline", true))
        val openai = FakeProvider(ProviderId.OPENAI, AiResult.Success("fallback", ProviderId.OPENAI, "test-model", null))
        val router = ProviderOrchestrator(
            { settings() }, Keys(mapOf("gemini" to "g-key", "openai" to "o-key")),
            mapOf(ProviderId.GEMINI to gemini, ProviderId.OPENAI to openai), Recorder()
        )
        val result = router.complete(ChatRequest(listOf(ChatMessage("user", "hello"))))
        assertTrue(result is AiResult.Success)
        assertEquals(3, gemini.calls)
        assertEquals(1, openai.calls)
    }

    @Test fun streamingDoesNotFailOverAfterVisiblePartialOutput() = runBlocking {
        val gemini = FakeProvider(
            ProviderId.GEMINI, AiResult.Failure("network_error", "stream ended", true), "partial"
        )
        val openai = FakeProvider(ProviderId.OPENAI, AiResult.Success("fallback", ProviderId.OPENAI, "test-model", null))
        val router = ProviderOrchestrator(
            { settings() }, Keys(mapOf("gemini" to "g-key", "openai" to "o-key")),
            mapOf(ProviderId.GEMINI to gemini, ProviderId.OPENAI to openai), Recorder()
        )
        val visible = StringBuilder()
        val result = router.stream(ChatRequest(listOf(ChatMessage("user", "hello")))) { visible.append(it) }
        assertTrue(result is AiResult.Failure)
        assertEquals("partial", visible.toString())
        assertEquals(1, gemini.calls)
        assertEquals(0, openai.calls)
    }

    @Test fun noUnconfiguredProviderIsCalled() = runBlocking {
        val gemini = FakeProvider(ProviderId.GEMINI, AiResult.Success("unexpected", ProviderId.GEMINI, "test-model", null))
        val router = ProviderOrchestrator({ settings() }, Keys(emptyMap()), mapOf(ProviderId.GEMINI to gemini), Recorder())
        assertTrue(router.complete(ChatRequest(listOf(ChatMessage("user", "hello")))) is AiResult.Failure)
        assertEquals(0, gemini.calls)
    }
}
