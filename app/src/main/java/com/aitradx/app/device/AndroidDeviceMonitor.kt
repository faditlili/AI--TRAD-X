package com.aitradx.app.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.app.ActivityManager
import com.aitradx.device.DeviceSnapshot
import com.aitradx.device.NetworkTransport

/** Read-only snapshot of OS telemetry. It never changes device settings or starts background work. */
class AndroidDeviceMonitor(context: Context) {
    private val appContext = context.applicationContext

    fun capture(nowMillis: Long = System.currentTimeMillis()): DeviceSnapshot {
        val activityManager = appContext.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        val batteryManager = appContext.getSystemService(BatteryManager::class.java)
        val connectivity = appContext.getSystemService(ConnectivityManager::class.java)

        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val batteryPercent = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            .takeIf { it in 0..100 }

        val network = connectivity.activeNetwork
        val capabilities = network?.let(connectivity::getNetworkCapabilities)
        val transports = buildSet {
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) add(NetworkTransport.WIFI)
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) add(NetworkTransport.CELLULAR)
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true) add(NetworkTransport.ETHERNET)
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) add(NetworkTransport.VPN)
            if (isEmpty() && capabilities != null) add(NetworkTransport.OTHER)
        }
        val validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) powerManager.currentThermalStatus else null

        return DeviceSnapshot(
            capturedAt = nowMillis,
            availableMemoryBytes = memory.availMem,
            totalMemoryBytes = memory.totalMem,
            thermalStatus = thermal,
            batteryPercent = batteryPercent,
            isCharging = charging,
            networkTransport = transports,
            validatedInternet = validated
        )
    }
}
