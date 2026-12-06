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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

@Composable fun HomeDashboard(displayName:String,context:Context,featureRevision:Int,navigate:(String)->Unit) {
 val t=rememberInfiniteTransition(label="reactor")
 val pulse by t.animateFloat(.95f,1.05f,infiniteRepeatable(tween(1600),RepeatMode.Reverse),label="pulse")
 val featureStore=remember{FeatureConfigStore(context)}
 Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF06111F),Color(0xFF0D2941)))).padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
  Text("OPENRAPHAEL  ·  SYSTEM ONLINE",color=RaphaelCyan,fontWeight=FontWeight.Bold)
  Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
   Box(Modifier.size(230.dp).scale(pulse).border(1.dp,RaphaelCyan.copy(alpha=.5f),CircleShape),contentAlignment=Alignment.Center) {
    Box(Modifier.size(190.dp).border(1.dp,Color(0xFF438BFF),CircleShape),contentAlignment=Alignment.Center) {
     Surface(Modifier.size(145.dp),shape=CircleShape,color=Color(0xFF123D5B),border=androidx.compose.foundation.BorderStroke(2.dp,RaphaelCyan)) {
      Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
       Text("R",style=MaterialTheme.typography.displayLarge,color=Color.White)
       Text("AI CORE",color=RaphaelCyan,style=MaterialTheme.typography.labelSmall)
      }
     }
    }
   }
  }
  Text("Welcome, "+displayName,style=MaterialTheme.typography.headlineSmall,color=Color.White)
  Text("Your personal AI operator dashboard",color=Color(0xFFB5C7D9))
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
   if(featureStore.enabled("chat")) DashTile("AI CHAT","Start conversation",Modifier.weight(1f)){navigate("chat")}
   if(featureStore.enabled("voice")) DashTile("VOICE","Speak with Raphael",Modifier.weight(1f)){navigate("voice")}
  }
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
   if(featureStore.enabled("tasks")) DashTile("TASKS","Projects and reminders",Modifier.weight(1f)){navigate("operator")}
   if(featureStore.enabled("agents")) DashTile("AGENTS","Specialist profiles",Modifier.weight(1f)){navigate("agents")}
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
 var list by remember{mutableStateOf(store.all())};var active by remember{mutableStateOf(store.activeId())}
 var name by remember{mutableStateOf("")};var body by remember{mutableStateOf("")};var editing by remember{mutableStateOf<String?>(null)}
 var pendingReplace by remember{mutableStateOf<SavedPrompt?>(null)};var notice by remember{mutableStateOf("Saved prompts stay on this device. Only the active prompt is appended to chat instructions.")}
 fun refresh(){list=store.all();active=store.activeId()}
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  ScreenHeading("CUSTOM PROMPT CENTER","Save, edit, activate and deactivate custom instructions")
  OutlinedTextField(name,{name=it},label={Text("Prompt name")},singleLine=true,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(body,{body=it},label={Text("Paste custom prompt")},minLines=4,modifier=Modifier.fillMaxWidth())
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   Button(enabled=name.isNotBlank()&&body.isNotBlank(),onClick={
    val old=list.firstOrNull{it.name.equals(name.trim(),true)&&it.id!=editing}
    val candidate=SavedPrompt(editing?:java.util.UUID.randomUUID().toString(),name.trim(),body.trim())
    if(old!=null)pendingReplace=old else{store.save(candidate);editing=candidate.id;refresh();notice="Prompt saved."}
   }){Text("Save prompt")}
   OutlinedButton(onClick={name="";body="";editing=null}){Text("New")}
  }
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={store.activate(null);refresh();notice="Default Raphael instructions restored; saved prompts retained."}){Text("Restore defaults")}
   OutlinedButton(onClick={store.activate(null);refresh();notice="Custom prompt deactivated."}){Text("Deactivate")}
  }
  Text("Saved prompts ("+list.size+")",style=MaterialTheme.typography.titleMedium)
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
   items(list,key={it.id}){p->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){
    Column(Modifier.padding(12.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.SemiBold);if(active==p.id)Text("ACTIVE",color=RaphaelCyan,style=MaterialTheme.typography.labelSmall)};TextButton(onClick={store.activate(p.id);refresh();notice="Activated: "+p.name}){Text("Activate")}}
     Text(p.body.take(160),style=MaterialTheme.typography.bodySmall)
     Row{TextButton(onClick={editing=p.id;name=p.name;body=p.body}){Text("Edit")};TextButton(onClick={store.delete(p.id);refresh();notice="Prompt deleted."}){Text("Delete")}}
    }
   }}
  }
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
     store.save(SavedPrompt(existing.id, name.trim(), body.trim()))
     editing = existing.id
     pendingReplace = null
     refresh()
     notice = "Prompt replaced after confirmation."
    }) { Text("Replace") }
   },
   dismissButton = { TextButton(onClick = { pendingReplace = null }) { Text("Cancel") } }
  )
 }
}

