package dev.batterytwin.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import dev.batterytwin.domain.Sample
import dev.batterytwin.domain.Units

class Device(private val app: Context) {
    private val battery=app.getSystemService(BatteryManager::class.java)
    private val power=app.getSystemService(PowerManager::class.java)
    private val connectivity=app.getSystemService(ConnectivityManager::class.java)
    private fun property(id:Int)=runCatching { battery.getIntProperty(id) }.getOrNull()
    fun setting(name:String)=runCatching { Settings.System.getInt(app.contentResolver,name) }.getOrNull()
    fun read(): Sample {
        val intent=runCatching { app.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        fun extra(key:String)=intent?.takeIf { it.hasExtra(key) }?.getIntExtra(key,Int.MIN_VALUE)?.takeUnless { it==Int.MIN_VALUE }
        val level=extra(BatteryManager.EXTRA_LEVEL)
        val scale=extra(BatteryManager.EXTRA_SCALE)
        val percent=if(level!=null && scale!=null && scale>0 && level in 0..scale) 100.0*level/scale else
            property(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }?.toDouble()
        val plug=extra(BatteryManager.EXTRA_PLUGGED)
        val net=runCatching { connectivity.getNetworkCapabilities(connectivity.activeNetwork) }.getOrNull()
        val transport=when {
            net==null -> "Offline"
            net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            net.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            net.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            net.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }
        val signal=if (Build.VERSION.SDK_INT>=29) (net?.transportInfo as? WifiInfo)?.rssi?.takeIf { it in -126..0 } else null
        val status=when(extra(BatteryManager.EXTRA_STATUS)) {
            BatteryManager.BATTERY_STATUS_FULL -> "Full"; BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"; BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unavailable"
        }
        val thermal=if (Build.VERSION.SDK_INT>=29) runCatching { listOf("None","Light","Moderate","Severe","Critical","Emergency","Shutdown").getOrNull(power.currentThermalStatus) }.getOrNull() else null
        return Sample(System.currentTimeMillis(),percent,plug?.let { it!=0 },status,
            when(plug) { 0->"Unplugged";1->"AC";2->"USB";4->"Wireless";8->"Dock";null->"Unavailable";else->"Other source" },
            Units.voltage(extra(BatteryManager.EXTRA_VOLTAGE)),Units.temperature(extra(BatteryManager.EXTRA_TEMPERATURE)),
            Units.current(property(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)),Units.current(property(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)),
            Units.charge(property(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)),
            Units.energy(runCatching { battery.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER) }.getOrNull()),
            when(extra(BatteryManager.EXTRA_HEALTH)) { 2->"Good";3->"Overheat";4->"Dead";5->"Overvoltage";6->"Failure";7->"Cold";else->"Unavailable" },
            power.isPowerSaveMode,thermal ?: "Unavailable",power.isInteractive,setting(Settings.System.SCREEN_BRIGHTNESS)?.takeIf { it in 0..255 },
            transport,signal?.let { "$it dBm" } ?: "Unavailable")
    }
    @Suppress("DEPRECATION")
    fun usageAllowed():Boolean = runCatching {
        app.getSystemService(AppOpsManager::class.java).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,Process.myUid(),app.packageName)==AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
    fun usage(since:Long):List<Pair<String,Long>> {
        if(!usageAllowed()) return emptyList()
        return runCatching {
            app.getSystemService(UsageStatsManager::class.java).queryAndAggregateUsageStats(since,System.currentTimeMillis())
                .values.filter { it.totalTimeInForeground>0 }.sortedByDescending { it.totalTimeInForeground }.take(5)
                .map { it.packageName to it.totalTimeInForeground/60000 }
        }.getOrDefault(emptyList())
    }
}
