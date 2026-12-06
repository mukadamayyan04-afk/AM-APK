package ai.openraphael.ai

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class MemoryCategory { PREFERENCE, PROJECT, TASK, NOTE }

data class MemoryEntry(
    val id: String,
    val category: MemoryCategory,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** Reject likely secrets and high-risk identifiers before any user-approved memory write. */
object SensitiveContentGuard {
    private val patterns = listOf(
        Regex("(?i)(api[_ -]?key|access[_ -]?token|refresh[_ -]?token|password|passwd|secret|private[_ -]?key)\\s*[:=]\\s*\\S+"),
        Regex("(?i)bearer\\s+[a-z0-9._~+/=-]{12,}"),
        Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
        Regex("\\b(?:\\d[ -]*?){13,19}\\b"),
        Regex("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b"),
        Regex("(?<!\\d)(?:\\+?\\d[ .()-]?){10,14}(?!\\d)")
    )

    fun containsLikelySensitiveData(value: String): Boolean = patterns.any { it.containsMatchIn(value) }
}

object MemoryCollection {
    fun update(
        entries: List<MemoryEntry>,
        id: String,
        category: MemoryCategory,
        title: String,
        content: String,
        now: Long
    ): List<MemoryEntry> {
        val safeTitle = title.trim()
        val safeContent = content.trim()
        require(safeTitle.isNotEmpty() && safeTitle.length <= 100 && safeContent.isNotEmpty() && safeContent.length <= 2000)
        require(!SensitiveContentGuard.containsLikelySensitiveData(safeTitle + " " + safeContent)) {
            "This looks like a credential or sensitive identifier. Raphael will not store it."
        }
        require(entries.any { it.id == id }) { "Memory entry not found." }
        return entries.map {
            if (it.id == id) it.copy(
                category = category,
                title = safeTitle,
                content = safeContent,
                updatedAt = now
            ) else it
        }
    }

    fun delete(entries: List<MemoryEntry>, id: String): List<MemoryEntry> =
        entries.filterNot { it.id == id }
}

object ConversationHistoryPolicy {
    fun shouldPersist(enabled: Boolean, messages: List<ChatMessage>): Boolean =
        enabled && messages.none { SensitiveContentGuard.containsLikelySensitiveData(it.content) }
}

object MemoryCodec {
    fun encode(entries: List<MemoryEntry>): String {
        val array = JSONArray()
        entries.takeLast(500).forEach { entry ->
            array.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("category", entry.category.name)
                    .put("title", entry.title)
                    .put("content", entry.content)
                    .put("createdAt", entry.createdAt)
                    .put("updatedAt", entry.updatedAt)
            )
        }
        return array.toString()
    }

    fun decode(raw: String): List<MemoryEntry> {
        val array = JSONArray(raw)
        return (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                MemoryEntry(
                    item.getString("id"),
                    MemoryCategory.valueOf(item.getString("category")),
                    item.getString("title"),
                    item.getString("content"),
                    item.getLong("createdAt"),
                    item.getLong("updatedAt")
                )
            }.getOrNull()
        }
    }
}

/** AES-GCM encrypted app-private persistence; keys are non-exportable Android Keystore keys. */
internal class EncryptedLocalVault(
    context: Context,
    private val preferenceName: String,
    private val keyAlias: String
) {
    private val prefs = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                keyAlias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    @Synchronized
    fun read(): String? {
        val encoded = prefs.getString("payload", null) ?: return null
        return runCatching {
            val parts = encoded.split(":", limit = 2)
            require(parts.size == 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
            )
            cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)).toString(Charsets.UTF_8)
        }.getOrNull()
    }

    @Synchronized
    fun write(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encoded = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(cipher.doFinal(value.toByteArray()), Base64.NO_WRAP)
        check(prefs.edit().putString("payload", encoded).commit())
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove("payload").commit()
    }
}

class PersistentMemoryStore(context: Context) {
    private val vault = EncryptedLocalVault(context, "raphael_memory_v1", "raphael.memory.v1")

    @Synchronized
    fun all(): List<MemoryEntry> =
        runCatching { MemoryCodec.decode(vault.read() ?: "[]") }.getOrDefault(emptyList())

    /** Explicit user action only. No background auto-save API exists. */
    @Synchronized
    fun save(category: MemoryCategory, title: String, content: String): MemoryEntry {
        val safeTitle = title.trim()
        val safeContent = content.trim()
        require(safeTitle.isNotEmpty() && safeTitle.length <= 100) {
            "Enter a title (max 100 characters)."
        }
        require(safeContent.isNotEmpty() && safeContent.length <= 2000) {
            "Memory content must be 1–2000 characters."
        }
        require(!SensitiveContentGuard.containsLikelySensitiveData(safeTitle + " " + safeContent)) {
            "This looks like a credential or sensitive identifier. Raphael will not store it."
        }
        val now = System.currentTimeMillis()
        val entry = MemoryEntry(
            java.util.UUID.randomUUID().toString(),
            category,
            safeTitle,
            safeContent,
            now,
            now
        )
        vault.write(MemoryCodec.encode(all() + entry))
        return entry
    }

    @Synchronized
    fun upsert(entry: MemoryEntry) {
        require(entry.id.isNotBlank() && entry.title.isNotBlank() && entry.content.isNotBlank())
        require(entry.title.length <= 100 && entry.content.length <= 2000)
        require(!SensitiveContentGuard.containsLikelySensitiveData(entry.title + " " + entry.content)) {
            "This looks like a credential or sensitive identifier. Raphael will not store it."
        }
        vault.write(MemoryCodec.encode(all().filterNot { it.id == entry.id } + entry))
    }

    @Synchronized
    fun update(id: String, category: MemoryCategory, title: String, content: String) {
        val updated = MemoryCollection.update(all(), id, category, title, content, System.currentTimeMillis())
        vault.write(MemoryCodec.encode(updated))
    }

    @Synchronized
    fun delete(id: String) {
        vault.write(MemoryCodec.encode(MemoryCollection.delete(all(), id)))
    }

    @Synchronized
    fun clear() = vault.clear()

    fun search(query: String): List<MemoryEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all()
        return all().filter {
            (it.title + " " + it.content + " " + it.category.name).lowercase().contains(q)
        }
    }
}

/** Conversation history is OFF by default and encrypted when the user opts in. */
class ChatHistoryStore(context: Context) {
    private val vault = EncryptedLocalVault(context, "raphael_chat_history_v2", "raphael.history.v2")
    private val prefs = context.getSharedPreferences("raphael_history_consent_v1", Context.MODE_PRIVATE)

    init {
        // Remove the previous silently persisted plaintext history format.
        context.getSharedPreferences("raphael_chat_history_v1", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    fun isEnabled(): Boolean = prefs.getBoolean("enabled", false)

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("enabled", enabled).commit()
        if (!enabled) clear()
    }

    @Synchronized
    fun load(): List<ChatMessage> {
        if (!isEnabled()) return emptyList()
        return runCatching {
            val array = JSONArray(vault.read() ?: "[]")
            (0 until array.length()).mapNotNull { index ->
                runCatching {
                    val item = array.getJSONObject(index)
                    ChatMessage(item.getString("role"), item.getString("content"))
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun save(messages: List<ChatMessage>) {
        if (!isEnabled()) return
        if (!ConversationHistoryPolicy.shouldPersist(true, messages)) {
            clear()
            return
        }
        val array = JSONArray()
        messages.takeLast(200).forEach {
            array.put(JSONObject().put("role", it.role).put("content", it.content))
        }
        vault.write(array.toString())
    }

    @Synchronized
    fun clear() = vault.clear()
}
