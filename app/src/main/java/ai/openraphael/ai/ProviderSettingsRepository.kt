package ai.openraphael.ai

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.providerDataStore by preferencesDataStore(name="raphael_provider_settings")

/** Model IDs and endpoint overrides are user-configurable; no provider model is assumed. */
class ProviderSettingsRepository(private val context:Context) {
 private val selected=stringPreferencesKey("selected_provider")
 private val priority=stringPreferencesKey("provider_priority")
 private fun model(id:ProviderId)=stringPreferencesKey(id.wireName+"_model_id")
 private fun endpoint(id:ProviderId)=stringPreferencesKey(id.wireName+"_base_url")
 val settings:Flow<ProviderSettings> = context.providerDataStore.data.map { p ->
  ProviderSettings(selected=runCatching { ProviderId.parse(p[selected] ?: ProviderId.GEMINI.wireName) }.getOrDefault(ProviderId.GEMINI),
   models=ProviderId.entries.associateWith{id->ModelConfig(p[model(id)]?:"",p[endpoint(id)]?:"")},
   priority=(p[priority]?.split(",")?.mapNotNull { value -> ProviderId.entries.firstOrNull { it.wireName==value } } ?: ProviderId.priority).let { if(it.toSet()==ProviderId.entries.toSet() && it.size==ProviderId.entries.size) it else ProviderId.priority }).validated()
 }
 suspend fun save(value:ProviderSettings) {
  val v=value.validated()
  context.providerDataStore.edit { p ->
   p[selected]=v.selected.wireName
   p[priority]=v.priority.joinToString(","){it.wireName}
   ProviderId.entries.forEach{id->val m=v.models[id]?:ModelConfig();p[model(id)]=m.modelId;p[endpoint(id)]=m.baseUrl}
  }
 }
}
