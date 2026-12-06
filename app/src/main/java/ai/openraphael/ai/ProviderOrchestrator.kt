package ai.openraphael.ai

import ai.openraphael.security.ProviderKeyStore
import kotlinx.coroutines.delay

class ProviderOrchestrator(
 private val settings:()->ProviderSettings,
 private val keys:ProviderKeyStore,
 private val providers:Map<ProviderId,CloudProvider> = ProviderId.entries.associateWith{HttpCloudProvider(it)},
 private val usage:UsageLogger
) {
 suspend fun complete(request:ChatRequest):AiResult = run(request,false) {}
 suspend fun stream(request:ChatRequest,onDelta:suspend(String)->Unit):AiResult = run(request,true,onDelta)
 suspend fun test(id:ProviderId):AiResult {
  val config=settings().validated()
  val key=keys.get(id.wireName) ?: return AiResult.Failure("missing_key","Save this provider API key first.",false)
  val result=providers.getValue(id).testConnection(config.models[id] ?: ModelConfig(),key)
  if(result is AiResult.Success) result.usage?.let(usage::record)
  return result
 }
 private suspend fun run(request:ChatRequest,streaming:Boolean,onDelta:suspend(String)->Unit):AiResult {
  val config=settings().validated()
  val order=listOf(config.selected)+config.priority.filterNot{it==config.selected}
  var last:AiResult=AiResult.Failure("no_provider","No configured cloud provider is available.",false)
  var emitted=false
  for(id in order) {
   val key=keys.get(id.wireName) ?: continue
   val model=config.models[id] ?: continue
   if(model.modelId.isBlank()) continue
   var attempt=0
   while(true) {
    val result=if(streaming) providers.getValue(id).stream(request,model,key) { delta ->
     emitted=true
     onDelta(delta)
    } else providers.getValue(id).complete(request,model,key)
    last=result
    when(result) {
     is AiResult.Success -> {
      result.usage?.let(usage::record)
      return result
     }
     is AiResult.Failure -> {
      if(emitted || !result.retryable || attempt>=2) break
      delay(500L*(attempt+1))
      attempt++
     }
    }
   }
   if(emitted) return last
   if(last is AiResult.Failure && !last.retryable) return last
  }
  return last
 }
}
