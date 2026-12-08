package dev.batterytwin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.lifecycleScope
import dev.batterytwin.ui.*
import kotlinx.coroutines.*

class MainActivity : ComponentActivity(){
    private val twin:TwinState by viewModels()
    private var monitoring:Job?=null
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { MaterialTheme(colorScheme=dev.batterytwin.ui.theme){ BatteryTwin(twin,intent.getBooleanExtra("mission",false)) } }
    }
    override fun onResume(){
        super.onResume();twin.refreshPermissions()
        monitoring=lifecycleScope.launch {
            while(isActive){
                try { twin.tick() } catch(e:CancellationException){throw e} catch(e:Exception){twin.notice="Could not update local observations. Monitoring will retry."}
                delay(twin.prefs.getInt("interval",10).coerceIn(5,90)*1000L)
            }
        }
    }
    override fun onPause(){monitoring?.cancel();twin.suspendMonitoring();super.onPause()}
}
@Composable private fun BatteryTwin(vm:TwinState,openMission:Boolean){
    val tabs=listOf("Home","Twin","Mission","Optimize","Insights")
    val icons=listOf(Icons.Default.Home,Icons.Default.Info,Icons.AutoMirrored.Filled.List,Icons.Default.Settings,Icons.Default.Star)
    var tab by rememberSaveable { mutableStateOf(if(openMission) "Mission" else "Home") }
    var page by rememberSaveable { mutableStateOf("") }
    var intro by rememberSaveable {mutableStateOf(!vm.flag("intro"))}
    val holder=rememberSaveableStateHolder()
    val bar=remember { SnackbarHostState() }
    LaunchedEffect(vm.notice){ if(vm.notice.isNotEmpty()){val msg=vm.notice;bar.showSnackbar(msg);if(vm.notice==msg)vm.notice=""} }
    val go:(String)->Unit={if(it in tabs){tab=it;page=""}else page=it}
    BackHandler(page.isNotEmpty() || tab!="Home"){if(page.isNotEmpty())page="" else tab="Home"}
    Scaffold(containerColor=Ink,snackbarHost={SnackbarHost(bar)},bottomBar={
        if(!intro) NavigationBar(containerColor=Panel,tonalElevation=0.dp){ tabs.forEachIndexed { i,name->
            NavigationBarItem(tab==name && page.isEmpty(),{go(name)},icon={Icon(icons[i],contentDescription=null)},
                label={Text(name,fontSize=11.sp,maxLines=1)},colors=NavigationBarItemDefaults.colors(indicatorColor=Line,selectedIconColor=Mint,selectedTextColor=Mint))
        } }
    }) { padding->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()){
            Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                if(page.isNotEmpty()) IconButton({page=""}){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back")}
                Canvas(Modifier.size(28.dp)){ val w=size.width;val h=size.height
                    drawLine(Mint,Offset(w*.08f,h*.74f),Offset(w*.42f,h*.18f),4.dp.toPx())
                    drawLine(Mint,Offset(w*.41f,h*.80f),Offset(w*.80f,h*.15f),4.dp.toPx()) }
                Text("BatteryTwin",Modifier.weight(1f).padding(start=8.dp),fontWeight=FontWeight.Bold,fontSize=21.sp)
                if(!intro && page!="Settings") IconButton({go("Settings")}){Icon(Icons.Default.Settings,"Settings",tint=Muted)}
            }
            val screen=if(intro)"Welcome" else page.ifEmpty {tab}
            holder.SaveableStateProvider(screen) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start=20.dp,end=20.dp,top=12.dp,bottom=24.dp),
                    verticalArrangement=Arrangement.spacedBy(16.dp)){
                    when(screen){
                        "Welcome"->{Label("Predictive battery intelligence");Heading("Will your battery last through your plans?")
                            CardBox {Label("On this device");Text("Plan a workload, check the energy budget and see which changes could help.")
                                Note("BatteryTwin reads Android battery sensors while open. Forecasts use local models and show the origin of their estimates.") }
                            CardBox {Label("You stay in control");Note("Mission planning works without optional permissions. Automatic adjustments are off until you choose the actions to allow.") }
                            Action("Start monitoring"){vm.update("intro",true);intro=false}
                        }
                        "Home"->Dashboard(vm,go);"Twin"->Twin(vm);"Mission"->Mission(vm,go)
                        "Optimize"->Optimize(vm,go);"Insights"->Insights(vm);"Settings"->Preferences(vm,go)
                        "Simulator"->Simulator(vm);"Benchmark"->Benchmark(vm)
                    }
                }
            }
        }
    }
}
