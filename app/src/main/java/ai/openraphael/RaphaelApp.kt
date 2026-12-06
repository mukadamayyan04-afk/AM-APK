package ai.openraphael

import androidx.compose.foundation.layout.*
import ai.openraphael.ai.AgentType
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*

private data class Destination(val route:String,val label:String,val feature:String)
private data class ExploreLink(val route:String,val title:String,val detail:String,val enabled:Boolean)
private val mainDestinations=listOf(
 Destination("home","Home","home"),
 Destination("chat","Chat","chat"),
 Destination("voice","Voice","voice"),
 Destination("operator","Tasks","tasks"),
 Destination("explore","Explore","explore")
)

@Composable fun RaphaelTheme(content: @Composable () -> Unit) {
 MaterialTheme(colorScheme=darkColorScheme(
  primary=Color(0xFF46DFFF),secondary=Color(0xFF7AAFFF),
  background=Color(0xFF071321),surface=Color(0xFF10243A),
  onBackground=Color.White,onSurface=Color.White
 ),content=content)
}

@Composable fun RaphaelApp(configRepository:ConfigRepository) {
 val context=LocalContext.current
 val config by configRepository.config.collectAsState(initial=AppConfig())
 val featureStore=remember{FeatureConfigStore(context)}
 val nav=rememberNavController()
 var pendingVoiceText by remember{mutableStateOf("")}
 var pendingAgent by remember{mutableStateOf(AgentType.GENERAL)}
 var featureRevision by remember{mutableIntStateOf(0)}
 val entry by nav.currentBackStackEntryAsState()
 val route=entry?.destination?.route
 Scaffold(
  containerColor=MaterialTheme.colorScheme.background,
  bottomBar={
   NavigationBar(containerColor=Color(0xFF0B1B2D)){
    mainDestinations.filter{it.route=="home" || it.route=="explore" || featureStore.enabled(it.feature)}.forEach{d->
     val icon=when(d.route) {
      "home"->Icons.Default.Home
      "chat"->Icons.Default.Chat
      "voice"->Icons.Default.RecordVoiceOver
      "operator"->Icons.Default.Assignment
      else->Icons.Default.Explore
     }
     NavigationBarItem(
      selected=route==d.route,
      onClick={nav.navigate(d.route){popUpTo(nav.graph.findStartDestination().id){saveState=true};launchSingleTop=true;restoreState=true}},
      icon={Icon(icon,contentDescription=d.label)},label={Text(d.label)}
     )
    }
   }
  }
 ){padding->
  NavHost(navController=nav,startDestination="home",modifier=Modifier.padding(padding)){
   composable("home"){HomeDashboard(config.displayName,context,featureRevision,{nav.navigate(it)},{text->pendingVoiceText=text;nav.navigate("chat"){launchSingleTop=true}})}
   composable("chat"){
    val promptStore=remember{CustomPromptStore(context)}
    CloudChatScreen(
     initialDraft=pendingVoiceText,
     initialAgent=pendingAgent,
     featureRevision=featureRevision,
     onDraftConsumed={pendingVoiceText=""},
     activeCustomPrompt=promptStore.activePrompt()?.body.orEmpty()
    )
   }
   composable("voice"){VoiceScreenWithVisualizer{text->pendingVoiceText=text;nav.navigate("chat"){launchSingleTop=true}}}
   composable("operator"){OperatorScreen(onOpenAndroidActions={if(featureStore.enabled("android_actions")) nav.navigate("permissions")})}
   composable("agents"){AgentCenterScreen{agent->pendingAgent=agent;nav.navigate("chat")}}
   composable("automation"){AutomationCenterScreen(context){nav.navigate("operator")}}
   composable("memory"){MemoryScreen()}
   composable("providers"){ProviderCenterScreen()}
   composable("permissions"){AndroidActionsScreen()}
   composable("activity"){ActivityLogsScreen(context)}
   composable("settings"){SettingsHubScreen(
    openFeatures={nav.navigate("features")},
    openPrompts={nav.navigate("prompts")},
    openProviders={nav.navigate("providers")},
    openPermissions={nav.navigate("permissions")}
   )}
   composable("features"){FeatureConfigurationScreen(context){featureRevision++}}
   composable("prompts"){CustomPromptCenterScreen(context)}
   composable("explore"){ExploreScreen(context,featureRevision){nav.navigate(it)}}
  }
 }
}

@Composable private fun ExploreScreen(context:android.content.Context,featureRevision:Int,navigate:(String)->Unit) {
 val store=remember{FeatureConfigStore(context)}
 val links=listOf(
  ExploreLink("settings","Settings","App preferences and configuration",true),
  ExploreLink("agents","Agent Center","Specialist assistant profiles",store.enabled("agents")),
  ExploreLink("automation","Automation Center","Scheduled reminders",store.enabled("automation")),
  ExploreLink("memory","Memory Center","Saved memories and conversation history",store.enabled("memory")),
  ExploreLink("providers","AI Provider Center","Cloud providers and API settings",true),
  ExploreLink("permissions","Permissions Center","Supported Android actions",store.enabled("android_actions")),
  ExploreLink("activity","Activity Logs","Execution reports and local event history",true),
  ExploreLink("settings","Settings","App preferences and configuration",true),
  ExploreLink("features","Feature Configuration","Module switches and status",true),
  ExploreLink("prompts","Custom Prompt Center","Your saved assistant instructions",true)
 )
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  ScreenHeading("RAPHAEL SYSTEMS","All assistant modules and controls")
  LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
   items(links.filter{it.enabled},key={it.route}){item->
    Card(onClick={navigate(item.route)},modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Color(0xFF10243A))){
     Column(Modifier.padding(14.dp)){
      Text(item.title,color=Color(0xFF46DFFF),style=MaterialTheme.typography.titleMedium)
      Text(item.detail,style=MaterialTheme.typography.bodySmall)
     }
    }
   }
  }
 }
}

@Composable private fun VoiceScreenWithVisualizer(onSend:(String)->Unit) {
 val transition=androidx.compose.animation.core.rememberInfiniteTransition(label="voice")
 val pulse by transition.animateFloat(
  0.45f,1f,
  androidx.compose.animation.core.infiniteRepeatable(
   androidx.compose.animation.core.tween(520),
   androidx.compose.animation.core.RepeatMode.Reverse
  ),label="voicePulse"
 )
 Column(Modifier.fillMaxSize()){
  Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
   repeat(6){index->
    val barHeight=(12f+(index%3)*7f)*pulse
    Surface(Modifier.padding(horizontal=4.dp).width(5.dp).height(barHeight.dp),shape=MaterialTheme.shapes.small,color=Color(0xFF46DFFF)){}
   }
  }
  VoiceOperatorScreen(onSend)
 }
}
