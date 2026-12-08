package dev.batterytwin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import dev.batterytwin.*
import dev.batterytwin.domain.*
import java.text.DateFormat
import java.util.Date

fun clock(at:Long)=DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at))
@Composable fun Dashboard(vm:TwinState,go:(String)->Unit) {
    val s=vm.sample
    Heading("Energy Command Center")
    CardBox {
        Label(if(s==null) "Awaiting device" else "Live device  /  "+clock(s.at))
        Text(s?.level?.let { it.fmt(0)+"%" } ?: "Unavailable",style=MaterialTheme.typography.displayLarge,fontWeight=FontWeight.Bold,letterSpacing=(-3).sp)
        ChargeBar(s?.level)
        Text(listOfNotNull(s?.state,s?.source).joinToString("  ·  ").ifBlank { "Reading battery status" })
        val rate=vm.cal.smoothW ?: s?.watts
        val runtime=vm.pack?.let { p->rate?.takeIf { it>0 && s?.plugged==false }?.let { p.remainingWh/it } }
        Metric("Estimated runtime",runtime?.let { it.fmt()+" h" } ?: "Learning / on power")
        Metric("Estimated net discharge",s?.watts?.let { it.fmt(2)+" W" } ?: "Unavailable")
    }
    CardBox { Label("Battery conditions")
        Metric("Temperature",s?.temp?.let { it.fmt()+" °C" } ?: "Unavailable")
        Metric("Voltage",s?.volts?.let { it.fmt(2)+" V" } ?: "Unavailable")
        Metric("Current",s?.current?.let { it.fmt(0)+" mA" } ?: "Unavailable")
        Chart(listOf(Trace(vm.history.rows.takeLast(90).mapNotNull { r->r.level?.let { r.at.toDouble() to it } },Mint)),"Recent charge · 0–100%",maxGap=95000.0) }
    CardBox { Label(if(vm.run==null) "Mission outlook" else "Active mission");Text(if(vm.plan.tasks.isEmpty()) "What does your battery need to last through?" else vm.plan.title)
        Note(vm.forecast?.let { "${it.risk} • estimated ${it.end.fmt(0)}% at completion" } ?: "Plan your activities to check your energy reserve.")
        Action(if(vm.plan.tasks.isEmpty()) "Create a mission" else "Open mission"){go("Mission")}
        Secondary("Open digital twin"){go("Twin")}
        TextButton({go("Optimize")}){Text("Review optimization")}
    }
}
@Composable fun Twin(vm:TwinState) {
    val s=vm.sample;val cell=vm.pack
    Heading("Battery Digital Twin")
    CardBox { Label("Energy state");ChargeBar(s?.level);Metric("Available energy",cell?.let { it.remainingWh.fmt(2)+" Wh" } ?: "Unavailable")
        Note(cell?.origin ?: "Waiting for Android battery level")
        Metric("Smoothed discharge",vm.cal.smoothW?.let { it.fmt(2)+" W" } ?: "Learning")
        Metric("Model fit","${vm.cal.count} intervals × ${vm.cal.factor.fmt(2)}")
    }
    var horizon by rememberSaveable { mutableIntStateOf(60) }
    var kind by rememberSaveable { mutableStateOf(ActivityKind.Reading) }
    CardBox { Label("Forecast");Select("Horizon",horizon,listOf(60,180,360,720),{ "${it/60} h" }){horizon=it}
        Select("Future activity",kind,ActivityKind.entries,{it.title}){kind=it}
        if(cell!=null){ val task=Task(kind,0,horizon)
            val f=Engine.predict(cell,Plan("Forecast",listOf(task)),vm.context,vm.cal,vm.mae)
            Chart(listOf(Trace(f.points.map { it.minute.toDouble() to it.level },Mint)),"Projected charge · now to ${horizon/60} h · 0–100%")
            Metric("Expected end",f.end.fmt()+"%");Metric("Modeled range","${f.low.fmt(0)}–${f.high.fmt(0)}%")
            Metric("First depletion",f.depletion?.let { "$it min" } ?: "Beyond horizon")
            val labels=listOf("Base","Display","CPU","GPU","Network","Sensors")
            val parts=components(listOf(task),vm.context)
            Note("Estimated component demand • engineering model")
            parts.forEachIndexed { i,v->Metric(labels[i],(v*vm.cal.factor).fmt(2)+" W") }
        } }
    if(s!=null) CardBox { Label("Android observations")
        listOf("Battery condition" to s.health,"Power saver" to s.saver.toString(),"Thermal severity" to s.thermal,
            "Interactive display" to s.interactive.toString(),"Brightness setting" to (s.brightness?.let { "$it / 255" } ?: "Unavailable"),
            "Transport" to s.network,"Wi-Fi signal" to s.signal,"Average current" to (s.avgCurrent?.let { it.fmt()+" mA" } ?: "Unavailable"),
            "Charge counter" to (s.charge?.let { it.fmt()+" mAh" } ?: "Unavailable"),"Energy counter" to (s.energy?.let { it.fmt(2)+" Wh" } ?: "Unavailable")
        ).forEach { Metric(it.first,it.second) }
        Note("BatteryManager, power, connectivity and system settings • sampled ${clock(s.at)} while ${s.state.lowercase()}.")
    }
}
