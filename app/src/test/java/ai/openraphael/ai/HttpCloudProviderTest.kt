package ai.openraphael.ai

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class HttpCloudProviderTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient

    @Before fun startServer() {
        val certificate = HeldCertificate.Builder().commonName("localhost").addSubjectAlternativeName("localhost").addSubjectAlternativeName("127.0.0.1").build()
        val serverCertificates = HandshakeCertificates.Builder()
            .heldCertificate(certificate)
            .build()
        val clientCertificates = HandshakeCertificates.Builder()
            .addTrustedCertificate(certificate.certificate)
            .build()
        client = OkHttpClient.Builder()
            .sslSocketFactory(clientCertificates.sslSocketFactory(), clientCertificates.trustManager)
            .connectTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.start()
    }

    private fun endpoint(path: String) = server.url(path).newBuilder().host("127.0.0.1").build().toString()

    @After fun stopServer() {
        server.shutdown()
    }

    @Test fun openAiCompatibleProviderSendsModelContextAndBearerCredential() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"choices":[{"message":{"content":"Hello from cloud"}}],"usage":{"prompt_tokens":7,"completion_tokens":3}}"""
        ))
        val result = HttpCloudProvider(ProviderId.OPENAI, client).complete(
            ChatRequest(listOf(ChatMessage("user", "Keep this context"))),
            ModelConfig("verified-model", endpoint("/v1")),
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
        val result = HttpCloudProvider(ProviderId.GEMINI, client).complete(
            ChatRequest(listOf(ChatMessage("user", "Test Gemini"))),
            ModelConfig("verified-gemini-model", endpoint("/v1beta")),
            "gemini-test-key"
        )
        assertTrue("Provider returned: $result", result is AiResult.Success)
        assertEquals("Gemini response", (result as AiResult.Success).text)
        val request = server.takeRequest()
        assertEquals("/v1beta/models/verified-gemini-model:generateContent", request.path)
        assertEquals("gemini-test-key", request.getHeader("x-goog-api-key"))
        assertNull(request.getHeader("Authorization"))
    }

    @Test fun rateLimitIsMarkedRetryableWithoutExposingProviderBody() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("private provider diagnostic"))
        val result = HttpCloudProvider(ProviderId.OPENROUTER, client).complete(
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
