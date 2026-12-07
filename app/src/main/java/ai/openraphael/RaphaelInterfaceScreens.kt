package ai.openraphael

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import ai.openraphael.ai.AgentType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.*

private val RaphaelCyan = Color(0xFF46DFFF)
private val RaphaelPanel = Color(0xFF10243A)

data class SavedPrompt(val id: String, val name: String, val body: String)

class CustomPromptStore(context: Context) {
    private val vault = ai.openraphael.ai.EncryptedLocalVault(
        context, "raphael_custom_prompts_v2", "raphael.prompts.v2"
    )
    private val legacy = context.getSharedPreferences("raphael_custom_prompts_v1", Context.MODE_PRIVATE)

    init {
        if (vault.read() == null) {
            val oldItems = legacy.getString("items", null)
            if (oldItems != null) {
                val migrated = runCatching {
                    val document = JSONObject().put("items", JSONArray(oldItems))
                    legacy.getString("active_id", null)?.let { document.put("active_id", it) }
                    document.toString()
                }.getOrNull()
                if (migrated != null) vault.write(migrated)
                legacy.edit().clear().commit()
            }
        }
    }

    private fun document(): JSONObject =
        runCatching { JSONObject(vault.read() ?: "{}") }.getOrElse { JSONObject() }

    private fun write(items: List<SavedPrompt>, activeId: String?) {
        val array = JSONArray()
        items.takeLast(100).forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name).put("body", it.body))
        }
        val doc = JSONObject().put("items", array)
        if (activeId != null) doc.put("active_id", activeId)
        vault.write(doc.toString())
    }

    fun all(): List<SavedPrompt> {
        val array = document().optJSONArray("items") ?: JSONArray()
        return (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                SavedPrompt(item.getString("id"), item.getString("name"), item.getString("body"))
            }.getOrNull()
        }
    }

    fun activeId(): String? = document().optString("active_id").takeIf { it.isNotBlank() && it != "null" }
    fun activePrompt(): SavedPrompt? = all().firstOrNull { it.id == activeId() }

    fun save(prompt: SavedPrompt) {
        require(prompt.name.isNotBlank() && prompt.name.length <= 80)
        require(prompt.body.isNotBlank() && prompt.body.length <= 20000)
        write(all().filterNot { it.id == prompt.id } + prompt, activeId())
    }

    fun activate(id: String?) {
        require(id == null || all().any { it.id == id })
        write(all(), id)
    }

    fun delete(id: String) {
        write(all().filterNot { it.id == id }, activeId().takeUnless { it == id })
    }
}

private data class FeatureFlag(val id:String,val title:String,val detail:String,val status:String)
private val flags = listOf(
 FeatureFlag("chat","Cloud AI Chat","Gemini, OpenAI and OpenRouter","Implemented · provider key/model required"),
 FeatureFlag("voice","Voice Assistant","Speech input, output and opt-in standby","Implemented · device speech service required"),
 FeatureFlag("agents","Agent Profiles","Role-based assistant profiles","Implemented · not autonomous tool agents"),
 FeatureFlag("tasks","Tasks & Projects","Project and task tracking","Implemented"),
 FeatureFlag("automation","Reminders","WorkManager reminders","Implemented · timing may be delayed"),
 FeatureFlag("memory","Persistent Memory","User-controlled encrypted memory","Implemented · manual save"),
 FeatureFlag("file_analysis","File Analysis","User-selected text/code/JSON/Markdown","Implemented · 80 KB limit"),
 FeatureFlag("android_actions","Android Actions","Supported app launching and actions","Limited · no unrestricted device control")
)
class FeatureConfigStore(context:Context) {
 private val p=context.getSharedPreferences("raphael_feature_flags_v1",Context.MODE_PRIVATE)
 fun enabled(id:String)=p.getBoolean(id,true)
 fun set(id:String,v:Boolean){p.edit().putBoolean(id,v).apply()}
}

