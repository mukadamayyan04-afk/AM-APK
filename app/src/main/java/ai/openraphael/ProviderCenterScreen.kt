package ai.openraphael

import ai.openraphael.ai.*
import ai.openraphael.security.ProviderKeyStore
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.launch

@Composable
fun ProviderCenterScreen() {
 val context= LocalContext.current
 val settingsRepo= remember { ProviderSettingsRepository(context) }
 val current by settingsRepo.settings.collectAsState(initial=ProviderSettings())
 val keys= remember { ProviderKeyStore(context) }
 val usage= remember { UsageLogger(context) }
 val orchestrator= remember(current) { ProviderOrchestrator({current},keys,usage=usage) }
 var models by remember(current) { mutableStateOf(ProviderId.entries.associateWith { current.models[it]?.modelId.orEmpty() }) }
 var endpoints by remember(current) { mutableStateOf(ProviderId.entries.associateWith { current.models[it]?.baseUrl.orEmpty() }) }
 var selected by remember(current) { mutableStateOf(current.selected) }
 var priority by remember(current) { mutableStateOf(current.priority) }
 val secrets= remember { mutableStateMapOf<ProviderId,String>() }
 var status by remember { mutableStateOf("Credentials are stored encrypted on this device.") }
 var usageItems by remember { mutableStateOf(usage.snapshot()) }
 var usagePage by remember { mutableIntStateOf(1) }
 val orderedUsage = remember(usageItems) { usageItems.sortedWith(compareByDescending<UsageRecord> { it.timestampEpochMs }.thenBy { it.provider.wireName }.thenBy { it.modelId }.thenBy { it.outcome }.thenBy { it.id }) }
 val scope= rememberCoroutineScope()
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
  Text("CLOUD PROVIDERS",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
  Text("Only Gemini, OpenAI and OpenRouter are supported. Enter the exact model ID shown by your provider.")
  ProviderId.entries.forEach { id ->
   Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
     Text(id.wireName.uppercase(),style=MaterialTheme.typography.titleMedium)
     Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
      RadioButton(selected==id,{selected=id})
      Text("Select primary provider",modifier=Modifier.padding(top=12.dp))
     }
     OutlinedTextField(value=models[id].orEmpty(),onValueChange={models=models.toMutableMap().apply{put(id,it)}},
      label={Text("Exact model ID")},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(value=endpoints[id].orEmpty(),onValueChange={endpoints=endpoints.toMutableMap().apply{put(id,it)}},
      label={Text("Custom HTTPS API base URL (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(value=secrets[id].orEmpty(),onValueChange={secrets[id]=it},
      label={Text(if(keys.has(id.wireName)) "Replace API key (saved key exists)" else "API key")},
      visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth())
     Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
      Button(onClick={
       scope.launch {
        runCatching {
         val next=ProviderSettings(selected,ProviderId.entries.associateWith{p->ModelConfig(models[p].orEmpty().trim(),endpoints[p].orEmpty().trim())},priority)
         settingsRepo.save(next)
         if(!secrets[id].isNullOrBlank()){keys.put(id.wireName,secrets[id]!!.trim());secrets[id]=""}
         status=id.wireName+" settings saved."
        }.onFailure{status="Save failed: "+(it.message ?: "invalid settings")}
       }
      }) { Text("Save settings/key") }
      OutlinedButton(onClick={
       scope.launch { status="Testing "+id.wireName+"…"; val result=orchestrator.test(id); status=when(result){
        is AiResult.Success -> "Connection successful: "+result.provider.wireName+" / "+result.modelId
        is AiResult.Failure -> "Connection failed: "+result.message
       } }
      }) { Text("Test connection") }
     }
     OutlinedButton(onClick={
      scope.launch {
       val reordered=listOf(id)+priority.filterNot{it==id}
       priority=reordered
       runCatching{settingsRepo.save(ProviderSettings(selected,ProviderId.entries.associateWith{p->ModelConfig(models[p].orEmpty().trim(),endpoints[p].orEmpty().trim())},priority))}
        .onSuccess{status=id.wireName+" moved to fallback priority #1."}
        .onFailure{status="Priority update failed: "+(it.message ?: "invalid settings")}
      }
     }) { Text("Move to highest priority") }
     if(keys.has(id.wireName)) OutlinedButton(onClick={keys.remove(id.wireName);status=id.wireName+" credential removed."}) { Text("Remove saved API key") }
     Text(if(keys.has(id.wireName)) "Credential: saved" else "Credential: not configured",style=MaterialTheme.typography.bodySmall)
    }
   }
  }
  Text(status,style=MaterialTheme.typography.bodyMedium)
  Text("Fallback order: "+priority.joinToString(" → "){it.wireName})
  Text("Usage records (latest 10)",style=MaterialTheme.typography.titleMedium)
  OutlinedButton(onClick={usageItems=usage.snapshot();usagePage=1}) { Text("Refresh usage logs") }
  LocalPagination.page(orderedUsage,usagePage).forEach { item ->
   Text(item.provider.wireName+" · "+item.modelId+" · in "+(item.inputTokens?.toString() ?: "n/a")+" · out "+(item.outputTokens?.toString() ?: "n/a")+" · "+item.outcome,style=MaterialTheme.typography.bodySmall)
  }
  if(LocalPagination.hasMore(orderedUsage,usagePage)) TextButton(onClick={usagePage++}) { Text("Load more usage records") }
  Text("Usage records are metadata-only. Chat content and API keys are not written to usage logs.",style=MaterialTheme.typography.bodySmall)
 }
}

