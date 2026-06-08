package com.geetha.geetha.services

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalQueryService {

    fun getTime(): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        return fmt.format(Date())
    }

    fun getBattery(context: Context): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    fun getWifiStatus(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi‑Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            else -> "Offline"
        }
    }
    
    fun getDeviceStatus(context: Context): String {
        val battery = getBattery(context)
        val connectivity = getWifiStatus(context)
        val model = android.os.Build.MODEL
        val manufacturer = android.os.Build.MANUFACTURER
        
        // Get storage info
        val stat = android.os.StatFs(context.getExternalFilesDir(null)?.path ?: "/")
        val totalBytes = stat.totalBytes
        val availableBytes = stat.availableBytes
        val usedPercent = ((totalBytes - availableBytes) * 100 / totalBytes).toInt()
        
        return "Device: $manufacturer $model. Battery: $battery percent. Connectivity: $connectivity. Storage: $usedPercent percent used."
    }
}

