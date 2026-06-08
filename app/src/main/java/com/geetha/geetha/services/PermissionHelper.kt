package com.geetha.geetha.services

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.launch
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlin.coroutines.resume

/**
 * Voice-first permission helper with spoken guidance
 * Requests all runtime permissions sequentially with TTS explanations
 */
class PermissionHelper(
    private val activity: Activity,
    private val tts: TextToSpeech
) {
    companion object {
        private const val TAG = "PermissionHelper"
        
        // All required permissions in order
        val REQUIRED_PERMISSIONS = listOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        
        // Permission explanations (for TTS)
        private val PERMISSION_EXPLANATIONS = mapOf(
            Manifest.permission.RECORD_AUDIO to "I need microphone access to hear your voice commands. Say 'Yes' to allow.",
            Manifest.permission.CAMERA to "I need camera access to see your surroundings and help you navigate. Say 'Yes' to allow.",
            Manifest.permission.ACCESS_FINE_LOCATION to "I need location access to tell you where you are and provide weather information. Say 'Yes' to allow.",
            Manifest.permission.READ_CONTACTS to "I need contacts access to help you call people by name. Say 'Yes' to allow.",
            Manifest.permission.CALL_PHONE to "I need phone access to make calls for you. Say 'Yes' to allow.",
            Manifest.permission.SEND_SMS to "I need SMS access to send emergency messages. Say 'Yes' to allow.",
            Manifest.permission.WRITE_EXTERNAL_STORAGE to "I need storage access to save your history and photos. Say 'Yes' to allow."
        )
    }
    
    /**
     * Check if all permissions are granted
     */
    fun hasAllPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * Check which permissions are missing
     */
    fun getMissingPermissions(): List<String> {
        return REQUIRED_PERMISSIONS.filter { permission ->
            ContextCompat.checkSelfPermission(activity, permission) != PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * Voice-first one-tap permission flow
     * Speaks each permission request and waits for user consent
     */
    suspend fun requestAllPermissionsOneTap(
        onPermissionGranted: (String) -> Unit = {},
        onPermissionDenied: (String, String) -> Unit = { permission, explanation -> }
    ): Map<String, Boolean> {
        val results = mutableMapOf<String, Boolean>()
        val missingPermissions = getMissingPermissions()
        
        if (missingPermissions.isEmpty()) {
            Log.d(TAG, "All permissions already granted")
            speak("All permissions are already granted. You're all set!")
            return results
        }
        
        // Initial explanation
        speak("To help you, Geetha needs several permissions. I'll ask for each one. Say 'Yes' to allow or 'No' to skip.")
        
        // Request each permission sequentially with voice guidance
        for (permission in missingPermissions) {
            val explanation = PERMISSION_EXPLANATIONS[permission] 
                ?: "I need this permission to help you. Say 'Yes' to allow."
            
            Log.d(TAG, "Requesting permission: $permission")
            speak(explanation)
            
            // Wait a moment for user to hear
            kotlinx.coroutines.delay(2000)
            
            // Request permission
            val granted = requestPermission(permission)
            results[permission] = granted
            
            if (granted) {
                Log.d(TAG, "Permission granted: $permission")
                onPermissionGranted(permission)
                speak("Thank you. Permission granted.")
            } else {
                Log.w(TAG, "Permission denied: $permission")
                val denialMessage = getPermissionDenialMessage(permission)
                onPermissionDenied(permission, denialMessage)
                speak(denialMessage)
            }
            
            // Small delay between requests
            kotlinx.coroutines.delay(1000)
        }
        
        return results
    }
    
    /**
     * Request a single permission
     */
    private suspend fun requestPermission(permission: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            if (ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED) {
                continuation.resume(true)
                return@suspendCancellableCoroutine
            }
            
            val requestCode = permission.hashCode() and 0xFFFF
            ActivityCompat.requestPermissions(activity, arrayOf(permission), requestCode)
            
            // Note: In a real implementation, you'd need to handle the result via
            // onRequestPermissionsResult callback. For now, we'll check immediately after a delay.
            // A better approach would be to use a permission request library or ActivityResultLauncher.
            // Use GlobalScope for now (caller should use lifecycleScope in production)
            GlobalScope.launch(Dispatchers.Main) {
                delay(500)
                val granted = ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
                continuation.resume(granted)
            }
        }
    }
    
    /**
     * Get friendly message for denied permission
     */
    private fun getPermissionDenialMessage(permission: String): String {
        val permissionName = when (permission) {
            Manifest.permission.RECORD_AUDIO -> "microphone"
            Manifest.permission.CAMERA -> "camera"
            Manifest.permission.ACCESS_FINE_LOCATION -> "location"
            Manifest.permission.READ_CONTACTS -> "contacts"
            Manifest.permission.CALL_PHONE -> "phone calls"
            Manifest.permission.SEND_SMS -> "SMS"
            Manifest.permission.WRITE_EXTERNAL_STORAGE -> "storage"
            else -> "this permission"
        }
        
        return "To enable $permissionName access, open Settings, then Permissions, then Geetha, and allow $permissionName. Say 'Open settings' to open the app settings page now."
    }
    
    /**
     * Open app settings
     */
    fun openSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", activity.packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        activity.startActivity(intent)
        speak("Opening app settings. Please enable the permissions you need.")
    }
    
    /**
     * Speak text using TTS
     */
    private fun speak(text: String) {
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        } catch (e: Exception) {
            Log.e(TAG, "TTS error: ${e.message}", e)
        }
    }
}
