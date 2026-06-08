package com.geetha.geetha.permission

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat
import android.util.Log
import com.geetha.geetha.utils.AppOpsUtils

/**
 * Unified permission manager for all runtime permissions
 * Handles permission requests, AppOps checks, and user guidance
 */
class PermissionManager(private val activity: Activity) {
    companion object {
        private const val TAG = "PermissionManager"
    }
    
    /**
     * All required permissions for Geetha
     */
    val allRequiredPermissions = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.SEND_SMS,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE
    )
    
    /**
     * Check if all required permissions are granted
     */
    fun areAllPermissionsGranted(): Boolean {
        return allRequiredPermissions.all { permission ->
            ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * Get list of missing permissions
     */
    fun getMissingPermissions(): Array<String> {
        return allRequiredPermissions.filter { permission ->
            ContextCompat.checkSelfPermission(activity, permission) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
    }
    
    /**
     * Check if microphone permission is granted AND AppOps allows it
     */
    fun isMicrophoneFullyAllowed(): Boolean {
        val permissionGranted = ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        
        if (!permissionGranted) {
            Log.d(TAG, "Microphone permission not granted")
            return false
        }
        
        val appOpsAllowed = AppOpsUtils.isMicrophoneAppOpsAllowed(activity)
        Log.d(TAG, "Microphone: permission=$permissionGranted, AppOps=$appOpsAllowed")
        
        return appOpsAllowed
    }
    
    /**
     * Request all missing permissions using ActivityResultLauncher
     */
    fun requestAllPermissions(launcher: ActivityResultLauncher<Array<String>>) {
        val missing = getMissingPermissions()
        if (missing.isNotEmpty()) {
            Log.d(TAG, "Requesting ${missing.size} missing permissions")
            launcher.launch(missing)
        } else {
            Log.d(TAG, "All permissions already granted")
        }
    }
    
    /**
     * Handle permission result and check AppOps for microphone
     */
    fun handlePermissionResult(
        permissions: Map<String, Boolean>,
        onAllGranted: () -> Unit = {},
        onMicrophoneBlocked: () -> Unit = {}
    ) {
        val denied = permissions.filterValues { !it }.keys
        val granted = permissions.filterValues { it }.keys
        
        Log.d(TAG, "Permission results: granted=${granted.size}, denied=${denied.size}")
        
        // Check microphone specifically
        if (permissions.containsKey(Manifest.permission.RECORD_AUDIO)) {
            val micGranted = permissions[Manifest.permission.RECORD_AUDIO] == true
            
            if (micGranted) {
                // Check AppOps after permission is granted
                if (!AppOpsUtils.isMicrophoneAppOpsAllowed(activity)) {
                    Log.w(TAG, "Microphone permission granted but AppOps blocked (MIUI issue)")
                    onMicrophoneBlocked()
                    return
                }
            }
        }
        
        // If all permissions granted, call callback
        if (denied.isEmpty() && areAllPermissionsGranted()) {
            Log.d(TAG, "✅ All permissions granted")
            onAllGranted()
        }
    }
    
    /**
     * Get permission status summary for diagnostics
     */
    fun getPermissionStatusSummary(): String {
        val status = allRequiredPermissions.map { permission ->
            val granted = ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
            val name = permission.substringAfterLast(".")
            "$name: ${if (granted) "✅" else "❌"}"
        }.joinToString("\n")
        
        val micAppOps = if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            "AppOps: ${if (AppOpsUtils.isMicrophoneAppOpsAllowed(activity)) "✅" else "❌"}"
        } else {
            "AppOps: N/A (permission not granted)"
        }
        
        return "Permissions:\n$status\n\n$micAppOps"
    }
}