@Composable fun HomeDashboard(
 displayName:String,
 context:Context,
 featureRevision:Int,
 navigate:(String)->Unit,
 onSendCommand:(String)->Unit
) {
 val featureStore=remember{FeatureConfigStore(context)}
 var reactorState by remember{mutableStateOf("IDLE")}
 var command by remember{mutableStateOf("")}
 var clock by remember{mutableStateOf(java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault()).format(java.util.Date()))}
 var date by remember{mutableStateOf(java.text.SimpleDateFormat("MMM dd",java.util.Locale.getDefault()).format(java.util.Date()).uppercase())}
 val transition=rememberInfiniteTransition(label="dashboard-reactor")
 val pulse by transition.animateFloat(.94f,1.06f,infiniteRepeatable(tween(1600),RepeatMode.Reverse),label="corePulse")
 LaunchedEffect(Unit) {
  while(true) {
   val now=java.util.Date()
   clock=java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault()).format(now)
   date=java.text.SimpleDateFormat("MMM dd",java.util.Locale.getDefault()).format(now).uppercase()
   kotlinx.coroutines.delay(15_000)
  }
 }
 val stateColor=when(reactorState) {
  "THINKING"->Color(0xFF98D0DA)
  "EXECUTING"->Color(0xFFF3BF26)
  "ERROR"->Color(0xFFFF897D)
  else->RaphaelCyan
 }
 val status=when(reactorState) {
  "LISTENING"->"Voice standby is controlled from the Voice screen."
  "THINKING"->"Raphael is preparing a response when you send a chat."
  "SPEAKING"->"Speech output is available from the Voice screen."
  "EXECUTING"->"Operator actions require supported permissions and confirmation."
  "ERROR"->"No operation is running. Check provider and permission settings."
  else->"Raphael dashboard ready. Choose a module or start a chat."
 }
 Column(
  Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF060A14),Color(0xFF0B1221),Color(0xFF071321)))).padding(horizontal=16.dp, vertical=12.dp),
  verticalArrangement=Arrangement.spacedBy(15.dp)
 ) {
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
    Box(Modifier.size(36.dp).border(1.dp,RaphaelCyan.copy(alpha=.55f),CircleShape),contentAlignment=Alignment.Center) {
     Text("◎",color=RaphaelCyan,style=MaterialTheme.typography.titleLarge)
    }
    Column {
     Text("RAPHAEL",color=Color.White,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
     Text("OPENRAPHAEL · READY",color=Color(0xFF2EE6A6),style=MaterialTheme.typography.labelSmall)
    }
   }
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
    Column(horizontalAlignment=Alignment.End) {
     Text(clock,color=Color.White,style=MaterialTheme.typography.titleSmall)
     Text("$date · LOCAL",color=Color(0xFF98D0DA),style=MaterialTheme.typography.labelSmall)
    }
    IconButton(onClick={navigate("settings")}) { Icon(Icons.Default.Settings, contentDescription = "Open settings", tint = Color(0xFF98D0DA)) }
   }
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
   Column(Modifier.weight(1f)) {
    Text("Good day, ${displayName.ifBlank{"Sir"}}.",color=Color.White,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
    Text(status,color=Color(0xFF98D0DA),style=MaterialTheme.typography.bodySmall)
   }
   Surface(shape=RoundedCornerShape(50),color=stateColor.copy(alpha=.14f),border=androidx.compose.foundation.BorderStroke(1.dp,stateColor.copy(alpha=.65f))) {
    Text(reactorState,Modifier.padding(horizontal=11.dp,vertical=6.dp),color=stateColor,style=MaterialTheme.typography.labelSmall)
   }
  }
  Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
   Box(Modifier.size(250.dp).background(Color(0xFF04070E),CircleShape).border(1.dp,Color(0xFF18334A),CircleShape),contentAlignment=Alignment.Center) {
    Box(Modifier.size(214.dp).background(RaphaelCyan.copy(alpha=.035f),CircleShape).border(1.dp,stateColor.copy(alpha=.5f),CircleShape).scale(pulse))
    Box(Modifier.size(184.dp).border(2.dp,Color(0xFF46DFFF).copy(alpha=.55f),CircleShape).scale(1.02f/pulse))
    Box(Modifier.size(146.dp).border(1.dp,stateColor.copy(alpha=.7f),CircleShape),contentAlignment=Alignment.Center) {
     Surface(Modifier.size(102.dp).scale(pulse),shape=CircleShape,color=Color(0xFF123D5B),border=androidx.compose.foundation.BorderStroke(2.dp,stateColor)) {
      Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
       Text("R",color=Color.White,style=MaterialTheme.typography.displayLarge)
       Text("AI CORE",color=stateColor,style=MaterialTheme.typography.labelSmall)
      }
     }
    }
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterHorizontally)) {
    listOf("IDLE","LISTENING","THINKING","SPEAKING","EXECUTING","ERROR").forEach { state ->
     val active=reactorState==state
     TextButton(onClick={reactorState=state},contentPadding=PaddingValues(horizontal=7.dp,vertical=2.dp),colors=ButtonDefaults.textButtonColors(contentColor=if(active)stateColor else Color(0xFF98D0DA))) {
      Text(state,style=MaterialTheme.typography.labelSmall)
     }
    }
   }
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   DashTile("PROVIDER","Manage cloud AI",Modifier.weight(1f)){navigate("providers")}
   DashTile("MEMORY","Saved context",Modifier.weight(1f)){navigate("memory")}
   DashTile("TASKS","Projects & reminders",Modifier.weight(1f)){navigate("operator")}
  }
  Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
   Text("QUICK COMMANDS",color=Color(0xFF98D0DA),style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold)
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
    DashTile("AGENT CENTER","Specialist profiles",Modifier.weight(1f)){navigate("agents")}
    DashTile("PROMPT EDITOR","Custom instructions",Modifier.weight(1f)){navigate("prompts")}
   }
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
    DashTile("DIAGNOSTICS","Activity reports",Modifier.weight(1f)){navigate("activity")}
    DashTile("PRIVACY GUARD","Permissions",Modifier.weight(1f)){navigate("permissions")}
   }
  }
  Row(Modifier.fillMaxWidth().background(Color(0xFF10192D),RoundedCornerShape(12.dp)).border(1.dp,Color(0xFF18334A),RoundedCornerShape(12.dp)).padding(7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
   IconButton(onClick={navigate("voice")}) { Icon(Icons.Default.Mic, contentDescription = "Open voice assistant", tint = RaphaelCyan) }
   androidx.compose.material3.OutlinedTextField(
    value=command,onValueChange={command=it},modifier=Modifier.weight(1f),
    placeholder={Text("Issue command to Raphael…",style=MaterialTheme.typography.bodySmall)},
    singleLine=true,shape=RoundedCornerShape(8.dp),
    colors=OutlinedTextFieldDefaults.colors(
     focusedBorderColor=RaphaelCyan,unfocusedBorderColor=Color.Transparent,
     focusedTextColor=Color.White,unfocusedTextColor=Color.White,
     focusedContainerColor=Color.Transparent,unfocusedContainerColor=Color.Transparent
    )
   )
   Button(enabled=command.isNotBlank(),onClick={onSendCommand(command.trim());command="";reactorState="THINKING"},contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp)) { Icon(Icons.Default.Send, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Send") }
  }
 }
}
@Composable private fun DashTile(title:String,detail:String,modifier:Modifier=Modifier,onClick:()->Unit) {
 Card(onClick=onClick,modifier=modifier,colors=CardDefaults.cardColors(containerColor=RaphaelPanel)) {
  Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text(title,color=RaphaelCyan,fontWeight=FontWeight.Bold);Text(detail,style=MaterialTheme.typography.bodySmall)}
 }
}

