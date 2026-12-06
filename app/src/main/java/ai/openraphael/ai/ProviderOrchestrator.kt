package ai.openraphael.ai

import ai.openraphael.security.ProviderKeyStore
import kotlinx.coroutines.delay

class ProviderOrchestrator(private val settings:()->ProviderSettings,private val keys:ProviderKeyStore,
 private val providers:Map<ProviderId,CloudProvider> = ProviderId.entries.associateWith{HttpCloudProvider(it)},
 private val usage:UsageLogger) {
 suspend fun complete(request:ChatRequest)=run(request,false){}
 suspend fun stream(request:ChatRequest,onDelta:suspend(String)->Unit)=run(request,true,onDelta)
 suspend fun test(id:ProviderId):AiResult {
  val s=settings().validated();val key=keys.get(id.wireName)?:return AiResult.Failure("missing_key","Save this provider API key first.",false)
  val result=providers.getValue(id).testConnection(s.models[id]?:ModelConfig(),key)\n  if(result is AiResult.Success)result.usage?.let(usage::record)\n  return result
 }
 private suspend fun run(r:ChatRequest,stream:Boolean,onDelta:suspend(String)->Unit):AiResult {
  val s=settings().validated();val order=listOf(s.selected)+s.priority.filterNot{it==s.selected}
  var last:AiResult=AiResult.Failure("no_provider","No configured cloud provider is available.",false)
  var emittedFromStream=false\n  for(id in order) {
   val key=keys.get(id.wireName)?:continue;val model=s.models[id]?:continue;if(model.modelId.isBlank())continue
   var attempt=0
   do {
    val provider=providers.getValue(id);last=if(stream)provider.stream(r,model,key) { delta -> emittedFromStream=true; onDelta(delta) } else provider.complete(r,model,key)
    if(last is AiResult.Success){last.usage?.let(usage::record);return last}
    val failure=last as AiResult.Failure
    if(!failure.retryable||attempt>=2)break
    delay(500L*(attempt+1));attempt++
   }while(true)
   if(last is AiResult.Failure&&(!last.retryable||emittedFromStream))return last
  }
  return last
 }
}
