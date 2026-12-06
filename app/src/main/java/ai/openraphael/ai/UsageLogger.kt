package ai.openraphael.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Bounded metadata-only usage history. Prompts, responses and credentials are never logged. */
class UsageLogger(context:Context) {
 private val prefs=context.getSharedPreferences("raphael_usage_v1",Context.MODE_PRIVATE)
 @Synchronized fun record(r:UsageRecord) {
  val a=runCatching{JSONArray(prefs.getString("records","[]"))}.getOrDefault(JSONArray())
  a.put(JSONObject().put("provider",r.provider.wireName).put("model",r.modelId).put("in",r.inputTokens?:JSONObject.NULL).put("out",r.outputTokens?:JSONObject.NULL).put("at",r.timestampEpochMs).put("outcome",r.outcome))
  val b=JSONArray();for(i in (a.length()-200).coerceAtLeast(0) until a.length())b.put(a.getJSONObject(i))
  prefs.edit().putString("records",b.toString()).apply()
 }
 fun snapshot():List<UsageRecord> {
  val a=runCatching{JSONArray(prefs.getString("records","[]"))}.getOrDefault(JSONArray())
  return (0 until a.length()).mapNotNull { i -> runCatching {
   val x=a.getJSONObject(i)
   UsageRecord(ProviderId.parse(x.getString("provider")),x.getString("model"),
    x.optLong("in").takeUnless{x.isNull("in")},x.optLong("out").takeUnless{x.isNull("out")},
    x.getLong("at"),x.getString("outcome"))
  }.getOrNull() }
 }
}
