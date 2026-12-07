package ai.openraphael

import ai.openraphael.ai.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay

@Composable
fun MemoryScreen() {
    val context = LocalContext.current
    val memory = remember { PersistentMemoryStore(context) }
    val history = remember { ChatHistoryStore(context) }
    var entries by remember { mutableStateOf(emptyList<MemoryEntry>()) }
    var query by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MemoryCategory.PREFERENCE) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var historyEnabled by remember { mutableStateOf(history.isEnabled()) }
    var notice by remember { mutableStateOf("Memory is private to this device. Save items manually.") }
    var saving by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(1) }
    val orderedEntries = remember(entries) { entries.sortedWith(compareByDescending<MemoryEntry> { it.updatedAt }.thenBy { it.id }) }
    val visibleEntries = LocalPagination.page(orderedEntries, page)

    LaunchedEffect(query) {
        loading = true
        delay(180)
        val result = withContext(Dispatchers.IO) { memory.search(query) }
        entries = result
        page = 1
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("RAPHAEL MEMORY", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text("Nothing is added to long-term memory automatically. Save only information you choose. Matching saved notes may be included in requests to your selected cloud AI provider.")
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Conversation history")
                Text("Encrypted on this device; OFF by default.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = historyEnabled, onCheckedChange = {
                historyEnabled = it
                notice = if (it) "Conversation history enabled. New messages may be saved locally." else "History disabled and saved conversation history cleared."
                scope.launch { withContext(Dispatchers.IO) { history.setEnabled(it) } }
            })
        }
        OutlinedButton(onClick = {
            scope.launch {
                withContext(Dispatchers.IO) { history.clear() }
                notice = "Conversation history cleared."
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Clear conversation history")
        }
        Divider()
        Text(if (editingId == null) "Save a memory" else "Edit memory", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MemoryCategory.values().forEach { item ->
                FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item.name.lowercase()) })
            }
        }
        Button(onClick = {
            runCatching {
                val now = System.currentTimeMillis()
                val existing = editingId?.let { id -> entries.firstOrNull { it.id == id } }
                val entry = if (existing == null) {
                    MemoryEntry(java.util.UUID.randomUUID().toString(), category, title.trim(), content.trim(), now, now)
                } else existing.copy(category = category, title = title.trim(), content = content.trim(), updatedAt = now)
                require(entry.title.isNotBlank() && entry.title.length <= 100 && entry.content.isNotBlank() && entry.content.length <= 2000)
                require(!SensitiveContentGuard.containsLikelySensitiveData(entry.title + " " + entry.content)) {
                    "This looks like a credential or sensitive identifier. Raphael will not store it."
                }
                val previous = entries
                val next = (previous.filterNot { it.id == entry.id } + entry)
                    .filter { query.isBlank() || (it.title + " " + it.content + " " + it.category.name).contains(query, ignoreCase = true) }
                saving = true
                scope.runOptimisticMutation(previous, next, { entries = it }, {
                    memory.upsert(entry)
                }, {
                    title = ""; content = ""; editingId = null; notice = "Memory saved on this device."; saving = false
                }, { notice = "Save failed; previous memory state restored. " + (it.message ?: ""); saving = false })
            }.onFailure { notice = it.message ?: "Could not save memory." }
        }, enabled = !saving && !loading && title.isNotBlank() && content.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(if (saving) "Saving…" else if (editingId == null) "Save memory" else "Update memory")
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search saved memory") }, modifier = Modifier.fillMaxWidth())
        Text("Saved items: ${entries.size}", style = MaterialTheme.typography.titleSmall)
        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibleEntries, key = { it.id }) { entry ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium)
                        Text(entry.category.name.lowercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(entry.content)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !saving, onClick = { editingId = entry.id; title = entry.title; content = entry.content; category = entry.category }) { Text("Edit") }
                            TextButton(enabled = !saving, onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { memory.delete(entry.id) }
                                    entries = withContext(Dispatchers.IO) { memory.search(query) }
                                    notice = "Memory deleted."
                                }
                            }) { Text("Delete") }
                        }
                    }
                }
            }
        }
        if (LocalPagination.hasMore(orderedEntries, page)) TextButton(onClick = { page++ }) { Text("Load more memories") }
        TextButton(enabled = !saving, onClick = {
            scope.launch {
                withContext(Dispatchers.IO) { memory.clear() }
                entries = emptyList()
                notice = "All saved memories deleted."
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Delete all saved memories") }
        Text(notice, style = MaterialTheme.typography.bodySmall)
    }
}