@Composable fun AgentCenterScreen(openAgent:(AgentType)->Unit) {
 val agents=listOf(
  AgentType.GENERAL to "Everyday conversation and problem solving",
  AgentType.RESEARCH to "Research planning and fact/uncertainty separation",
  AgentType.CODING to "Code drafting, explanation and review",
  AgentType.FILE_ANALYSIS to "Analysis of files you explicitly select",
  AgentType.TASK_MANAGEMENT to "Project planning and actionable task breakdown",
  AgentType.ANDROID_OPERATIONS to "Supported, permissioned Android operations",
  AgentType.AUTOMATION to "Safe reminder and automation planning"
 )
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
  ScreenHeading("AGENT CENTER","Choose a specialist profile for your next chat")
  Text("Profiles guide the selected cloud provider; they do not independently execute tools or bypass permissions.",style=MaterialTheme.typography.bodySmall)
  agents.forEachIndexed { index, item ->
   Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)) {
    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
     Text("0"+(index+1),color=RaphaelCyan)
     Spacer(Modifier.width(12.dp))
     Column(Modifier.weight(1f)) {
      Text(item.first.name.replace("_"," ").lowercase().replaceFirstChar { it.uppercase() },fontWeight=FontWeight.SemiBold)
      Text(item.second,style=MaterialTheme.typography.bodySmall)
     }
     TextButton(onClick={openAgent(item.first)}) { Text("Select") }
    }
   }
  }
 }
}

