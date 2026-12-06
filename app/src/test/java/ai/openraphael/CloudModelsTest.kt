package ai.openraphael

import ai.openraphael.ai.*
import org.junit.Assert.*
import org.junit.Test

class CloudModelsTest {
 @Test fun providerOrderAndAllowlistAreExact(){assertEquals(listOf(ProviderId.GEMINI,ProviderId.OPENAI,ProviderId.OPENROUTER),ProviderId.priority);assertEquals(setOf("gemini","openai","openrouter"),ProviderId.entries.map{it.wireName}.toSet())}
 @Test fun modelIdsAreNeverAssumed(){assertTrue(ProviderSettings().models.values.all{it.modelId.isBlank()})}
 @Test fun sevenAgentProfilesExist(){assertEquals(7,AgentType.entries.size);assertEquals(7,AgentType.entries.map{systemInstruction(it)}.toSet().size)}
 @Test fun unsafeCustomEndpointIsRejected(){assertThrows(IllegalArgumentException::class.java){ProviderSettings(models=ProviderId.entries.associateWith{ModelConfig("model","http://bad.example")}).validated()}}
 @Test fun endpointCredentialsAndQueryAreRejected(){
  assertThrows(IllegalArgumentException::class.java){ProviderSettings(models=ProviderId.entries.associateWith{ModelConfig("model","https://user:pass@example.com/v1")}).validated()}
  assertThrows(IllegalArgumentException::class.java){ProviderSettings(models=ProviderId.entries.associateWith{ModelConfig("model","https://example.com/v1?key=secret")}).validated()}
 }
}
