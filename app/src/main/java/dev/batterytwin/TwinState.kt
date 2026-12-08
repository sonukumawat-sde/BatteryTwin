package dev.batterytwin

import android.app.Application
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import dev.batterytwin.data.*
import dev.batterytwin.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.*

fun Double?.fmt(digits:Int=1):String = this?.let { String.format(Locale.US,"%."+digits+"f",it) } ?: "Unavailable"

class TwinState(app:Application): AndroidViewModel(app) {
    var revision by mutableIntStateOf(0); private set
    private val storage=app.getSharedPreferences("twin",0)
    val prefs:android.content.SharedPreferences get() {
        revision
        return storage
    }
    val device=Device(app)
    private val db=History(app)
    val controls=Controls(app,prefs,db,device)
    var sample by mutableStateOf<Sample?>(null); private set
    var plan by mutableStateOf(decodePlan(prefs.getString("plan",null)) ?: Plan("My mission",emptyList(),prefs.getInt("reserve",15))); private set
    var run by mutableStateOf(Run.load(prefs)); private set
    var cal by mutableStateOf(Calibration(prefs.getFloat("factor",1f).toDouble(),prefs.getInt("count",0),prefs.getFloat("smooth",-1f).takeIf { it>=0 }?.toDouble())); private set
    var history by mutableStateOf(HistoryView()); private set
    var usage by mutableStateOf(emptyList<Pair<String,Long>>()); private set
    var days by mutableIntStateOf(1)
    var notice by mutableStateOf("")
    var settingsAllowed by mutableStateOf(false); private set
    var usageAllowed by mutableStateOf(false); private set
    private var lastRefresh=0L
    private var lastSave=0L
    private var risky=0
    private var previous:Sample?=null
    val elapsed get() = (run?.elapsed(sample?.at?.coerceAtLeast(System.currentTimeMillis()) ?: System.currentTimeMillis()) ?: 0L)/60000L
    val remaining get() = if(run!=null) plan.remaining(elapsed.coerceIn(0,1440).toInt()) else plan
    val pack get()=sample?.let { cell(it,prefs.getInt("capacity",0).takeIf { c->c>0 }) }
    val context get()=sample?.let(::contextFor) ?: Context()
    val mae get()=meanAbsoluteError(history.errors)
    val mode get()=Mode.valueOf(prefs.getString("mode",Mode.Balanced.name) ?: Mode.Balanced.name)
    val floor get()=prefs.getInt("floor",80)
    val forecast get()=pack?.takeIf { plan.tasks.isNotEmpty() }?.let { Engine.predict(it,remaining,context,cal,mae) }
    val options get()=pack?.takeIf { plan.tasks.isNotEmpty() && sample?.brightness!=null }?.let { candidates(it,remaining,context,cal,floor,mode,mae) }.orEmpty()
    fun update(key:String,value:Any) {
        val e=prefs.edit()
        when(value) { is Int->e.putInt(key,value);is String->e.putString(key,value);is Boolean->e.putBoolean(key,value);else->error("Invalid preference") }
        e.apply();revision++
        if(key=="auto" && value==false) risky=0
    }
    fun save(p:Plan) { prefs.edit().putString("plan",p.encode()).apply();plan=p }
    fun start() {
        val s=sample ?: return
        val f=forecast ?: return
        if(run!=null || plan.tasks.isEmpty() || s.level==null) return
        val now=System.currentTimeMillis()
        run=Run(now,now,0,s.level.toFloat(),f.end.toFloat()).also { it.save(prefs) }
        risky=0; notice="Mission started"
    }
    fun pauseResume() {
        val r=run ?: return
        val now=System.currentTimeMillis()
        run=r.copy(resumed=if(r.resumed==0L) now else 0,elapsedMs=r.elapsed(now)).also { it.save(prefs) }
        risky=0
    }
    fun finish() {
        val r=run ?: return
        val summary="${plan.title} • ${r.elapsed(System.currentTimeMillis())/60000} min • ${r.startLevel.toDouble().fmt(0)}% → ${sample?.level.fmt(0)}% • initial end estimate ${r.expected.toDouble().fmt(0)}%"
        db.result(summary)
        if(flag("restore",true)) notice=controls.restore()
        prefs.edit().remove("started").apply();run=null;risky=0;lastRefresh=0
        controls.notify("Mission finished. Review the observed result in Insights.")
        notice=summary
    }
    fun flag(key:String,default:Boolean=false)=prefs.getBoolean(key,default)
    fun refreshPermissions(){
        settingsAllowed=Settings.System.canWrite(getApplication<Application>())
        usageAllowed=device.usageAllowed();lastRefresh=0
    }
    fun suspendMonitoring(){ previous=null;risky=0 }
    suspend fun tick(){
        val s=withContext(Dispatchers.IO) { device.read() }
        val prior=previous
        previous=s; sample=s
        val current=remaining
        val active=if(run?.resumed?.let { it>0 }==true) current.tasks.filter { it.start==0 } else emptyList()
        val assumed=active.ifEmpty { listOf(Task(if(s.interactive==true) ActivityKind.Reading else ActivityKind.Idle,0,1)) }
        cal=cal.observe(prior,s,components(assumed,contextFor(s)).sum())
        val forecast15=pack?.let { pack ->
            val forecastPlan=Plan("Stationary context",assumed.map { it.copy(start=0,minutes=15) })
            Engine.predict(pack,forecastPlan,contextFor(s),cal,mae)
        }
        val retention=prefs.getInt("retention",30)
        withContext(Dispatchers.IO) { db.log(s,forecast15,prior,retention) }
        if(s.at-lastSave>=60000) {
            prefs.edit().putFloat("factor",cal.factor.toFloat()).putInt("count",cal.count)
                .putFloat("smooth",cal.smoothW?.toFloat() ?: -1f).apply(); lastSave=s.at
        }
        if(s.at-lastRefresh>=60000) refreshHistory()
        if(run?.resumed?.let { it>0 }==true) {
            if(elapsed>=plan.horizon) { finish(); return }
            val f=forecast ?: return
            risky=if(f.risk!="Mission feasible") risky+1 else 0
            if(risky>=2) {
                controls.notify("${plan.title}: ${f.risk}. Review the remaining workload.")
                if(flag("auto") && s.at-prefs.getLong("lastAction",0)>300000) {
                    if(flag("allowDim") && settingsAllowed && options.firstOrNull()?.let { it.saved>=.02 }==true) applyDim()
                    if(flag("allowSampling") && prefs.getInt("interval",10)<30) action(controls.sampling,30)
                    if(flag("allowTimeout") && settingsAllowed && remaining.tasks.none { it.priority==Priority.Essential } &&
                        (device.setting(controls.timeout) ?: 0)>30000) action(controls.timeout,30000)
                    prefs.edit().putLong("lastAction",s.at).apply()
                }
            }
        }
    }
    suspend fun refreshHistory(){
        val since=System.currentTimeMillis()-days*86400000L
        val pair=withContext(Dispatchers.IO){ db.view(since) to device.usage(since) }
        history=pair.first;usage=pair.second;lastRefresh=System.currentTimeMillis()
    }
    fun applyDim() {
        if(!flag("allowDim")) { notice="Enable brightness changes in Settings first.";return }
        val option=options.firstOrNull() ?: return
        action(controls.dim,option.target)
    }
    fun action(key:String,target:Int) {
        notice=controls.apply(key,target,"${plan.title} • ${run?.started ?: "manual"} • ${if(key==controls.dim) (options.firstOrNull()?.saved).fmt(3)+" Wh projected" else "unquantified"}")
        lastRefresh=0;revision++
    }
    fun restore() { notice=controls.restore();lastRefresh=0;revision++ }
    fun clear() {
        db.clear(); cal=Calibration(); previous=null;history=HistoryView();usage=emptyList()
        prefs.edit().remove("count").remove("smooth").remove("factor").apply()
        lastRefresh=0;notice="Local history cleared. Any outstanding restoration record is retained."
    }
    override fun onCleared(){ db.close() }
}
