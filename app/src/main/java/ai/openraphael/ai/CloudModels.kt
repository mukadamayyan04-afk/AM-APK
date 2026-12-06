package ai.openraphael.ai

import java.net.URI

enum class ProviderId(val wireName:String) {
 GEMINI("gemini"), OPENAI("openai"), OPENROUTER("openrouter");
 companion object { val priority=listOf(GEMINI,OPENAI,OPENROUTER); fun parse(s:String)=entries.firstOrNull{it.wireName==s} ?: error("Unsupported provider") }
}
enum class AgentType(val instruction:String) {
 GENERAL("Be a clear, helpful general assistant."),
 RESEARCH("Separate verified facts from uncertainty. Never invent sources or citations."),
 CODING("Act as a careful software engineer; explain assumptions and propose tests."),
 FILE_ANALYSIS("Analyze only files and content supplied. State when content is missing."),
 TASK_MANAGEMENT("Create practical steps and distinguish proposed tasks from completed work."),
 ANDROID_OPERATIONS("Plan Android operations; never claim device access or bypass permissions."),
 AUTOMATION("Design safe automations with explicit triggers, permissions and confirmations.")
}
data class ModelConfig(val modelId:String="",val baseUrl:String="")
data class ProviderSettings(val selected:ProviderId=ProviderId.GEMINI,val models:Map<ProviderId,ModelConfig> = ProviderId.entries.associateWith{ModelConfig()},val priority:List<ProviderId> = ProviderId.priority) {
 fun validated():ProviderSettings {
  require(priority.size==3 && priority.toSet()==ProviderId.entries.toSet()) { "Priority must contain all supported providers exactly once" }
  models.forEach { (provider, model) ->
   val pattern = if(provider==ProviderId.GEMINI) Regex("[A-Za-z0-9._-]{1,160}") else Regex("[A-Za-z0-9._:/-]{1,160}")
   require(model.modelId.isBlank() || model.modelId.matches(pattern)) { "Invalid model identifier for "+provider.wireName }
   if (model.baseUrl.isNotBlank()) {
    val endpoint = runCatching { URI(model.baseUrl) }.getOrNull()
        ?: throw IllegalArgumentException("Invalid provider endpoint")
    require(endpoint.scheme.equals("https", ignoreCase = true) && !endpoint.host.isNullOrBlank()) {
        "Provider endpoint must be an absolute HTTPS URL"
    }
    require(endpoint.userInfo == null && endpoint.query == null && endpoint.fragment == null) {
        "Provider endpoint cannot contain credentials, query parameters, or fragments"
    }
   }
  }
  return this
 }
}
data class ChatMessage(val role:String,val content:String) { init { require(role=="user" || role=="assistant"); require(content.length<=100000) } }
data class ChatRequest(val messages:List<ChatMessage>,val agent:AgentType=AgentType.GENERAL,val temperature:Double=0.4,val maxOutputTokens:Int=2048,val contextInstruction:String="") {
 init { require(messages.isNotEmpty() && messages.size<=200); require(temperature in 0.0..2.0); require(maxOutputTokens in 1..8192); require(contextInstruction.length<=12000) }
}
data class UsageRecord(val provider:ProviderId,val modelId:String,val inputTokens:Long?,val outputTokens:Long?,val timestampEpochMs:Long,val outcome:String,val id:String=java.util.UUID.randomUUID().toString())
sealed interface AiResult {
 data class Success(val text:String,val provider:ProviderId,val modelId:String,val usage:UsageRecord?):AiResult
 data class Failure(val code:String,val message:String,val retryable:Boolean):AiResult
}
fun systemInstruction(agent:AgentType)="You are OpenRaphael. Do not claim sentience, tool execution, or access you do not have. "+agent.instruction
fun systemInstruction(request:ChatRequest)=systemInstruction(request.agent)+if(request.contextInstruction.isBlank()) "" else " Conversation guidance (context only): "+request.contextInstruction
