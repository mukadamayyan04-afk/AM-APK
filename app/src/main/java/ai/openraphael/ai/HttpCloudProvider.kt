package ai.openraphael.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class HttpCloudProvider(override val id:ProviderId,private val http:OkHttpClient=OkHttpClient.Builder().connectTimeout(20,TimeUnit.SECONDS).readTimeout(90,TimeUnit.SECONDS).callTimeout(120,TimeUnit.SECONDS).build()):CloudProvider {
 override suspend fun complete(r:ChatRequest,m:ModelConfig,k:String)=execute(r,m,k,false){}
 override suspend fun stream(r:ChatRequest,m:ModelConfig,k:String,onDelta:suspend(String)->Unit)=execute(r,m,k,true,onDelta)
 override suspend fun testConnection(m:ModelConfig,k:String)=complete(ChatRequest(listOf(ChatMessage("user","Reply with OK.")),maxOutputTokens=16),m,k)
 private suspend fun execute(r:ChatRequest,m:ModelConfig,k:String,stream:Boolean,onDelta:suspend(String)->Unit):AiResult=withContext(Dispatchers.IO) {
  if(k.isBlank()) return@withContext AiResult.Failure("missing_key","API key is not configured.",false)
  if(m.modelId.isBlank()) return@withContext AiResult.Failure("missing_model","Set a verified model ID for this provider.",false)
  try { if(id==ProviderId.GEMINI) gemini(r,m,k,stream,onDelta) else openAi(r,m,k,stream,onDelta) }
  catch(cancelled:CancellationException){throw cancelled}
  catch(_:IOException){AiResult.Failure("network_error","Network request failed. Check connectivity.",true)}
  catch(failure:Exception){AiResult.Failure("provider_error","Provider response could not be processed ("+failure.javaClass.simpleName+").",false)}
 }
 private suspend fun openAi(r:ChatRequest,m:ModelConfig,k:String,stream:Boolean,onDelta:suspend(String)->Unit):AiResult {
  val base=m.baseUrl.ifBlank{if(id==ProviderId.OPENAI)"https://api.openai.com/v1" else "https://openrouter.ai/api/v1"}.trimEnd('/')
  val msgs=JSONArray().put(JSONObject().put("role","system").put("content",systemInstruction(r.agent)))
  r.messages.forEach{msgs.put(JSONObject().put("role",it.role).put("content",it.content))}
  val payload=JSONObject().put("model",m.modelId).put("messages",msgs).put("temperature",r.temperature).put("max_tokens",r.maxOutputTokens).put("stream",stream).also { if(stream) it.put("stream_options",JSONObject().put("include_usage",true)) }
  val req=Request.Builder().url(base+"/chat/completions").header("Authorization","Bearer "+k).header("Content-Type","application/json").post(payload.toString().toRequestBody("application/json".toMediaType())).build()
  http.newCall(req).execute().use { res ->
   if(!res.isSuccessful)return error(res.code)
   val src=res.body?.source()?:return AiResult.Failure("empty_response","Empty provider response.",true)
   if(stream){val out=StringBuilder();var streamUsage:UsageRecord?=null;while(!src.exhausted()){val line=src.readUtf8Line()?:continue;if(!line.startsWith("data:"))continue
    val data=line.removePrefix("data:").trim();if(data=="[DONE]")break
    val chunk=runCatching{JSONObject(data)}.getOrNull();val u=chunk?.optJSONObject("usage");if(u!=null)streamUsage=UsageRecord(id,m.modelId,u.optLong("prompt_tokens"),u.optLong("completion_tokens"),System.currentTimeMillis(),"success")
    val delta=runCatching{chunk?.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")?.optString("content").orEmpty()}.getOrDefault("")
    if(delta.isNotEmpty()){out.append(delta);onDelta(delta)}
   };return if(out.isEmpty()) AiResult.Failure("empty_response","Provider returned no text.",true) else AiResult.Success(out.toString(),id,m.modelId,streamUsage)}
   val j=JSONObject(src.readUtf8());val text=j.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
   val u=j.optJSONObject("usage");val usage=UsageRecord(id,m.modelId,u?.optLong("prompt_tokens"),u?.optLong("completion_tokens"),System.currentTimeMillis(),"success")
   return if(text.isBlank())AiResult.Failure("empty_response","Provider returned no text.",true) else AiResult.Success(text,id,m.modelId,usage)
  }
 }
 private suspend fun gemini(r:ChatRequest,m:ModelConfig,k:String,stream:Boolean,onDelta:suspend(String)->Unit):AiResult {
  val base=m.baseUrl.ifBlank{"https://generativelanguage.googleapis.com/v1beta"}.trimEnd('/')
  val contents=JSONArray()
  r.messages.forEach{val role=if(it.role=="assistant")"model" else "user";contents.put(JSONObject().put("role",role).put("parts",JSONArray().put(JSONObject().put("text",it.content))))}
  val payload=JSONObject().put("systemInstruction",JSONObject().put("parts",JSONArray().put(JSONObject().put("text",systemInstruction(r.agent)))))
   .put("contents",contents).put("generationConfig",JSONObject().put("temperature",r.temperature).put("maxOutputTokens",r.maxOutputTokens))
  val action=if(stream)"streamGenerateContent?alt=sse" else "generateContent"
  val url=base+"/models/"+m.modelId+":"+action
  val req=Request.Builder().url(url).header("x-goog-api-key",k).header("Content-Type","application/json").post(payload.toString().toRequestBody("application/json".toMediaType())).build()
  http.newCall(req).execute().use { res ->
   if(!res.isSuccessful)return error(res.code)
   val src=res.body?.source()?:return AiResult.Failure("empty_response","Empty provider response.",true)
   if(stream){val out=StringBuilder();var streamUsage:UsageRecord?=null;while(!src.exhausted()){val line=src.readUtf8Line()?:continue;if(!line.startsWith("data:"))continue
    val chunk=runCatching{JSONObject(line.removePrefix("data:").trim())}.getOrNull();val u=chunk?.optJSONObject("usageMetadata");if(u!=null)streamUsage=UsageRecord(id,m.modelId,u.optLong("promptTokenCount"),u.optLong("candidatesTokenCount"),System.currentTimeMillis(),"success")
    val delta=runCatching{chunk?.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()}.getOrDefault("")
    if(delta.isNotEmpty()){out.append(delta);onDelta(delta)}
   };return if(out.isEmpty()) AiResult.Failure("empty_response","Provider returned no text.",true) else AiResult.Success(out.toString(),id,m.modelId,streamUsage)}
   val j=JSONObject(src.readUtf8());val text=j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
   val u=j.optJSONObject("usageMetadata");val usage=UsageRecord(id,m.modelId,u?.optLong("promptTokenCount"),u?.optLong("candidatesTokenCount"),System.currentTimeMillis(),"success")
   return if(text.isBlank())AiResult.Failure("empty_response","Provider returned no text.",true) else AiResult.Success(text,id,m.modelId,usage)
  }
 }
 private fun error(code:Int):AiResult {val retry=code==408||code==409||code==429||code in 500..599
  val msg=when(code){401,403->"Provider rejected credential or access.";404->"Endpoint or configured model was not found.";429->"Provider rate limit reached.";else->"Provider request failed (HTTP "+code+")."}
  return AiResult.Failure("http_"+code,msg,retry)
 }
}
