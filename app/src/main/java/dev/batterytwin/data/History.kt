package dev.batterytwin.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dev.batterytwin.domain.*
import kotlin.math.abs

data class Reading(val at:Long,val level:Double?,val temp:Double?,val watts:Double?,val plugged:Int)
data class Audit(val id:Long,val at:Long,val key:String,val old:Int,val target:Int,val status:String,val reason:String)
data class HistoryView(val rows:List<Reading> = emptyList(),val errors:List<Double> = emptyList(),val audits:List<Audit> = emptyList(),val missions:List<String> = emptyList(),val routine:String="Learning charging routine")
class History(ctx:Context): SQLiteOpenHelper(ctx,"batterytwin.db",null,1) {
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE readings(at INTEGER PRIMARY KEY,level REAL,temp REAL,watts REAL,plug INTEGER,volts REAL,current REAL,source TEXT)")
        db.execSQL("CREATE TABLE predictions(target INTEGER PRIMARY KEY,created INTEGER,start REAL,pred REAL,actual REAL,network TEXT,display INTEGER,model INTEGER,uncertainty REAL)")
        db.execSQL("CREATE TABLE audits(id INTEGER PRIMARY KEY,at INTEGER,name TEXT,old INTEGER,target INTEGER,status TEXT,reason TEXT)")
        db.execSQL("CREATE TABLE results(at INTEGER PRIMARY KEY,summary TEXT)")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int) { require(old==new) { "Unsupported history schema" } }
    private fun android.database.Cursor.nullDouble(i:Int)=if(isNull(i)) null else getDouble(i)
    fun log(s:Sample, forecast:Forecast?, previous:Sample?,retention:Int) {
        val db=writableDatabase
        db.beginTransaction()
        try {
            val last=db.rawQuery("SELECT at,plug FROM readings ORDER BY at DESC LIMIT 1",null).use { if(it.moveToFirst()) it.getLong(0) to it.getInt(1) else null }
            val plug=when(s.plugged){true->1;false->0;null->-1}
            if(last==null || s.at-last.first>=60000 || plug!=last.second) {
                db.execSQL("INSERT OR REPLACE INTO readings VALUES(?,?,?,?,?,?,?,?)",
                    arrayOf<Any?>(s.at,s.level,s.temp,s.watts,plug,s.volts,s.current,s.source))
            }
            val continuous=previous!=null && s.at-previous.at in 1..95_000 && s.plugged==false && previous.plugged==false &&
                previous.network==s.network && previous.interactive==s.interactive && s.level!=null
            if(!continuous) db.execSQL("DELETE FROM predictions WHERE actual IS NULL")
            if(continuous) db.execSQL("UPDATE predictions SET actual=? WHERE actual IS NULL AND target BETWEEN ? AND ? AND network=? AND display=?",
                arrayOf<Any?>(s.level,s.at-90000,s.at,s.network,if(s.interactive==true) 1 else 0))
            db.execSQL("DELETE FROM predictions WHERE actual IS NULL AND target<?",arrayOf(s.at-90000))
            if(s.plugged==false && forecast!=null && s.level!=null) {
                db.execSQL("INSERT INTO predictions SELECT ?,?,?,?,?,?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM predictions WHERE created>?)",
                    arrayOf<Any?>(s.at+900000,s.at,s.level,forecast.end,null,s.network,if(s.interactive==true) 1 else 0,1,forecast.high-forecast.low,s.at-900000))
            }
            val cutoff=s.at-retention*86400000L
            for(table in listOf("readings","results")) db.delete(table,"at < ?",arrayOf(cutoff.toString()))
            db.delete("predictions","target < ?",arrayOf(cutoff.toString()))
            db.delete("audits","at < ? AND status NOT IN ('Applied','Pending','Restore blocked')",arrayOf(cutoff.toString()))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun view(since:Long):HistoryView {
        val db=readableDatabase
        val args=arrayOf(since.toString())
        val rows=db.rawQuery("SELECT at,level,temp,watts,plug FROM readings WHERE at>=? ORDER BY at",args).use { c ->
            buildList { while(c.moveToNext()) add(Reading(c.getLong(0),c.nullDouble(1),c.nullDouble(2),c.nullDouble(3),c.getInt(4))) }
        }
        val errors=db.rawQuery("SELECT pred,actual FROM predictions WHERE actual IS NOT NULL AND target>=? ORDER BY target DESC LIMIT 500",args).use { c ->
            buildList { while(c.moveToNext()) add(c.getDouble(0)-c.getDouble(1)) } }
        val results=db.rawQuery("SELECT summary FROM results WHERE at>=? ORDER BY at DESC LIMIT 30",args).use { c-> buildList { while(c.moveToNext()) add(c.getString(0)) } }
        val routine=db.rawQuery("""SELECT strftime('%H', r.at/1000,'unixepoch','localtime'),COUNT(DISTINCT date(r.at/1000,'unixepoch','localtime')) n
            FROM readings r WHERE r.plug=1 AND (SELECT p.plug FROM readings p WHERE p.at<r.at AND p.at>=r.at-95000 ORDER BY p.at DESC LIMIT 1)=0
            GROUP BY 1 HAVING n>=3 ORDER BY n DESC LIMIT 1""",null).use { if(it.moveToFirst()) "Charging often starts around "+it.getString(0)+":00 ("+it.getInt(1)+" observed days)" else "Learning • needs charging starts in the same hour on three days" }
        return HistoryView(rows,errors,audits(false),results,routine)
    }
    fun audit(name:String,old:Int,target:Int,reason:String):Long = writableDatabase.insertOrThrow("audits",null,ContentValues().apply {
        put("at",System.currentTimeMillis());put("name",name);put("old",old);put("target",target);put("status","Pending");put("reason",reason)
    })
    fun status(id:Long,status:String) { writableDatabase.execSQL("UPDATE audits SET status=? WHERE id=?",arrayOf<Any>(status,id)) }
    fun audits(active:Boolean):List<Audit> {
        val condition=if(active) "WHERE status IN ('Pending','Applied','Restore blocked')" else ""
        return readableDatabase.rawQuery("SELECT id,at,name,old,target,status,reason FROM audits $condition ORDER BY id DESC "+if(active) "" else "LIMIT 50",null).use { c->
            buildList { while(c.moveToNext()) add(Audit(c.getLong(0),c.getLong(1),c.getString(2),c.getInt(3),c.getInt(4),c.getString(5),c.getString(6))) }
        }
    }
    fun result(summary:String) { writableDatabase.execSQL("INSERT OR REPLACE INTO results VALUES(?,?)",arrayOf<Any>(System.currentTimeMillis(),summary)) }
    fun clear() { val db=writableDatabase; db.beginTransaction()
        try { for(t in listOf("readings","predictions","results")) db.delete(t,null,null)
            db.delete("audits","status NOT IN ('Applied','Pending','Restore blocked')",null)
            db.setTransactionSuccessful() } finally { db.endTransaction() }
    }
}
