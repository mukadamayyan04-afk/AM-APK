package ai.openraphael

import androidx.compose.foundation.layout.*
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

private data class Destination(val route:String,val label:String)
private val mainDestinations=listOf(
 Destination("home","Home"),Destination("chat","Chat"),Destination("voice","Voice"),
 Destination("operator","Tasks"),Destination("explore","Explore")
)

@Composable fun RaphaelTheme(content:@Composable()->Unit) {
 MaterialTheme(colorScheme=darkColorScheme(
  primary=Color(0xFF46DFFF),secondary=Color(0xFF7AAFFF),
  background=Color(0xFF071321),surface=Color(0xFF10243A),
  onBackground=Color.White,onSurface=Color.White
 ),content=content)
}

@Composable fun RaphaelApp(configRepository:ConfigRepository) {
 val context=LocalContext.current
 val config by configRepository.config.collectAsState(initial=AppConfig())
 val nav= rememberNavController()
 var pendingVoiceText by remember{mutableStateOf("")}
 val entry by nav.currentBackStackEntryAsState()
 val route=entry?.destination?.route
 Scaffold(
  containerColor=MaterialTheme.colorScheme.background,
  topBar={SmallTopAppBar(title={Text("RAPHAEL",color=Color(0xFF46DFFF))},actions={
   TextButton(onClick={nav.navigate("settings"){launchSingleTop=true}}){Text("SETTINGS")}
  })},
  bottomBar={
   NavigationBar(containerColor=Color(0xFF0B1B2D)){
    mainDestinations.forEach{d->
     val icon=when(d.route){"home"->Icons.Default.Home;"chat"->Icons.Default.Chat;"voice"->Icons.Default.RecordVoiceOver;"operator"->Icons.Default.Assignment;else->Icons.Default.Explore}
     NavigationBarItem(selected=route==d.route,onClick={nav.navigate(d.route){popUpTo(nav.graph.findStartDestination().id){saveState=true};launchSingleTop=true;restoreState=true}},icon={Icon(icon,contentDescription=d.label)},label={Text(d.label)})
    }
   }
  }
 ){padding->
  NavHost(navController=nav,startDestination="home",modifier=Modifier.padding(padding)){
   composable("home"){HomeDashboard(config.displayName){nav.navigate(it)}}
   composable("chat"){
    val active=remember{CustomPromptStore(context)}
    CloudChatScreen(initialDraft=pendingVoiceText,onDraftConsumed={pendingVoiceText=""},activeCustomPrompt=active.activePrompt()?.body.orEmpty())
   }
   composable("voice"){VoiceScreenWithVisualizer { text->pendingVoiceText=text;nav.navigate("chat"){launchSingleTop=true} }}
   composable("operator"){OperatorScreen(onOpenAndroidActions={nav.navigate("permissions")})}
   composable("agents"){AgentCenterScreen{nav.navigate("chat")}}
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
   composable("features"){FeatureConfigurationScreen(context)}
   composable("prompts"){CustomPromptCenterScreen(context)}
   composable("explore"){ExploreScreen(context){nav.navigate(it)}}
  }
 }
}

@Composable private fun ExploreScreen(context:android.content.Context,navigate:(String)->Unit){
 val store=remember{FeatureConfigStore(context)}
 val links=listOf(
  Triple("agents","Agent Center","Specialist assistant profiles",true),
  Triple("automation","Automation Center","Scheduled reminders",store.enabled("automation")),
  Triple("memory","Memory Center","Saved memories and conversation history",store.enabled("memory")),
  Triple("providers","AI Provider Center","Cloud providers and API settings",true),
  Triple("permissions","Permissions Center","Supported Android actions",store.enabled("android_actions")),
  Triple("activity","Activity Logs","Execution reports and local event history",true),
  Triple("settings","Settings","App preferences and configuration",true),
  Triple("features","Feature Configuration","Module switches and status",true),
  Triple("prompts","Custom Prompt Center","Your saved assistant instructions",true)
 )
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  ScreenHeading("RAPHAEL SYSTEMS","All assistant modules and controls")
  LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
   items(links.filter{it.third},key={it.first}){item->
    Card(onClick={navigate(item.first)},modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Color(0xFF10243A))){
     Column(Modifier.padding(14.dp)){Text(item.second,color=Color(0xFF46DFFF),style=MaterialTheme.typography.titleMedium);Text(item.third,style=MaterialTheme.typography.bodySmall)}
    }
   }
  }
 }
}

@Composable private fun VoiceScreenWithVisualizer(onSend:(String)->Unit){
 val transition=androidx.compose.animation.core.rememberInfiniteTransition(label="voice")
 val values=(0..5).map{index->
  val h by transition.animateFloat(12f,if(index%2==0)38f else 27f,androidx.compose.animation.core.infiniteRepeatable(
   androidx.compose.animation.core.tween(450+index*90,delayMillis=index*70),
   androidx.compose.animation.core.RepeatMode.Reverse),label="bar$index")
  h
 }
 Column(Modifier.fillMaxSize()){
  Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
   values.forEach{height->Surface(Modifier.padding(horizontal=4.dp).width(5.dp).height(height.dp),shape=MaterialTheme.shapes.small,color=Color(0xFF46DFFF)){}}
  }
  VoiceOperatorScreen(onSend)
 }
}
