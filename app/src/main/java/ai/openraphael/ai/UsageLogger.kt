package ai.openraphael.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Bounded metadata-only usage history. Prompts, responses and credentials are never logged. */
class UsageLogger(context: Context) : UsageRecorder {
    private val prefs = context.getSharedPreferences("raphael_usage_v1", Context.MODE_PRIVATE)

    @Synchronized
    override fun record(record: UsageRecord) {
        val records = runCatching { JSONArray(prefs.getString("records", "[]")) }
            .getOrDefault(JSONArray())
        records.put(
            JSONObject()
                .put("provider", record.provider.wireName)
                .put("model", record.modelId)
                .put("in", record.inputTokens ?: JSONObject.NULL)
                .put("out", record.outputTokens ?: JSONObject.NULL)
                .put("at", record.timestampEpochMs)
                .put("outcome", record.outcome)
                .put("id", record.id)
        )
        val bounded = JSONArray()
        for (index in (records.length() - 200).coerceAtLeast(0) until records.length()) {
            bounded.put(records.getJSONObject(index))
        }
        prefs.edit().putString("records", bounded.toString()).apply()
    }

    fun snapshot(): List<UsageRecord> {
        val records = runCatching { JSONArray(prefs.getString("records", "[]")) }
            .getOrDefault(JSONArray())
        return (0 until records.length()).mapNotNull { index ->
            runCatching {
                val item = records.getJSONObject(index)
                UsageRecord(
                    ProviderId.parse(item.getString("provider")),
                    item.getString("model"),
                    item.optLong("in").takeUnless { item.isNull("in") },
                    item.optLong("out").takeUnless { item.isNull("out") },
                    item.getLong("at"),
                    item.getString("outcome"),
                    item.optString("id").takeIf { it.isNotBlank() } ?: ("legacy-" + index)
                )
            }.getOrNull()
        }
    }
}