@Composable fun FeatureConfigurationScreen(context:Context,onChanged:()->Unit = {}) {
 val store=remember{FeatureConfigStore(context)}; var rev by remember{mutableIntStateOf(0)}
 Column(Modifier.fillMaxSize().padding(16.dp)) {
  ScreenHeading("FEATURE CONFIGURATION","Module switches, configuration and implementation status")
  Text("Disabled modules are hidden from the navigation menu. Android permissions remain controlled by the operating system.",style=MaterialTheme.typography.bodySmall)
  LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
   items(flags,key={it.id}){f->val on=remember(rev,f.id){store.enabled(f.id)}
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){
     Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
      Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(f.title,fontWeight=FontWeight.SemiBold);Text(f.detail,style=MaterialTheme.typography.bodySmall)};Switch(on,{store.set(f.id,it);rev++;onChanged()})}
      Text("Status: "+f.status,color=RaphaelCyan,style=MaterialTheme.typography.labelSmall)
     }
    }
   }
  }
 }
}

@Composable fun CustomPromptCenterScreen(context:Context) {
 val store=remember{CustomPromptStore(context)}
 var list by remember{mutableStateOf(store.all())};var active by remember{mutableStateOf(store.activeId())};var promptPage by remember{mutableIntStateOf(1)}
 var name by remember{mutableStateOf("")};var body by remember{mutableStateOf("")};var editing by remember{mutableStateOf<String?>(null)}
 var pendingReplace by remember{mutableStateOf<SavedPrompt?>(null)};var notice by remember{mutableStateOf("Saved prompts stay on this device. Only the active prompt is appended to chat instructions.")};val scope=rememberCoroutineScope()
 fun refresh(){list=store.all();active=store.activeId()}
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  ScreenHeading("CUSTOM PROMPT CENTER","Save, edit, activate and deactivate custom instructions")
  OutlinedTextField(name,{name=it},label={Text("Prompt name")},singleLine=true,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(body,{body=it},label={Text("Paste custom prompt")},minLines=4,modifier=Modifier.fillMaxWidth())
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   Button(enabled=name.isNotBlank()&&body.isNotBlank(),onClick={
    val old=list.firstOrNull{it.name.equals(name.trim(),true)&&it.id!=editing}
    val candidate=SavedPrompt(editing?:java.util.UUID.randomUUID().toString(),name.trim(),body.trim())
    if(old!=null)pendingReplace=old else{
     val previous=list
     val next=(list.filterNot{it.id==candidate.id}+candidate)
     scope.runOptimisticMutation(previous,next,{list=it},{store.save(candidate)},{editing=candidate.id;notice="Prompt saved."},{notice="Save failed; previous prompts restored. "+(it.message ?: "")})
    }
   }){Text("Save prompt")}
   OutlinedButton(onClick={name="";body="";editing=null}){Text("New")}
  }
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={
    val previous=active
    scope.runOptimisticMutation(previous,null,{active=it},{store.activate(null)},
     {notice="Default Raphael instructions restored; saved prompts retained."},
     {notice="Could not restore defaults; previous prompt selection restored."})
   }){Text("Restore defaults")}
   OutlinedButton(onClick={
    val previous=active
    scope.runOptimisticMutation(previous,null,{active=it},{store.activate(null)},
     {notice="Custom prompt deactivated."},
     {active=previous;notice="Deactivation failed; previous prompt restored."})
   }){Text("Deactivate")}
  }
  Text("Saved prompts ("+list.size+")",style=MaterialTheme.typography.titleMedium)
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
   items(LocalPagination.page(list.sortedWith(compareBy<SavedPrompt> { it.name.lowercase() }.thenBy { it.id }),promptPage),key={it.id}){p->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){
    Column(Modifier.padding(12.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.SemiBold);if(active==p.id)Text("ACTIVE",color=RaphaelCyan,style=MaterialTheme.typography.labelSmall)};TextButton(onClick={val old=active;scope.runOptimisticMutation(old,p.id,{active=it},{store.activate(p.id)},{notice="Activated: "+p.name},{active=old;notice="Activation failed; previous prompt restored."})}){Text("Activate")}}
     Text(p.body.take(160),style=MaterialTheme.typography.bodySmall)
     Row{TextButton(onClick={editing=p.id;name=p.name;body=p.body}){Text("Edit")};TextButton(onClick={store.delete(p.id);refresh();notice="Prompt deleted."}){Text("Delete")}}
    }
   }}
  }
  if(LocalPagination.hasMore(list,promptPage)) TextButton(onClick={promptPage++}){Text("Load more prompts")}
  Text(notice,style=MaterialTheme.typography.bodySmall)
 }
 if (pendingReplace != null) {
  AlertDialog(
   onDismissRequest = { pendingReplace = null },
   title = { Text("Replace saved prompt?") },
   text = { Text("A prompt with this name already exists. Replace its contents?") },
   confirmButton = {
    TextButton(onClick = {
     val existing = pendingReplace!!
     val candidate = SavedPrompt(existing.id, name.trim(), body.trim())
     val previous = list
     val next = previous.map { if (it.id == existing.id) candidate else it }
     pendingReplace = null
     scope.runOptimisticMutation(previous,next,{list=it},{store.save(candidate)},
      {editing=existing.id;notice="Prompt replaced after confirmation."},
      {notice="Replacement failed; previous prompt restored. "+(it.message ?: "")})
    }) { Text("Replace") }
   },
   dismissButton = { TextButton(onClick = { pendingReplace = null }) { Text("Cancel") } }
  )
 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AutomationCenterScreen(context:Context,openTasks:()->Unit) {
 val store=remember{ai.openraphael.ai.OperatorStore(context)}
 var snapshot by remember{mutableStateOf(store.snapshot())}
 var reminderPage by remember{mutableIntStateOf(1)}
 var backgroundPage by remember{mutableIntStateOf(1)}
 val backgroundStore=remember{ai.openraphael.ai.BackgroundAiTaskStore(context)}
 var backgroundTasks by remember{mutableStateOf(backgroundStore.all())}
 var backgroundPrompt by remember{mutableStateOf("")}
 var backgroundAgent by remember{mutableStateOf(ai.openraphael.ai.AgentType.GENERAL)}
 var agentMenu by remember{mutableStateOf(false)}
 var queueNotice by remember{mutableStateOf("Background AI tasks run on this device when network access is available.")}
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  ScreenHeading("AUTOMATION CENTER","Scheduled reminders and approved workflows")
  Text("Current automation supports explicit reminders and queued cloud-AI jobs through WorkManager. Delivery may be delayed by Android battery policies; unattended macros are not enabled.",style=MaterialTheme.typography.bodySmall)
  Text("Queue a background AI task",style=MaterialTheme.typography.titleMedium)
  OutlinedTextField(value=backgroundPrompt,onValueChange={backgroundPrompt=it},label={Text("Task prompt")},minLines=2,maxLines=5,modifier=Modifier.fillMaxWidth())
  ExposedDropdownMenuBox(expanded=agentMenu,onExpandedChange={agentMenu=it}) {
   OutlinedTextField(value=backgroundAgent.name.replace("_"," ").lowercase().replaceFirstChar{it.uppercase()},onValueChange={},readOnly=true,label={Text("Specialist agent")},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded=agentMenu)},modifier=Modifier.menuAnchor().fillMaxWidth())
   ExposedDropdownMenu(expanded=agentMenu,onDismissRequest={agentMenu=false}) {
    ai.openraphael.ai.AgentType.entries.forEach { item -> DropdownMenuItem(text={Text(item.name.replace("_"," ").lowercase().replaceFirstChar{it.uppercase()})},onClick={backgroundAgent=item;agentMenu=false}) }
   }
  }
  Button(enabled=backgroundPrompt.isNotBlank(),onClick={
   runCatching { ai.openraphael.ai.BackgroundAiQueue.enqueue(context,backgroundPrompt,backgroundAgent) }
    .onSuccess { backgroundPrompt="";backgroundTasks=backgroundStore.all();backgroundPage=1;queueNotice="Background task queued. Its status and result appear below." }
    .onFailure { queueNotice="Could not queue task: "+(it.message ?: "unknown error") }
  },modifier=Modifier.fillMaxWidth()){Text("Queue AI task")}
  Text(queueNotice,style=MaterialTheme.typography.bodySmall)
  Text("Enabled reminders: "+snapshot.reminders.count{it.enabled},style=MaterialTheme.typography.titleLarge,color=RaphaelCyan)
  LocalPagination.page(snapshot.reminders.sortedWith(compareBy<ai.openraphael.ai.OperatorReminder>{it.triggerAtEpochMs}.thenBy{it.id}),reminderPage).forEach{r->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(12.dp)){Text(r.title,fontWeight=FontWeight.SemiBold);Text(if(r.enabled)"Scheduled" else "Disabled",color=RaphaelCyan);Text(r.details,style=MaterialTheme.typography.bodySmall);Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(r.triggerAtEpochMs)),style=MaterialTheme.typography.bodySmall)}}}
  if(LocalPagination.hasMore(snapshot.reminders,reminderPage)) TextButton(onClick={reminderPage++}){Text("Load more reminders")}
  Text("Background AI tasks",style=MaterialTheme.typography.titleMedium)
  OutlinedButton(onClick={backgroundTasks=backgroundStore.all();backgroundPage=1}){Text("Refresh background jobs")}
  backgroundTasks.sortedWith(compareByDescending<ai.openraphael.ai.BackgroundAiTask>{it.createdAt}.thenBy{it.id}).take(backgroundPage * LocalPagination.DEFAULT_PAGE_SIZE).forEach{task->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(12.dp)){Text(task.agent.name+" · "+task.status.name,fontWeight=FontWeight.SemiBold);Text(task.prompt.take(120),style=MaterialTheme.typography.bodySmall);if(task.result.isNotBlank())Text(task.result.take(500),style=MaterialTheme.typography.bodySmall);if(task.error.isNotBlank())Text("Error: "+task.error,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error);if(task.status==ai.openraphael.ai.BackgroundAiStatus.FAILED) TextButton(onClick={ai.openraphael.ai.BackgroundAiQueue.enqueue(context,task.prompt,task.agent);backgroundTasks=backgroundStore.all()}){Text("Retry task")}}}}
  if(backgroundTasks.size>backgroundPage * LocalPagination.DEFAULT_PAGE_SIZE) TextButton(onClick={backgroundPage++}){Text("Load more background tasks")}
  Button(onClick=openTasks,modifier=Modifier.fillMaxWidth()){Text("Manage tasks and reminders")}
 }
}

