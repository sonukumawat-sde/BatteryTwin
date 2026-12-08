package dev.batterytwin.data

import android.content.SharedPreferences
import dev.batterytwin.domain.*
import org.json.JSONArray
import org.json.JSONObject

fun Plan.encode():String = JSONObject().apply {
    put("title",title); put("reserve",reserve); put("until",until)
    put("tasks",JSONArray().apply { tasks.forEach { t -> put(JSONArray(listOf(t.kind.name,t.start,t.minutes,t.priority.name,t.intensity))) } })
    topUp?.let { put("break",JSONArray(listOf(it.start,it.minutes,it.watts))) }
}.toString()
fun decodePlan(raw:String?):Plan? = runCatching {
    val o=JSONObject(requireNotNull(raw)); val a=o.getJSONArray("tasks")
    Plan(o.getString("title"),(0 until a.length()).map { i-> a.getJSONArray(i).let {
        Task(ActivityKind.valueOf(it.getString(0)),it.getInt(1),it.getInt(2),Priority.valueOf(it.getString(3)),it.getDouble(4))
    } },o.getInt("reserve"),o.getInt("until"),o.optJSONArray("break")?.let { Break(it.getInt(0),it.getInt(1),it.getDouble(2)) })
}.getOrNull()

data class Run(val started:Long,val resumed:Long,val elapsedMs:Long,val startLevel:Float,val expected:Float) {
    fun elapsed(now:Long)=elapsedMs+(if(resumed>0) (now-resumed).coerceAtLeast(0) else 0)
    fun save(p:SharedPreferences){ p.edit().putLong("started",started).putLong("resumed",resumed).putLong("elapsed",elapsedMs)
        .putFloat("initial",startLevel).putFloat("expected",expected).apply() }
    companion object {
        fun load(p:SharedPreferences)=p.getLong("started",0).takeIf { it>0 }?.let { Run(it,p.getLong("resumed",0),p.getLong("elapsed",0),p.getFloat("initial",0f),p.getFloat("expected",0f)) }
    }
}
