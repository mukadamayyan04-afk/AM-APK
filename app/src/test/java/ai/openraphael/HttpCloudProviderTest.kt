package ai.openraphael

import ai.openraphael.ai.*
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class HttpCloudProviderTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.shutdown() }

    @Test fun openAiCompatibleProviderSendsModelContextAndBearerCredential() = runBlocking {
        server.enqueue(MockResponse().setBody(
            """{"choices":[{"message":{"content":"hello from cloud"}}],"usage":{"prompt_tokens":4,"completion_tokens":3}}"""
        ))
        val provider = HttpCloudProvider(ProviderId.OPENAI, OkHttpClient())
        val result = provider.complete(
            ChatRequest(listOf(ChatMessage("user", "hello")), AgentType.CODING),
            ModelConfig("provider-test-model", server.url("/v1").toString().trimEnd('/')),
            "test-secret"
        )
        assertTrue(result is AiResult.Success)
        assertEquals("hello from cloud", (result as AiResult.Success).text)
        val request = server.takeRequest()
        assertEquals("Bearer test-secret", request.getHeader("Authorization"))
        assertEquals("provider-test-model", org.json.JSONObject(request.body.readUtf8()).getString("model"))
        assertTrue(request.body.toString().isNotEmpty())
    }

    @Test fun geminiUsesItsOwnApiKeyHeaderAndGenerateContentRoute() = runBlocking {
        server.enqueue(MockResponse().setBody(
            """{"candidates":[{"content":{"parts":[{"text":"gemini reply"}]}}],"usageMetadata":{"promptTokenCount":5,"candidatesTokenCount":2}}"""
        ))
        val provider = HttpCloudProvider(ProviderId.GEMINI, OkHttpClient())
        val result = provider.complete(
            ChatRequest(listOf(ChatMessage("user", "hello")), contextInstruction = "QA custom prompt directive"),
            ModelConfig("verified-test-model", server.url("/v1beta").toString().trimEnd('/')),
            "gemini-secret"
        )
        assertTrue(result is AiResult.Success)
        assertEquals("gemini reply", (result as AiResult.Success).text)
        val request = server.takeRequest()
        assertEquals("gemini-secret", request.getHeader("x-goog-api-key"))
        assertTrue(request.path!!.contains("/models/verified-test-model:generateContent"))
        val payload = org.json.JSONObject(request.body.readUtf8())
        val systemText = payload.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text")
        assertTrue(systemText.contains("QA custom prompt directive"))
    }

    @Test fun rateLimitIsRetryableAndAuthFailureIsNot() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("rate limited"))
        server.enqueue(MockResponse().setResponseCode(401).setBody("unauthorized"))
        val provider = HttpCloudProvider(ProviderId.OPENAI, OkHttpClient())
        val model = ModelConfig("test-model", server.url("/v1").toString().trimEnd('/'))
        val rate = provider.complete(ChatRequest(listOf(ChatMessage("user", "x"))), model, "key")
        val auth = provider.complete(ChatRequest(listOf(ChatMessage("user", "x"))), model, "key")
        assertTrue(rate is AiResult.Failure && rate.retryable)
        assertTrue(auth is AiResult.Failure && !auth.retryable)
    }

    @Test fun streamingDeliversDeltasInOrder() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody(
            "data: {\"choices\":[{\"delta\":{\"content\":\"one\"}}]}\n\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\" two\"}}]}\n\n" +
            "data: [DONE]\n\n"
        ))
        val provider = HttpCloudProvider(ProviderId.OPENAI, OkHttpClient())
        val visible = StringBuilder()
        val result = provider.stream(
            ChatRequest(listOf(ChatMessage("user", "hello"))),
            ModelConfig("test-model", server.url("/v1").toString().trimEnd('/')),
            "key"
        ) { visible.append(it) }
        assertTrue(result is AiResult.Success)
        assertEquals("one two", visible.toString())
        assertEquals("one two", (result as AiResult.Success).text)
    }
}
