package com.geetha.geetha.utils

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Binder
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.geetha.geetha.notification.SettingsNotificationHelper
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.coroutines.resume
import kotlin.coroutines.Continuation

/**
 * Enhanced Permission Helper with settings notification support
 * Static utility methods for permission checking
 */
object PermissionHelperV2 {
    private const val TAG = "PermissionHelperV2"
    const val MIC_PERMISSION_REQUEST_CODE = 1001
    val CRITICAL_PERMISSIONS = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.ACCESS_FINE_LOCATION
    )
    
    /**
     * Check if microphone permission is granted (runtime permission)
     */
    fun isMicrophonePermissionGranted(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * Check if microphone AppOps is allowed (MIUI special handling)
     * MIUI sometimes blocks AppOps even when runtime permission is granted
     * Delegates to AppOpsUtils for consistency
     */
    fun isMicrophoneAppOpsAllowed(context: Context): Boolean {
        return com.geetha.geetha.utils.AppOpsUtils.isMicrophoneAppOpsAllowed(context)
    }
    
    /**
     * Open app settings specifically for microphone permission
     * Delegates to AppOpsUtils for consistency
     */
    fun openAppSettingsForMicrophone(context: Context) {
        com.geetha.geetha.utils.AppOpsUtils.openAppSettingsForMicrophone(context)
    }
    
    /**
     * Comprehensive microphone permission check (OS permission + AppOps)
     * Returns true only if both are allowed
     */
    fun isMicrophoneAllowed(context: Context): Boolean {
        val granted = isMicrophonePermissionGranted(context)
        if (!granted) return false
        // Check AppOps (MIUI/OP blocking)
        if (!isMicrophoneAppOpsAllowed(context)) {
            // Not allowed at AppOps level: inform user and open settings
            openAppSettingsForMicrophone(context)
            return false
        }
        return true
    }
    
    /**
     * Instance-based helper for Activity-specific permission requests
     * Use this when you need to request permissions from an Activity
     */
    class InstanceHelper(private val context: Context) {
        /**
         * Ensure critical permissions are granted
         * Returns true if all granted, false otherwise
         */
        suspend fun ensureCriticalPermissions(activity: ComponentActivity): Boolean {
            val missing = CRITICAL_PERMISSIONS.filter { permission ->
                ContextCompat.checkSelfPermission(context, permission) != 
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            
            if (missing.isEmpty()) {
                Log.d(TAG, "All critical permissions granted")
                return true
            }
            
            Log.d(TAG, "Missing permissions: ${missing.joinToString()}")
            
            return suspendCancellableCoroutine { continuation ->
                val requestLauncher = activity.registerForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val allGranted = results.all { it.value }
                    
                    if (allGranted) {
                        Log.d(TAG, "All permissions granted")
                        continuation.resume(true)
                    } else {
                        // Check if any are permanently denied
                        val permanentlyDenied = missing.filter { permission ->
                            !activity.shouldShowRequestPermissionRationale(permission)
                        }
                        
                        if (permanentlyDenied.isNotEmpty()) {
                            Log.w(TAG, "Some permissions permanently denied: $permanentlyDenied")
                            showSettingsNotification(permanentlyDenied)
                        }
                        
                        continuation.resume(false)
                    }
                }
                
                requestLauncher.launch(missing.toTypedArray())
            }
        }
        
        /**
         * Show settings notification for permanently denied permissions
         */
        private fun showSettingsNotification(permissions: List<String>) {
            val permissionNames = permissions.map { permission ->
                when (permission) {
                    Manifest.permission.CAMERA -> "Camera"
                    Manifest.permission.RECORD_AUDIO -> "Microphone"
                    Manifest.permission.ACCESS_FINE_LOCATION -> "Location"
                    else -> permission
                }
            }.joinToString(", ")
            
            SettingsNotificationHelper.showSettingsNotification(
                context = context,
                title = "Permission Required",
                message = "Geetha needs $permissionNames permission to function. Please enable it in app settings."
            )
        }
        
        // Store continuation for permission result
        @Volatile
        private var micPermissionContinuation: kotlin.coroutines.Continuation<Boolean>? = null
        
        /**
         * Ensure microphone permission is granted
         * Shows TTS prompt and requests permission if needed
         * @return true if permission granted, false otherwise
         */
        suspend fun ensureMicPermission(activity: ComponentActivity): Boolean {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                Log.d(TAG, "Microphone permission already granted")
                return true
            }
            
            Log.d(TAG, "Microphone permission not granted - requesting")
            
            return suspendCancellableCoroutine { continuation ->
                micPermissionContinuation = continuation
                
                // Request permission on main thread
                activity.runOnUiThread {
                    ActivityCompat.requestPermissions(
                        activity,
                        arrayOf(Manifest.permission.RECORD_AUDIO),
                        MIC_PERMISSION_REQUEST_CODE
                    )
                }
                
                // Set timeout - if no response in 10 seconds, assume denied
                CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                    delay(10000)
                    if (micPermissionContinuation == continuation) {
                        Log.w(TAG, "Permission request timeout")
                        micPermissionContinuation = null
                        try {
                            continuation.resume(false)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error resuming timeout continuation: ${e.message}")
                        }
                    }
                }
            }
        }
        
        /**
         * Handle permission result (must be called from Activity.onRequestPermissionsResult)
         */
        fun handlePermissionResult(
            requestCode: Int,
            permissions: Array<out String>,
            grantResults: IntArray
        ) {
            if (requestCode == MIC_PERMISSION_REQUEST_CODE && permissions.isNotEmpty() && grantResults.isNotEmpty()) {
                val continuation = micPermissionContinuation
                micPermissionContinuation = null
                
                if (continuation != null) {
                    try {
                        val isGranted = grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (isGranted) {
                            Log.d(TAG, "Microphone permission granted")
                            continuation.resume(true)
                        } else {
                            Log.w(TAG, "Microphone permission denied")
                            continuation.resume(false)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error resuming continuation: ${e.message}", e)
                    }
                }
            }
        }
        
        /**
         * Open app settings
         */
        fun openAppSettings() {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }
}
