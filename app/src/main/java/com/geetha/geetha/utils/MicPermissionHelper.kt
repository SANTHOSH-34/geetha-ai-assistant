package com.geetha.geetha.utils

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import android.Manifest

/**
 * AppOps-aware microphone permission helper
 * Handles MIUI and other OEM-specific permission quirks
 */
object MicPermissionHelper {
    private const val TAG = "MicPermissionHelper"
    
    /**
     * Check if microphone runtime permission is granted
     */
    fun isMicrophonePermissionGranted(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * Check if microphone AppOps is allowed (MIUI special handling)
     * MIUI sometimes blocks AppOps even when runtime permission is granted
     * Delegates to AppOpsUtils for consistency
     */
    fun isMicrophoneAppOpsAllowed(context: Context): Boolean {
        return AppOpsUtils.isMicrophoneAppOpsAllowed(context)
    }
    
    /**
     * Open app settings specifically for microphone permission
     * Delegates to AppOpsUtils for consistency
     */
    fun openAppSettingsForMicrophone(context: Context) {
        AppOpsUtils.openAppSettingsForMicrophone(context)
    }
    
    /**
     * Check if background recording permission is required (Android 13+)
     */
    fun isBackgroundRecordPermissionRequired(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }
    
    /**
     * Check if device is MIUI (Xiaomi)
     */
    fun isMIUI(): Boolean {
        return try {
            Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) ||
            Build.MANUFACTURER.equals("Redmi", ignoreCase = true) ||
            Build.MANUFACTURER.equals("POCO", ignoreCase = true)
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * Get MIUI-specific permission instructions
     */
    fun getMIUIPermissionInstructions(): String {
        return """
            To enable microphone on MIUI:
            1. Open Settings → Apps → Geetha
            2. Tap Permissions → Microphone → Allow
            3. Go back and tap Autostart → Enable
            4. Return to Geetha and try again
        """.trimIndent()
    }
}