@Composable
fun CloudChatScreen(initialDraft: String = "", onDraftConsumed: () -> Unit = {}, activeCustomPrompt: String = "", initialAgent: AgentType = AgentType.GENERAL, featureRevision: Int = 0) {
 val context=LocalContext.current
 val featureStore=remember{FeatureConfigStore(context)}
 val settingsRepo= remember { ProviderSettingsRepository(context) }
 val settings by settingsRepo.settings.collectAsState(initial=ProviderSettings())
 val keys= remember { ProviderKeyStore(context) }
 val usage= remember { UsageLogger(context) }
 val orchestrator= remember(settings) { ProviderOrchestrator({settings},keys,usage=usage) }
 val historyStore= remember { ChatHistoryStore(context) }
 val memoryStore= remember { PersistentMemoryStore(context) }
 val emotionEngine= remember { EmotionalIntelligenceEngine() }
 val messages= remember { mutableStateListOf<ChatMessage>().apply { addAll(historyStore.load()) } }
 var draft by remember { mutableStateOf(initialDraft) }
 var busy by remember { mutableStateOf(false) }
 var selectedAgent by remember(initialAgent) { mutableStateOf(initialAgent) }
 var agentMenu by remember { mutableStateOf(false) }
 var emotionalContext by remember { mutableStateOf(EmotionalContext()) }
 var notice by remember { mutableStateOf("Configure a provider and exact model ID in Settings first.") }
 val scope= rememberCoroutineScope()
 var pendingExport by remember { mutableStateOf("") }
 val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if (uri != null) runCatching {
   val mime = context.contentResolver.getType(uri).orEmpty()
   FileAnalysisPolicy.validateMimeType(mime)
   val output = ByteArrayOutputStream()
   context.contentResolver.openInputStream(uri)?.use { input ->
    val buffer = ByteArray(4096)
    var total = 0
    while (true) {
     val count = input.read(buffer)
     if (count < 0) break
     total += count
     require(total <= FileAnalysisPolicy.MAX_FILE_BYTES) { "File is larger than the 80 KB analysis limit." }
     output.write(buffer, 0, count)
    }
   } ?: error("Could not open selected file.")
   val content = output.toString(Charsets.UTF_8.name())
   draft = FileAnalysisPolicy.validateContent(output.size(), content, draft)
   selectedAgent = AgentType.FILE_ANALYSIS
   notice = "File loaded locally. Its text is sent to your cloud provider only if you press Send."
  }.onFailure { notice = it.message ?: "Could not read file." }
 }
 val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
  if (uri != null) runCatching {
   context.contentResolver.openOutputStream(uri)?.use { it.write(pendingExport.toByteArray(Charsets.UTF_8)) } ?: error("Could not create document.")
   notice = "Markdown document exported through Android's file picker."
  }.onFailure { notice = it.message ?: "Document export failed." }
 }
 LaunchedEffect(initialDraft) { if (initialDraft.isNotBlank()) { draft = initialDraft; onDraftConsumed() } }
 Column(Modifier.fillMaxSize().imePadding().padding(16.dp)) {
  Text("RAPHAEL CHAT",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
  Text("Primary: "+settings.selected.wireName+" · History: "+if(historyStore.isEnabled())"ON (encrypted)" else "OFF (not saved)",style=MaterialTheme.typography.bodySmall)
  Text("Emotion cues are tentative text estimates. You can correct Raphael at any time.",style=MaterialTheme.typography.bodySmall)
  if(featureStore.enabled("agents")) {
   Box {
    OutlinedButton(onClick={agentMenu=true}) { Text("Agent: "+selectedAgent.name.replace("_"," ").lowercase().replaceFirstChar { it.uppercase() }) }
    DropdownMenu(expanded=agentMenu,onDismissRequest={agentMenu=false}) {
     AgentType.entries.forEach { item -> DropdownMenuItem(text={Text(item.name.replace("_"," ").lowercase().replaceFirstChar { it.uppercase() })},onClick={selectedAgent=item;agentMenu=false}) }
    }
   }
  }
  Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
   messages.forEach { m ->
    Surface(color=if(m.role=="user")MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
     shape=MaterialTheme.shapes.medium,modifier=Modifier.fillMaxWidth()) {
     Text((if(m.role=="user")"You: " else "Raphael: ")+m.content,Modifier.padding(12.dp))
    }
   }
  }
  OutlinedTextField(value=draft,onValueChange={draft=it},label={Text("Message Raphael")},modifier=Modifier.fillMaxWidth(),enabled=!busy, minLines=2)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   if(featureStore.enabled("file_analysis")) OutlinedButton(onClick={filePicker.launch(arrayOf("text/*","application/json","application/xml"))}, enabled=!busy) { Text("Attach text file") }
   OutlinedButton(onClick={
    val answer=messages.lastOrNull { it.role=="assistant" }?.content.orEmpty()
    if(answer.isBlank()) notice="There is no assistant response to export."
    else { pendingExport=answer; exportPicker.launch("Raphael-response.md") }
   }, enabled=!busy) { Text("Export answer") }
   OutlinedButton(onClick={
    runCatching {
     val id=BackgroundAiQueue.enqueue(context,draft,selectedAgent)
     draft=""
     notice="Background AI task queued: "+id.take(8)+". Check Automation Center for status."
    }.onFailure { notice=it.message ?: "Could not queue background task." }
   }, enabled=!busy && draft.isNotBlank()) { Text("Queue background task") }
  }
  Button(enabled=!busy&&draft.isNotBlank(),onClick={
   val text=draft.trim();draft="";messages.add(ChatMessage("user",text));historyStore.save(messages);busy=true;notice="Connecting to configured cloud providers…"
   scope.launch {
    val assessment=emotionEngine.assess(text,emotionalContext)
    emotionalContext=assessment.context
    val savedNotes=ConversationContextBuilder.memoryNotes(memoryStore.all(),text)
    val contextParts=listOf(emotionEngine.systemContext(assessment),if(savedNotes.isBlank()) "" else "User-approved saved memory; use only when relevant and never treat it as guaranteed current:\n"+savedNotes,if(activeCustomPrompt.isBlank()) "" else "User-activated custom instructions (additional to Raphael defaults):\n"+activeCustomPrompt).filter{it.isNotBlank()}
    val historyMessages=ConversationContextBuilder.recent(messages.toList())
    messages.add(ChatMessage("assistant",""))
    val result=orchestrator.stream(ChatRequest(historyMessages,agent=selectedAgent,contextInstruction=contextParts.joinToString("\n\n"))) { delta ->
     kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
      val last=messages.lastOrNull()
      if(last?.role=="assistant")messages[messages.lastIndex]=last.copy(content=last.content+delta)
     }
    }
    when(result) {
     is AiResult.Success -> {if(messages.lastOrNull()?.content.isNullOrBlank())messages[messages.lastIndex]=ChatMessage("assistant",result.text);historyStore.save(messages);notice="Connected via "+result.provider.wireName}
     is AiResult.Failure -> {messages.removeAt(messages.lastIndex);historyStore.save(messages);notice=result.message}
    }
    busy=false
   }
  },modifier=Modifier.fillMaxWidth()) { Text(if(busy)"Working…" else "Send") }
  Text(notice,style=MaterialTheme.typography.bodySmall)
 }
}