@Composable fun AutomationCenterScreen(context:Context,openTasks:()->Unit) {
 val store=remember{ai.openraphael.ai.OperatorStore(context)};var snapshot by remember{mutableStateOf(store.snapshot())}
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  ScreenHeading("AUTOMATION CENTER","Scheduled reminders and approved workflows")
  Text("Current automation supports explicit reminders through WorkManager. Delivery may be delayed by Android battery policies; unattended macros are not enabled.",style=MaterialTheme.typography.bodySmall)
  Text("Enabled reminders: "+snapshot.reminders.count{it.enabled},style=MaterialTheme.typography.titleLarge,color=RaphaelCyan)
  snapshot.reminders.sortedBy{it.triggerAtEpochMs}.forEach{r->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(12.dp)){Text(r.title,fontWeight=FontWeight.SemiBold);Text(if(r.enabled)"Scheduled" else "Disabled",color=RaphaelCyan);Text(r.details,style=MaterialTheme.typography.bodySmall);Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(r.triggerAtEpochMs)),style=MaterialTheme.typography.bodySmall)}}}
  Button(onClick=openTasks,modifier=Modifier.fillMaxWidth()){Text("Manage tasks and reminders")}
 }
}

@Composable fun ScreenHeading(title:String,subtitle:String){
 Column(verticalArrangement=Arrangement.spacedBy(3.dp)){Text(title,color=RaphaelCyan,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
}

@Composable fun ActivityLogsScreen(context: Context) {
 val store=remember{ai.openraphael.ai.OperatorStore(context)}
 var snapshot by remember{mutableStateOf(store.snapshot())}
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
  ScreenHeading("ACTIVITY LOGS","Local execution reports and operator events")
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={snapshot=store.snapshot()}){Text("Refresh")}
   Text("Events: "+snapshot.activity.size+" · Reports: "+snapshot.reports.size,modifier=Modifier.padding(top=12.dp),style=MaterialTheme.typography.bodySmall)
  }
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
   item{Text("RECENT ACTIVITY",color=RaphaelCyan,style=MaterialTheme.typography.labelLarge)}
   items(snapshot.activity.reversed(),key={it.id}){entry->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(12.dp)){Text(entry.action,fontWeight=FontWeight.SemiBold);Text(entry.level.name+" · "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(entry.timestampEpochMs)),style=MaterialTheme.typography.labelSmall,color=RaphaelCyan);Text(entry.result,style=MaterialTheme.typography.bodySmall)}}}
   item{Text("EXECUTION REPORTS",color=RaphaelCyan,style=MaterialTheme.typography.labelLarge)}
   items(snapshot.reports.reversed(),key={it.id}){report->Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=RaphaelPanel)){Column(Modifier.padding(12.dp)){Text(report.operation,fontWeight=FontWeight.SemiBold);Text(report.status+" · "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(report.createdAt)),style=MaterialTheme.typography.labelSmall,color=RaphaelCyan);Text(report.summary,style=MaterialTheme.typography.bodySmall)}}}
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
