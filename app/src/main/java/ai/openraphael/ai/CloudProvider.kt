package ai.openraphael.ai
interface CloudProvider {
 val id:ProviderId
 suspend fun complete(request:ChatRequest,model:ModelConfig,apiKey:String):AiResult
 suspend fun stream(request:ChatRequest,model:ModelConfig,apiKey:String,onDelta:suspend(String)->Unit):AiResult
 suspend fun testConnection(model:ModelConfig,apiKey:String):AiResult
}
