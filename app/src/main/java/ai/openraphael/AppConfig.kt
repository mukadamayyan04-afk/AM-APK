package ai.openraphael

/**
 * App-wide, versioned configuration contract.
 * Secrets are deliberately excluded; provider credentials belong in Android Keystore-backed storage.
 */
data class AppConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val displayName: String = "OpenRaphael",
    val theme: String = "dark",
    val apiBaseUrl: String = "",
    val selectedProvider: String = "gemini",
    val voiceEnabled: Boolean = false
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        val supportedProviders = setOf("gemini", "openai", "openrouter")
    }

    fun validated(): AppConfig {
        require(schemaVersion == CURRENT_SCHEMA_VERSION) { "Unsupported config schema: $schemaVersion" }
        require(theme in setOf("dark", "light", "system")) { "Unsupported theme" }
        require(selectedProvider in supportedProviders) { "Unsupported AI provider" }
        require(apiBaseUrl.isBlank() || apiBaseUrl.startsWith("https://")) {
            "API base URL must use HTTPS"
        }
        return this
    }
}
