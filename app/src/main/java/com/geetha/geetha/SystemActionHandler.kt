package com.geetha.geetha

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log

/**
 * Handles system actions like app launching, Play Store opening
 */
class SystemActionHandler(private val context: Context) {
    companion object {
        private const val TAG = "SystemActionHandler"
        private const val PLAY_STORE_BASE_URL = "https://play.google.com/store/apps/details?id="
    }
    
    /**
     * Open app by package name
     * @return true if app was opened, false if not found
     */
    fun openApp(packageName: String): Boolean {
        return try {
            val pm = context.packageManager
            val launchIntent = pm.getLaunchIntentForPackage(packageName)
            
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                Log.d(TAG, "Opened app: $packageName")
                true
            } else {
                Log.w(TAG, "App not found: $packageName - opening Play Store")
                openPlayStore(packageName)
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error opening app: $packageName", e)
            false
        }
    }
    
    /**
     * Open Play Store for given package name
     */
    fun openPlayStore(packageName: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("$PLAY_STORE_BASE_URL$packageName"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Log.d(TAG, "Opened Play Store for: $packageName")
        } catch (e: Exception) {
            Log.e(TAG, "Error opening Play Store", e)
            // Fallback: open Play Store homepage
            try {
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
            } catch (_: Exception) {
                Log.e(TAG, "Could not open Play Store")
            }
        }
    }
    
    /**
     * Check if app is installed
     */
    fun isAppInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        } catch (e: Exception) {
            Log.w(TAG, "Error checking app installation", e)
            false
        }
    }
    
    /**
     * Find package name by app name (fuzzy match)
     */
    fun findPackageByName(appName: String): String? {
        val pm = context.packageManager
        val apps = pm.getInstalledPackages(PackageManager.GET_META_DATA)
        
        val lowerAppName = appName.lowercase()
        
        // Exact match first
        apps.forEach { pkg ->
            val label = pm.getApplicationLabel(pkg.applicationInfo).toString()
            if (label.lowercase() == lowerAppName) {
                return pkg.packageName
            }
        }
        
        // Partial match
        apps.forEach { pkg ->
            val label = pm.getApplicationLabel(pkg.applicationInfo).toString()
            if (label.lowercase().contains(lowerAppName) || lowerAppName.contains(label.lowercase())) {
                return pkg.packageName
            }
        }
        
        // Common app mappings
        val commonApps = mapOf(
            "youtube" to "com.google.android.youtube",
            "whatsapp" to "com.whatsapp",
            "calculator" to "com.android.calculator2",
            "camera" to "com.android.camera2",
            "gallery" to "com.android.gallery3d",
            "maps" to "com.google.android.apps.maps",
            "chrome" to "com.android.chrome"
        )
        
        return commonApps[lowerAppName]
    }
}

