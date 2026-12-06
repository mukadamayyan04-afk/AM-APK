package ai.openraphael.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Stores the current conversation locally so navigating away does not silently discard context. */
class ChatHistoryStore(context:Context) {
 private val prefs=context.getSharedPreferences("raphael_chat_history_v1",Context.MODE_PRIVATE)
 @Synchronized fun load():List<ChatMessage> {
  val a=runCatching{JSONArray(prefs.getString("messages","[]"))}.getOrDefault(JSONArray())
  return (0 until a.length()).mapNotNull { i -> runCatching {
   val item=a.getJSONObject(i);ChatMessage(item.getString("role"),item.getString("content"))
  }.getOrNull() }
 }
 @Synchronized fun save(messages:List<ChatMessage>) {
  val a=JSONArray()
  messages.takeLast(200).forEach { a.put(JSONObject().put("role",it.role).put("content",it.content)) }
  prefs.edit().putString("messages",a.toString()).apply()
 }
 fun clear(){prefs.edit().remove("messages").apply()}
}
