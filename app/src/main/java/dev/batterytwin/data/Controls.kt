package dev.batterytwin.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.provider.Settings
import dev.batterytwin.MainActivity
import dev.batterytwin.R

class Controls(private val app:Context,private val prefs:SharedPreferences,private val store:History,private val device:Device) {
    val dim=Settings.System.SCREEN_BRIGHTNESS
    val timeout=Settings.System.SCREEN_OFF_TIMEOUT
    val sampling="BatteryTwin sampling (seconds)"
    fun read(key:String)=if(key==sampling) prefs.getInt("interval",10) else device.setting(key)
    private fun write(key:String,value:Int):Boolean {
        if(key==sampling) return prefs.edit().putInt("interval",value).commit()
        if(!Settings.System.canWrite(app)) return false
        return Settings.System.putInt(app.contentResolver,key,value)
    }
    fun apply(key:String,target:Int,reason:String):String {
        if(key !in listOf(dim,timeout,sampling)) return "Unsupported action"
        if(key==dim && device.setting(Settings.System.SCREEN_BRIGHTNESS_MODE)!=Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            return "Adaptive brightness is active or unavailable. Choose manual brightness in Android first."
        if(key!=sampling && !Settings.System.canWrite(app)) return "Allow system settings access first."
        if(store.audits(true).any { it.key==key }) return "An earlier change is awaiting restoration."
        val old=read(key) ?: return "Current setting unavailable"
        if(old==target) return "Setting already matches"
        if(key==dim && target !in prefs.getInt("floor",80)..old || key==timeout && target !in 15000 until old ||
            key==sampling && target !in 15..90) return "Outside approved limits"
        val id=store.audit(key,old,target,reason)
        val done=runCatching { write(key,target) && read(key)==target }.getOrDefault(false)
        val status=when { done->"Applied"; read(key)==old->"Failed"; else->"Restore blocked" }
        store.status(id,status)
        return "$key • $status"
    }
    fun restore():String {
        val rows=store.audits(true)
        if(rows.isEmpty()) return "No active changes"
        return rows.joinToString("\n") { a->
            val current=read(a.key)
            val status=when {
                current==null -> "Restore blocked"
                current==a.old -> "Restored"
                current!=a.target -> "Manual change preserved"
                a.key==dim && device.setting(Settings.System.SCREEN_BRIGHTNESS_MODE)!=Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL -> "Manual change preserved"
                runCatching { write(a.key,a.old) && read(a.key)==a.old }.getOrDefault(false) -> "Restored"
                else -> "Restore blocked"
            }
            store.status(a.id,status); "${a.key} • $status"
        }
    }
    @Suppress("MissingPermission")
    fun notify(message:String) {
        if(!prefs.getBoolean("alerts",false)) return
        val manager=app.getSystemService(NotificationManager::class.java)
        if(!manager.areNotificationsEnabled()) return
        val now=System.currentTimeMillis()
        if(now-prefs.getLong("lastNotice",0)<900000) return
        manager.createNotificationChannel(NotificationChannel("missions","Mission updates",NotificationManager.IMPORTANCE_DEFAULT))
        val tap=PendingIntent.getActivity(app,0,Intent(app,MainActivity::class.java).putExtra("mission",true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val note=android.app.Notification.Builder(app,"missions").setSmallIcon(R.drawable.ic_cell).setContentTitle("BatteryTwin mission")
            .setContentText(message).setContentIntent(tap).setAutoCancel(true).build()
        if(runCatching { manager.notify(21,note) }.isSuccess) prefs.edit().putLong("lastNotice",now).apply()
    }
}
