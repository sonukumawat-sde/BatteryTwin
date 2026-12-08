package dev.batterytwin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import dev.batterytwin.*
import dev.batterytwin.domain.*
import kotlin.math.roundToInt

@Composable private fun Field(label:String,value:String,number:Boolean=false,edit:(String)->Unit) {
    OutlinedTextField(value,edit,Modifier.fillMaxWidth(),label={Text(label)},singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=if(number) KeyboardType.Number else KeyboardType.Text))
}
@Composable private fun Editor(title:String,close:()->Unit,commit:()->Unit,body:@Composable ColumnScope.()->Unit){
    AlertDialog(onDismissRequest=close,title={Text(title)},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp),content=body)},
        confirmButton={TextButton(commit){Text("Save")}},dismissButton={TextButton(close){Text("Cancel")}})
}
@Composable fun Mission(vm:TwinState,go:(String)->Unit){
    val plan=vm.plan;val r=vm.run
    var edit by rememberSaveable { mutableIntStateOf(-2) }
    var config by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    Heading("Mission planner")
    if(r!=null) CardBox { Label(if(r.resumed==0L) "Paused mission" else "Active mission");Text(plan.title)
        Metric("Elapsed / planned","${vm.elapsed} / ${plan.horizon} min")
        Metric("Observed charge","${r.startLevel.toDouble().fmt(0)}% → ${vm.sample?.level.fmt(0)}%")
        Metric("Live projected end",vm.forecast?.let { it.end.fmt()+"%" } ?: "Unavailable")
        Metric("Change from initial forecast",vm.forecast?.let { (it.end-r.expected).fmt()+" pp" } ?: "Unavailable")
        val active=plan.tasks.filter { vm.elapsed>=it.start && vm.elapsed<it.end }.joinToString { it.kind.title }
        Note("Current workload • "+active.ifEmpty { "Between tasks" })
        Secondary(if(r.resumed==0L) "Resume mission" else "Pause mission"){vm.pauseResume()}
        Action("Finish mission"){vm.finish()}
    }
    if(r==null) CardBox { Label("Natural language planner")
        OutlinedTextField(input,{input=it.take(1000);error=""},Modifier.fillMaxWidth(),label={Text("Describe your activities")},placeholder={Text("Navigation for 45 min then music for 20 min")})
        Note("Use ‘then’ for sequence or ‘while’ for overlap. Review the tasks before starting.")
        Secondary("Parse activities",input.isNotBlank()){ runCatching { Planner.parse(input) }.onSuccess { vm.save(plan.copy(tasks=it));input="";error="" }
            .onFailure { error=it.message ?: "Check the activity and duration." } }
        if(error.isNotBlank()) Text(error,color=Amber)
    }
    CardBox { Label("Mission schedule");Text(plan.title,style=MaterialTheme.typography.titleLarge)
        Metric("Reserve / horizon","${plan.reserve}% / ${plan.horizon} min")
        plan.topUp?.let { Note("Charging from minute ${it.start} for ${it.minutes} min at ${it.watts.fmt()} W net input.") }
        Secondary("Mission settings"){config=true}
        if(plan.tasks.isEmpty()) Note("Add the first activity or parse a description above.")
        plan.tasks.forEachIndexed { i,t->
            HorizontalDivider(color=Line);Text(t.kind.title);Note("Minute ${t.start}–${t.end}  ·  ${t.priority}  ·  ${t.intensity.fmt(2)}×")
            if(r==null || t.end>vm.elapsed) Row { TextButton({edit=i}){Text("Edit")};TextButton({vm.save(plan.copy(tasks=plan.tasks.filterIndexed { index,_->index!=i }))},enabled=r==null || plan.tasks.size>1){Text("Remove")} }
        }
        Secondary("Add activity",plan.tasks.size<64){edit=-1}
    }
    vm.forecast?.let { f-> CardBox { Label("Feasibility");Text(f.risk,style=MaterialTheme.typography.headlineSmall)
        Metric("Readiness index","${f.score} / 100");Metric("Required energy",f.requiredWh.fmt(2)+" Wh")
        Metric("Projected end",f.end.fmt()+"%");Metric("Modeled range","${f.low.fmt(0)}–${f.high.fmt(0)}%")
        Note("Conservative reserve margin ${f.margin.fmt()} percentage points. Readiness measures budget coverage.")
        Secondary("Open what-if simulator"){go("Simulator")}
        if(r==null) Action("Start mission"){vm.start()}
    } }
    if(edit != -2){
        val initial=plan.tasks.getOrNull(edit)
        var kind by rememberSaveable(edit){mutableStateOf(initial?.kind ?: ActivityKind.Navigation)}
        var start by rememberSaveable(edit){mutableStateOf((initial?.start ?: (plan.tasks.maxOfOrNull { it.end } ?: 0)).toString())}
        var minutes by rememberSaveable(edit){mutableStateOf(initial?.minutes?.toString() ?: "")}
        var priority by rememberSaveable(edit){mutableStateOf(initial?.priority ?: Priority.Important)}
        var load by rememberSaveable(edit){mutableFloatStateOf(initial?.intensity?.toFloat() ?: 1f)}
        var invalid by rememberSaveable(edit){mutableStateOf("")}
        Editor(if(edit<0) "Add activity" else "Edit activity",{edit=-2},{
            val t=runCatching { Task(kind,start.toInt(),minutes.toInt(),priority,load.toDouble()) }.getOrNull()
            if(t==null || r!=null && t.end<=vm.elapsed) invalid="Enter a valid start and duration within 24 hours, ending after the current mission time."
            else {vm.save(plan.copy(tasks=plan.tasks.toMutableList().apply { if(edit<0) add(t) else set(edit,t) }));edit=-2}
        }){
            Select("Activity",kind,ActivityKind.entries,{it.title}){kind=it}
            Field("Start offset (min)",start,true){start=it};Field("Duration (min)",minutes,true){minutes=it}
            Note("Use the same start offset for concurrent activities.")
            Select("Priority",priority,Priority.entries){priority=it}
            Dial("Intensity",load,.25f..2f,load.toDouble().fmt(2)+"×"){load=it}
            if(invalid.isNotEmpty()) Text(invalid,color=Amber)
        }
    }
    if(config){
        var title by rememberSaveable {mutableStateOf(plan.title)}
        var reserve by rememberSaveable {mutableStateOf(plan.reserve.toString())}
        var until by rememberSaveable {mutableStateOf(plan.until.toString())}
        var charge by rememberSaveable {mutableStateOf(plan.topUp!=null)}
        var offset by rememberSaveable {mutableStateOf(plan.topUp?.start?.toString() ?: "")}
        var length by rememberSaveable {mutableStateOf(plan.topUp?.minutes?.toString() ?: "")}
        var watts by rememberSaveable {mutableStateOf(plan.topUp?.watts?.toString() ?: "")}
        var message by rememberSaveable {mutableStateOf("")}
        Editor("Mission settings",{config=false},{
            runCatching { plan.copy(title=title.trim(),reserve=reserve.toInt(),until=until.toInt(),topUp=if(charge) Break(offset.toInt(),length.toInt(),watts.toDouble()) else null) }
                .onSuccess {vm.save(it);config=false}.onFailure {message="Check the title, reserve (0–90%), and times (0–1440 min). Charging needs a positive duration and power."}
        }){
            Field("Mission title",title){title=it.take(100)};Field("Minimum reserve (%)",reserve,true){reserve=it}
            Field("Minutes until next charger",until,true){until=it};Note("0 ends the forecast after the last task. The plan starts when you tap Start mission.")
            Toggle("Include a charging break",charge){charge=it}
            if(charge){Field("Break start (min)",offset,true){offset=it};Field("Charge duration (min)",length,true){length=it};Field("Assumed input power (W)",watts){watts=it}}
            if(message.isNotBlank())Text(message,color=Amber)
        }
    }
}
@Composable fun Simulator(vm:TwinState) {
    Heading("What-if simulator");Note("Hypothetical workload starting at the latest observed charge. Controls affect this forecast only.")
    val cell=vm.pack ?: return
    val plan=vm.remaining
    if(plan.tasks.isEmpty()){Note("Add a mission activity first.");return}
    var brightness by rememberSaveable { mutableFloatStateOf(vm.context.brightness.toFloat()) }
    var compute by rememberSaveable { mutableFloatStateOf(1f) };var network by rememberSaveable {mutableFloatStateOf(vm.context.network.toFloat())}
    var sensors by rememberSaveable {mutableFloatStateOf(1f)};var duration by rememberSaveable {mutableFloatStateOf(1f)}
    var reserve by rememberSaveable {mutableFloatStateOf(plan.reserve.toFloat())}
    var charge by rememberSaveable {mutableStateOf(plan.topUp!=null)}
    var chargeAt by rememberSaveable {mutableFloatStateOf((plan.topUp?.start ?: plan.horizon/2).toFloat())}
    var chargeMin by rememberSaveable {mutableFloatStateOf((plan.topUp?.minutes ?: 15).toFloat())}
    var chargeW by rememberSaveable {mutableFloatStateOf((plan.topUp?.watts ?: 5.0).toFloat())}
    val changed=plan.copy(tasks=plan.tasks.map { it.copy(minutes=(it.minutes*duration).roundToInt().coerceIn(1,1440-it.start)) },
        reserve=reserve.roundToInt(),topUp=if(charge) {
            val offset=chargeAt.roundToInt().coerceIn(0,1439)
            Break(offset,chargeMin.roundToInt().coerceIn(1,1440-offset),chargeW.toDouble().coerceIn(.1,100.0))
        } else null)
    val c=Context(brightness.toDouble(),compute.toDouble(),network.toDouble(),sensors.toDouble())
    val f=Engine.predict(cell,changed,c,vm.cal,vm.mae);val base=Engine.predict(cell,plan,vm.context,vm.cal,vm.mae)
    CardBox { Label("Scenario comparison");Chart(listOf(Trace(base.points.map {it.minute.toDouble() to it.level},Amber),Trace(f.points.map {it.minute.toDouble() to it.level},Mint)),"Amber baseline · green scenario · charge 0–100%")
        Metric("Baseline → scenario","${base.end.fmt()}% → ${f.end.fmt()}%");Metric("Demand",f.requiredWh.fmt(2)+" Wh");Text(f.risk) }
    CardBox { Label("Future assumptions")
        Dial("Durations at fixed offsets",duration,.25f..2f,duration.toDouble().fmt(2)+"×"){duration=it}
        Dial("Brightness",brightness,0f..1f,"${(brightness*100).roundToInt()}%"){brightness=it}
        Dial("CPU / GPU demand",compute,.25f..2f,compute.toDouble().fmt(2)+"×"){compute=it}
        Dial("Radio demand",network,.25f..2f,network.toDouble().fmt(2)+"×"){network=it}
        Dial("Sensor demand",sensors,.25f..2f,sensors.toDouble().fmt(2)+"×"){sensors=it}
        Dial("Reserve",reserve,0f..90f,"${reserve.roundToInt()}%"){reserve=it}
        Toggle("Model a charging break",charge){charge=it}
        if(charge){Dial("Start minute",chargeAt,0f..maxOf(1,plan.horizon.coerceAtMost(1439)).toFloat(),chargeAt.roundToInt().toString()){chargeAt=it}
            Dial("Charge duration",chargeMin,1f..120f,"${chargeMin.roundToInt()} min"){chargeMin=it}
            Dial("Input power",chargeW,.1f..100f,chargeW.toDouble().fmt()+" W"){chargeW=it}}
    }
}
