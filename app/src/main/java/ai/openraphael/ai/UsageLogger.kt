package ai.openraphael.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persists bounded usage metadata only; never stores prompts, responses, or API keys. */
class UsageLogger(context:Context) {
 private val prefs=context.getSharedPreferences("raphael_usage_v1",Context.MODE_PRIVATE)
 @Synchronized fun record(r:UsageRecord) {
  val a=runCatching{JSONArray(prefs.getString("records","[]"))}.getOrDefault(JSONArray())
  a.put(JSONObject().put("provider",r.provider.wireName).put("model",r.modelId).put("in",r.inputTokens?:JSONObject.NULL).put("out",r.outputTokens?:JSONObject.NULL).put("at",r.timestampEpochMs).put("outcome",r.outcome))
  val b=JSONArray();for(i in (a.length()-200).coerceAtLeast(0) until a.length())b.put(a.getJSONObject(i))
  prefs.edit().putString("records",b.toString()).apply()
 }
}
