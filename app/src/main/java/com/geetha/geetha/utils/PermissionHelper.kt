package com.geetha.geetha.utils

import android.Manifest
import androidx.appcompat.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.ActivityResultLauncher
import android.util.Log

/**
 * Simple permission helper for microphone permission requests
 * Uses ActivityResultLauncher for modern permission handling
 */
class PermissionHelper(
    private val activity: ComponentActivity,
    private val onGranted: () -> Unit
) {
    private val TAG = "PermissionHelper"
    
    private val requestLauncher: ActivityResultLauncher<String> =
        activity.activityResultRegistry.register(
            "record_permission",
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                Log.d(TAG, "Microphone permission granted")
                onGranted()
            } else {
                Log.w(TAG, "Microphone permission denied")
                AlertDialog.Builder(activity)
                    .setTitle("Microphone permission required")
                    .setMessage("Please allow microphone access so the app can listen. Tap 'Open settings' to enable.")
                    .setPositiveButton("Open settings") { _, _ ->
                        AppOpsUtils.openAppSettings(activity)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

    fun request() {
        Log.d(TAG, "Requesting microphone permission")
        requestLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
}
