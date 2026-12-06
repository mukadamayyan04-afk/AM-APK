package ai.openraphael

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.raphaelDataStore by preferencesDataStore(name = "raphael_config")

class ConfigRepository(private val context: Context) {
    private object Keys {
        val schema = intPreferencesKey("schema_version")
        val displayName = stringPreferencesKey("display_name")
        val theme = stringPreferencesKey("theme")
        val apiBaseUrl = stringPreferencesKey("api_base_url")
        val provider = stringPreferencesKey("selected_provider")
        val voiceEnabled = booleanPreferencesKey("voice_enabled")
    }

    val config: Flow<AppConfig> = context.raphaelDataStore.data
        .catch { error ->
            if (error is IOException) {
                RaphaelLogger.error("ConfigRepository", "Config read failed; using safe defaults", error)
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else throw error
        }
        .map { prefs ->
            AppConfig(
                schemaVersion = prefs[Keys.schema] ?: AppConfig.CURRENT_SCHEMA_VERSION,
                displayName = prefs[Keys.displayName] ?: "OpenRaphael",
                theme = prefs[Keys.theme] ?: "dark",
                apiBaseUrl = prefs[Keys.apiBaseUrl] ?: "",
                selectedProvider = prefs[Keys.provider] ?: "gemini",
                voiceEnabled = prefs[Keys.voiceEnabled] ?: false
            ).validated()
        }

    suspend fun update(transform: (AppConfig) -> AppConfig) {
        val current = configSafeSnapshot()
        val next = transform(current).validated()
        context.raphaelDataStore.edit { prefs ->
            prefs[Keys.schema] = next.schemaVersion
            prefs[Keys.displayName] = next.displayName
            prefs[Keys.theme] = next.theme
            prefs[Keys.apiBaseUrl] = next.apiBaseUrl
            prefs[Keys.provider] = next.selectedProvider
            prefs[Keys.voiceEnabled] = next.voiceEnabled
        }
        RaphaelLogger.info("ConfigRepository", "Configuration updated")
    }

    private suspend fun configSafeSnapshot(): AppConfig =
        kotlinx.coroutines.flow.first(config)
}
