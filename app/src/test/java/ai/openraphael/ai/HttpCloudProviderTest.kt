package ai.openraphael.ai

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class HttpCloudProviderTest {
    private lateinit var server: MockWebServer

    @Before fun startServer() {
        server = MockWebServer()
        server.start()
    }

    @After fun stopServer() {
        server.shutdown()
    }

    @Test fun openAiCompatibleProviderSendsModelContextAndBearerCredential() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"choices":[{"message":{"content":"Hello from cloud"}}],"usage":{"prompt_tokens":7,"completion_tokens":3}}"""
        ))
        val provider = HttpCloudProvider(ProviderId.OPENAI)
        val result = provider.complete(
            ChatRequest(listOf(ChatMessage("user", "Keep this context"))),
            ModelConfig("verified-model", server.url("/v1").toString()),
            "test-secret"
        )
        assertTrue("Provider returned: $result", result is AiResult.Success)
        assertEquals("Hello from cloud", (result as AiResult.Success).text)
        val request = server.takeRequest()
        assertEquals("/v1/chat/completions", request.path)
        assertEquals("Bearer test-secret", request.getHeader("Authorization"))
        val payload = request.body.readUtf8()
        assertTrue(payload.contains("Keep this context"))
        assertTrue(payload.contains("verified-model"))
    }

    @Test fun geminiUsesApiKeyHeaderAndGenerateContentContract() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"candidates":[{"content":{"parts":[{"text":"Gemini response"}]}}],"usageMetadata":{"promptTokenCount":5,"candidatesTokenCount":2}}"""
        ))
        val provider = HttpCloudProvider(ProviderId.GEMINI)
        val result = provider.complete(
            ChatRequest(listOf(ChatMessage("user", "Test Gemini"))),
            ModelConfig("verified-gemini-model", server.url("/v1beta").toString()),
            "gemini-test-key"
        )
        assertTrue(result is AiResult.Success)
        assertEquals("Gemini response", (result as AiResult.Success).text)
        val request = server.takeRequest()
        assertEquals("/v1beta/models/verified-gemini-model:generateContent", request.path)
        assertEquals("gemini-test-key", request.getHeader("x-goog-api-key"))
        assertNull(request.getHeader("Authorization"))
    }

    @Test fun rateLimitIsMarkedRetryableWithoutExposingProviderBody() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("private provider diagnostic"))
        val result = HttpCloudProvider(ProviderId.OPENROUTER).complete(
            ChatRequest(listOf(ChatMessage("user", "hello"))),
            ModelConfig("vendor/model", server.url("/v1").toString()),
            "router-key"
        )
        assertTrue(result is AiResult.Failure)
        assertEquals("Provider returned: $result", "http_429", (result as AiResult.Failure).code)
        assertTrue(result.retryable)
        assertFalse(result.message.contains("private provider diagnostic"))
    }
}
