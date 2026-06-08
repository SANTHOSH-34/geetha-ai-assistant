package com.geetha.geetha.utils

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast

// Alias object for code expecting AppOpUtils (without 's')
object AppOpUtils {
    fun isMicrophoneAllowed(context: Context): Boolean = AppOpsUtils.isMicrophoneAllowed(context)
    fun openAppSettings(context: Context) = AppOpsUtils.openAppSettings(context)
}

object AppOpsUtils {
    /**
     * Returns true if the microphone AppOps is allowed for this package.
     * Uses AppOpsManager.checkOpNoThrow on supported APIs.
     * @deprecated Use isMicrophoneAllowed() instead for consistency
     */
    fun isMicrophoneAppOpsAllowed(context: Context): Boolean {
        return isMicrophoneAllowed(context)
    }
    
    /**
     * Returns true if the microphone AppOps is allowed for this package.
     * Uses AppOpsManager.checkOpNoThrow on supported APIs.
     */
    fun isMicrophoneAllowed(context: Context): Boolean {
        try {
            val appOps = context.getSystemService(AppOpsManager::class.java) ?: run {
                android.util.Log.w("AppOpsUtils", "AppOpsManager service not available")
                // If we can't get AppOpsManager, check permission as fallback
                return context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            
            // OPSTR_RECORD_AUDIO exists from API 23+
            val op = AppOpsManager.OPSTR_RECORD_AUDIO
            val mode = appOps.checkOpNoThrow(op, Process.myUid(), context.packageName)
            
            // Only MODE_ALLOWED (0) means it's actually allowed
            // MODE_IGNORED (1) means the system is ignoring it (blocked)
            // MODE_ERRORED (2) means there was an error (blocked)
            // MODE_DEFAULT (3) means use default policy (may be blocked)
            android.util.Log.d("AppOpsUtils", "AppOps check: mode=$mode (0=ALLOWED, 1=IGNORED, 2=ERRORED, 3=DEFAULT)")
            
            val isAllowed = mode == AppOpsManager.MODE_ALLOWED
            
            // Additional check: if mode is DEFAULT but permission is granted, assume allowed
            // (Some devices return DEFAULT even when it's actually allowed)
            if (!isAllowed && mode == AppOpsManager.MODE_DEFAULT) {
                val permissionGranted = context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                if (permissionGranted) {
                    android.util.Log.d("AppOpsUtils", "Mode is DEFAULT but permission granted - assuming allowed")
                    return true
                }
            }
            
            return isAllowed
        } catch (t: Throwable) {
            android.util.Log.w("AppOpsUtils", "AppOps check failed: ${t.message}", t)
            // Conservative fallback: if we can't check, assume allowed if permission is granted
            val permissionGranted = context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            android.util.Log.d("AppOpsUtils", "Fallback: permissionGranted=$permissionGranted")
            return permissionGranted
        }
    }

    /**
     * Open the app's system settings page (where user can toggle microphone permission/AppOps on MIUI).
     * Provide a Toast explaining what user should do.
     * @deprecated Use openAppSettings() instead for consistency
     */
    fun openAppSettingsForMicrophone(context: Context) {
        openAppSettings(context)
    }
    
    /**
     * Open the app's system settings page (where user can toggle microphone permission/AppOps on MIUI).
     */
    fun openAppSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Toast.makeText(context, "Open Permissions -> Microphone and allow microphone (MIUI: also check App permissions > Permissions > Microphone)", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            android.util.Log.e("AppOpsUtils", "openAppSettings failed", e)
            // Fallback: open general settings
            try {
                val fallback = Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS).apply { 
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) 
                }
                context.startActivity(fallback)
            } catch (e2: Exception) {
                android.util.Log.e("AppOpsUtils", "Fallback openAppSettings also failed", e2)
            }
            Toast.makeText(context, "Please open app settings and allow Microphone permission for this app.", Toast.LENGTH_LONG).show()
        }
    }
}

