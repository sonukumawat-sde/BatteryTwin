package dev.batterytwin.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import dev.batterytwin.*
import dev.batterytwin.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import kotlin.math.roundToInt

@Composable private fun systemPage(vm:TwinState): (String,Boolean)->Unit {
    val ctx=LocalContext.current
    return { action,appSpecific->
        val i=Intent(action)
        if(appSpecific) i.data=Uri.parse("package:"+ctx.packageName)
        runCatching {ctx.startActivity(i)}.onFailure {vm.notice="This Android settings screen is unavailable."}
    }
}
@Composable fun Optimize(vm:TwinState,go:(String)->Unit){
    val sys=systemPage(vm)
    val strategy=vm.options.firstOrNull()
    Heading("Smart optimizer")
    CardBox {Label("Control policy");Text(vm.mode.name);Note("Automatic actions are "+if(vm.flag("auto")) "enabled during at-risk active missions." else "off. You control each allowed action.")
        Secondary("Optimization preferences"){go("Settings")} }
    CardBox { Label("Recommended actions")
        if(vm.forecast==null) Note("Create a mission to compare the modeled benefit of changes.")
        else if(strategy==null) Note("No modeled brightness reduction fits the current setting and floor.")
        else {
            Text("Reduce display brightness",style=MaterialTheme.typography.titleLarge)
            Metric("Target setting","${strategy.target} / 255")
            Metric("Projected demand reduction",strategy.saved.fmt(3)+" Wh")
            Note("Keeps all scheduled tasks. System-wide brightness needs manual brightness mode and Android settings access.")
            if(vm.settingsAllowed && vm.flag("allowDim")) Action("Apply brightness change"){vm.applyDim()}
            else Secondary("Review brightness permissions"){go("Settings")}
        }
        if(vm.flag("allowSampling")) Secondary("Use 30-second sampling"){vm.action(vm.controls.sampling,30)}
        if(vm.flag("allowTimeout") && vm.settingsAllowed && vm.remaining.tasks.none {it.priority==Priority.Essential})
            Secondary("Set 30-second display timeout"){vm.action(vm.controls.timeout,30000)}
        Secondary("Restore previous settings"){vm.restore()}
        TextButton({sys(Settings.ACTION_BATTERY_SAVER_SETTINGS,false)}){Text("Open Android battery saver")}
    }
    Secondary("Open benchmark lab",vm.forecast!=null){go("Benchmark")}
    CardBox {Label("Activity log")
        if(vm.history.audits.isEmpty()) Note("No recorded changes.")
        vm.history.audits.take(8).forEach {Text(it.key+" • "+it.status);Note("${clock(it.at)}  ·  ${it.old} → ${it.target}  ·  ${it.reason}")}
    }
}
private fun report(vm:TwinState):String {
    val f=requireNotNull(vm.forecast);val op=vm.options.firstOrNull();val optimized=op?.forecast ?: f
    val rows=mutableListOf<List<Any?>>()
    fun row(vararg v:Any?){rows+=v.toList()}
    row("BatteryTwin forecast benchmark","value","unit / interpretation")
    row("Timestamp",Instant.now().toString());row("Device",Build.MANUFACTURER+" "+Build.MODEL)
    row("Mission",vm.plan.title);row("Live charge",vm.sample?.level,"%");row("Available energy",vm.pack?.remainingWh,"Wh");row("Capacity provenance",vm.pack?.origin)
    row("Calibration factor",vm.cal.factor);row("Valid intervals",vm.cal.count);row("Reserve",vm.plan.reserve,"%")
    row("Scenario horizon",vm.remaining.horizon,"min");row("Charging break",vm.remaining.topUp?.toString() ?: "None")
    row("Environment",vm.context);row("Change",op?.let {"Brightness to ${it.target}/255"} ?: "No eligible strategy")
    row("Metric","Baseline","Optimized");row("Energy demand Wh",f.requiredWh,optimized.requiredWh);row("End charge %",f.end,optimized.end)
    row("Readiness",f.score,optimized.score);row("Risk",f.risk,optimized.risk);row("Projected savings Wh",f.requiredWh-optimized.requiredWh)
    row("Task","Start min","Duration min","Priority","Intensity");vm.remaining.tasks.forEach {row(it.kind.title,it.start,it.minutes,it.priority,it.intensity)}
    row("Limitations","Matched modeled scenarios. Energy and savings depend on engineering priors, capacity provenance and device calibration.")
    fun quote(v:Any?):String { var s=v?.toString().orEmpty()
        if(v is String && s.trimStart().firstOrNull() in listOf('=','+','-','@','\t','\r')) s="'"+s
        return "\""+s.replace("\"","\"\"")+"\"" }
    return rows.joinToString("\r\n"){it.joinToString(","){v->quote(v)}}
}
@Composable fun Benchmark(vm:TwinState){
    Heading("Benchmark lab")
    val base=vm.forecast
    if(base==null){Note("Add mission tasks and wait for a battery reading.");return}
    val strategy=vm.options.firstOrNull();val opt=strategy?.forecast ?: base
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    var csv by rememberSaveable {mutableStateOf("")}
    val create=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        if(uri!=null)scope.launch { vm.notice=runCatching { withContext(Dispatchers.IO){requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use {it.write(csv)}};"CSV report saved" }.getOrElse {"Export failed. Choose another destination."} }
    }
    CardBox {Label("Matched scenarios");Note("Both forecasts use the same starting charge, tasks, duration, context and charge breaks. The proposed change affects display demand.")
        Chart(listOf(Trace(base.points.map {it.minute.toDouble() to it.level},Amber),Trace(opt.points.map {it.minute.toDouble() to it.level},Mint)),"Amber baseline · green optimized · 0–100%")
        Metric("Baseline demand",base.requiredWh.fmt(2)+" Wh");Metric("Optimized demand",opt.requiredWh.fmt(2)+" Wh")
        Metric("End charge","${base.end.fmt()}% → ${opt.end.fmt()}%")
        Metric("Projected savings",(base.requiredWh-opt.requiredWh).fmt(3)+" Wh")
        Metric("Readiness","${base.score} → ${opt.score}");Metric("Baseline outlook",base.risk);Metric("Optimized outlook",opt.risk)
        val savedTime=vm.cal.smoothW?.takeIf {it>0}?.let {60*(base.requiredWh-opt.requiredWh)/it}
        Metric("Runtime equivalent",savedTime?.let {it.fmt()+" min at observed load"} ?: "Learning discharge rate")
        Note(strategy?.let {"Assumed change • brightness ${it.target}/255. Estimates are projections."} ?: "No eligible brightness change. Both scenarios are identical.")
        Action("Export benchmark CSV"){
            csv=report(vm)
            runCatching { create.launch("BatteryTwin-benchmark.csv") }
                .onFailure { vm.notice="Android could not open a document destination." }
        }
    }
}
@Composable fun Insights(vm:TwinState){
    val scope=rememberCoroutineScope()
    Heading("Energy insights")
    Select("Window",vm.days,listOf(1,7,30),{"Last $it day"+if(it==1) "" else "s"}){vm.days=it;scope.launch {vm.refreshHistory()}}
    val h=vm.history
    CardBox {Label("Battery history");Chart(listOf(Trace(h.rows.mapNotNull {r->r.level?.let {r.at.toDouble() to it}},Mint)),"Observed charge · 0–100% · ${h.rows.size} samples",maxGap=95000.0)
        val temps=h.rows.mapNotNull {r->r.temp?.let {r.at.toDouble() to it}}
        if(temps.isNotEmpty()){val low=temps.minOf {it.second}-1;val high=temps.maxOf {it.second}+1
            Chart(listOf(Trace(temps,Amber)),"Temperature · ${low.fmt()}–${high.fmt()} °C",low,high,95000.0)}
        Metric("Mean sampled discharge",h.rows.mapNotNull {it.watts}.takeIf {it.isNotEmpty()}?.average()?.let {it.fmt(2)+" W"} ?: "Learning")
    }
    CardBox {Label("Prediction accuracy");Metric("Matched 15-min forecasts",h.errors.size.toString())
        Metric("Mean absolute error",vm.mae?.let {it.fmt(2)+" pp"} ?: "Learning")
        if(h.errors.isNotEmpty()){Metric("Latest signed error",h.errors.first().fmt(2)+" pp")
            Note("Recent absolute errors • "+h.errors.take(5).joinToString {kotlin.math.abs(it).fmt(1)}+" pp")}
        Note("Matches require continuous foreground observations with unchanged power, display-interactive and network states.")
    }
    CardBox {Label("Charging routine");Text(h.routine)
        h.rows.zipWithNext().filter {(a,b)->a.plugged!=b.plugged && b.at-a.at<=95000}.takeLast(5).forEach { (_,b)->Note("${clock(b.at)} · ${if(b.plugged==1) "Connected" else "Disconnected"}") }
    }
    CardBox {Label("Foreground app time");if(!vm.usageAllowed) Note("Optional usage access is off. You can enable it in Settings.")
        else if(vm.usage.isEmpty()) Note("No usage returned in this window.")
        vm.usage.forEach {Metric(it.first,"${it.second} min")}
    }
    CardBox {Label("Completed missions");if(h.missions.isEmpty()) Note("Completed mission results appear here.");h.missions.forEach {Text(it)}}
}
@Composable fun Preferences(vm:TwinState,go:(String)->Unit){
    val sys=systemPage(vm)
    val ctx=LocalContext.current
    val notifyPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){vm.update("alerts",it)}
    var confirm by rememberSaveable { mutableStateOf(false) }
    Heading("Settings")
    CardBox {Label("Optimization policy")
        Toggle("Allow automatic actions",vm.flag("auto")){vm.update("auto",it)}
        Select("Mode",vm.mode,Mode.entries,{if(it==Mode.MissionPriority)"Mission priority" else it.name}){vm.update("mode",it.name)}
        Note("Balanced targets a 15-point brightness reduction, Mission priority 8, Endurance 30 and Custom 20. The floor always takes precedence.")
        Toggle("Allow brightness changes",vm.flag("allowDim")){vm.update("allowDim",it)}
        Dial("Minimum brightness",vm.floor.toFloat(),20f..230f,"${vm.floor}/255"){vm.update("floor",it.roundToInt())}
        Toggle("Allow longer sampling intervals",vm.flag("allowSampling")){vm.update("allowSampling",it)}
        Toggle("Allow shorter screen timeout",vm.flag("allowTimeout")){vm.update("allowTimeout",it)}
        Toggle("Restore at mission finish",vm.flag("restore",true)){vm.update("restore",it)}
        Note("Automation requires sustained risk during foreground monitoring. Essential tasks are protected.")
    }
    CardBox {Label("Android access")
        Metric("System settings",if(vm.settingsAllowed)"Allowed" else "Off")
        Secondary("Manage system settings access"){sys(Settings.ACTION_MANAGE_WRITE_SETTINGS,true)}
        Note("Allows approved display changes. Revoking access can prevent restoration.")
        Metric("Usage access",if(vm.usageAllowed)"Allowed" else "Off")
        Secondary("Manage usage access"){sys(Settings.ACTION_USAGE_ACCESS_SETTINGS,false)}
        Note("Optional access shows local aggregate app time.")
        Toggle("Mission notifications",vm.flag("alerts")){ enable->
            if(enable && Build.VERSION.SDK_INT>=33) notifyPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else vm.update("alerts",enable)
        }
        TextButton({
            runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,ctx.packageName)) }
                .onFailure { vm.notice="Android notification settings are unavailable." }
        }){Text("Android notification settings")}
    }
    CardBox {Label("Model and history")
        var capacity by rememberSaveable {mutableStateOf(vm.prefs.getInt("capacity",0).takeIf {it>0}?.toString() ?: "")}
        var err by rememberSaveable {mutableStateOf("")}
        OutlinedTextField(capacity,{capacity=it;err=""},label={Text("Known capacity (mAh)")},singleLine=true)
        Secondary("Save capacity"){val v=capacity.toIntOrNull()
            if(capacity.isBlank() || v!=null && v in 300..50000){vm.update("capacity",v ?: 0);vm.notice="Capacity preference saved"}
            else err="Enter 300–50000 mAh or clear the field."}
        if(err.isNotEmpty())Text(err,color=Amber)
        Note("Used only when battery counters cannot support a capacity estimate.")
        Select("Default reserve",vm.prefs.getInt("reserve",15),listOf(5,10,15,20,25,30),{"$it%"}){vm.update("reserve",it);if(vm.run==null)vm.save(vm.plan.copy(reserve=it))}
        Select("Retention",vm.prefs.getInt("retention",30),listOf(7,30,90),{"$it days"}){vm.update("retention",it)}
        Secondary("Export mission benchmark",vm.forecast!=null){go("Benchmark")}
        TextButton({confirm=true}){Text("Delete local history",color=Coral)}
    }
    CardBox {Label("About BatteryTwin");Text("Predictive Battery Intelligence  ·  v1.0.0")
        Note("Observations, plans and forecasts stay on this device. No account, tracking or internet permission. Monitoring runs while BatteryTwin is visible. CSV export writes only to your chosen destination.") }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Delete local history?")},text={Text("Removes samples, learned calibration, accuracy matches and completed missions. Active restoration records are retained.")},
        confirmButton={TextButton({vm.clear();confirm=false}){Text("Delete history")}},dismissButton={TextButton({confirm=false}){Text("Cancel")}})
}