@Composable fun ScreenHeading(title:String,subtitle:String){
 Column(verticalArrangement=Arrangement.spacedBy(3.dp)){Text(title,color=RaphaelCyan,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
}

@Composable fun ActivityLogsScreen(context: Context) {
 val store=remember{ai.openraphael.ai.OperatorStore(context)}
 var snapshot by remember{mutableStateOf(store.snapshot())};var eventPage by remember{mutableIntStateOf(1)};var reportPage by remember{mutableIntStateOf(1)}
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
  ScreenHeading("ACTIVITY LOGS","Local execution reports and operator events")
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={snapshot=store.snapshot()}){Text("Refresh")}
   Text("Events: "+snapshot.activity.size+" · Reports: "+snapshot.reports.size,modifier=Modifier.padding(top=12.dp),style=MaterialTheme.typography.bodySmall)
  }
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
   item{Text("RECENT ACTIVITY",color=RaphaelCyan,style=MaterialTheme.typography.labelLarge)}
   items(LocalPagination.page(snapshot.activity.sortedWith(compareByDescending<ai.openraphael.ai.OperatorActivity>{it.timestampEpochMs}.thenBy{it.id}),eventPage),key={it.id}){entry->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(12.dp)){Text(entry.action,fontWeight=FontWeight.SemiBold);Text(entry.level.name+" · "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(entry.timestampEpochMs)),style=MaterialTheme.typography.labelSmall,color=RaphaelCyan);Text(entry.result,style=MaterialTheme.typography.bodySmall)}}}
   item{if(LocalPagination.hasMore(snapshot.activity,eventPage)) TextButton(onClick={eventPage++}){Text("Load more activity")};Text("EXECUTION REPORTS",color=RaphaelCyan,style=MaterialTheme.typography.labelLarge)}
   items(LocalPagination.page(snapshot.reports.sortedWith(compareByDescending<ai.openraphael.ai.ExecutionReport>{it.createdAt}.thenBy{it.id}),reportPage),key={it.id}){report->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(12.dp)){Text(report.operation,fontWeight=FontWeight.SemiBold);Text(report.status+" · "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(report.createdAt)),style=MaterialTheme.typography.labelSmall,color=RaphaelCyan);Text(report.summary,style=MaterialTheme.typography.bodySmall)}}}
   item{if(LocalPagination.hasMore(snapshot.reports,reportPage)) TextButton(onClick={reportPage++}){Text("Load more reports")}}
  }
 }
}

@Composable fun SettingsHubScreen(openFeatures:()->Unit,openPrompts:()->Unit,openProviders:()->Unit,openPermissions:()->Unit){
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  ScreenHeading("SETTINGS","Personalize and manage Raphael")
  listOf(
   Triple("AI Provider Center","API keys, model IDs and provider priority",openProviders),
   Triple("Feature Configuration","Enable or disable modules and review status",openFeatures),
   Triple("Custom Prompt Center","Manage your own assistant instructions",openPrompts),
   Triple("Permissions Center","Review supported Android actions and permissions",openPermissions)
  ).forEach{item->Card(onClick=item.third,modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(16.dp)){Text(item.first,color=RaphaelCyan,fontWeight=FontWeight.SemiBold);Text(item.second,style=MaterialTheme.typography.bodySmall)}}}
  Text("Provider credentials use Android Keystore-backed encryption. Saved prompts and feature settings are stored locally on this device.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 }
}
