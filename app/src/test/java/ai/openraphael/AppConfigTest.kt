package ai.openraphael

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AppConfigTest {
    @Test
    fun defaultConfigUsesApprovedProvider() {
        assertEquals("gemini", AppConfig().selectedProvider)
    }

    @Test
    fun acceptsOnlyApprovedProviders() {
        assertEquals("openai", AppConfig(selectedProvider = "openai").validated().selectedProvider)
        assertThrows(IllegalArgumentException::class.java) {
            AppConfig(selectedProvider = "anthropic").validated()
        }
    }

    @Test
    fun rejectsNonHttpsApiEndpoint() {
        assertThrows(IllegalArgumentException::class.java) {
            AppConfig(apiBaseUrl = "http://example.invalid").validated()
        }
    }
}
