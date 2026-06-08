package com.geetha.geetha.services

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Setup Service - One-tap setup flow with voice guidance and cloud consent
 */
class SetupService(
    private val activity: Activity,
    private val permissionHelper: PermissionHelper,
    private val tts: TextToSpeech
) {
    companion object {
        private const val TAG = "SetupService"
        private const val PREFS_NAME = "GeethaSettings"
        private const val KEY_SETUP_COMPLETE = "setup_complete"
        private const val KEY_CLOUD_OPT_IN = "cloud_opt_in"
    }
    
    private val prefs: SharedPreferences = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    /**
     * Check if setup is complete
     */
    fun isSetupComplete(): Boolean {
        return prefs.getBoolean(KEY_SETUP_COMPLETE, false)
    }
    
    /**
     * Check if cloud features are opted in
     */
    fun isCloudOptedIn(): Boolean {
        return prefs.getBoolean(KEY_CLOUD_OPT_IN, false)
    }
    
    /**
     * One-tap setup flow with voice guidance
     */
    suspend fun oneTapSetupFlow(): SetupResult {
        Log.d(TAG, "Starting one-tap setup flow")
        
        try {
            // Step 1: Welcome and explain permissions
            speak("Welcome to Geetha! I'm your voice assistant. To help you, I need some permissions.")
            delay(3000)
            
            speak("I need access to microphone, camera, location, contacts, phone, SMS, and storage.")
            delay(2000)
            
            speak("Say 'Yes' to allow permissions or 'No' to skip.")
            delay(2000)
            
            // Step 2: Request permissions
            val permissionResults = permissionHelper.requestAllPermissionsOneTap(
                onPermissionGranted = { permission ->
                    Log.d(TAG, "Permission granted: $permission")
                },
                onPermissionDenied = { permission, explanation ->
                    Log.w(TAG, "Permission denied: $permission")
                    speak(explanation)
                }
            )
            
            val allGranted = permissionResults.values.all { it }
            if (!allGranted) {
                speak("Some permissions were denied. You can enable them later in Settings.")
                delay(2000)
            }
            
            // Step 3: Cloud consent
            speak("Do you want to enable cloud features for web search and smarter answers? Say 'Yes' to enable or 'No' to stay offline.")
            delay(3000)
            
            // In real implementation, wait for user voice response
            // For now, default to asking user preference
            val cloudOptIn = false // Will be set based on user response
            
            prefs.edit().apply {
                putBoolean(KEY_CLOUD_OPT_IN, cloudOptIn)
                putBoolean(KEY_SETUP_COMPLETE, true)
                apply()
            }
            
            if (cloudOptIn) {
                speak("Cloud features enabled. You can now use web search and AI-powered answers.")
            } else {
                speak("Cloud features disabled. You can enable them later in Settings.")
            }
            
            delay(2000)
            speak("Setup complete! You can now use Geetha. Tap the microphone button to start.")
            
            return SetupResult(
                success = true,
                permissionsGranted = permissionResults,
                cloudOptIn = cloudOptIn
            )
            
        } catch (e: Exception) {
            Log.e(TAG, "Setup flow error: ${e.message}", e)
            speak("Setup encountered an error. Please try again.")
            return SetupResult(
                success = false,
                permissionsGranted = emptyMap(),
                cloudOptIn = false,
                error = e.message
            )
        }
    }
    
    /**
     * Set cloud opt-in preference
     */
    fun setCloudOptIn(optIn: Boolean) {
        prefs.edit().putBoolean(KEY_CLOUD_OPT_IN, optIn).apply()
        Log.d(TAG, "Cloud opt-in set to: $optIn")
    }
    
    /**
     * Reset setup (for testing)
     */
    fun resetSetup() {
        prefs.edit().remove(KEY_SETUP_COMPLETE).remove(KEY_CLOUD_OPT_IN).apply()
    }
    
    private fun speak(text: String) {
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "setup-tts")
        } catch (e: Exception) {
            Log.e(TAG, "TTS error: ${e.message}", e)
        }
    }
}

/**
 * Setup result
 */
data class SetupResult(
    val success: Boolean,
    val permissionsGranted: Map<String, Boolean>,
    val cloudOptIn: Boolean,
    val error: String? = null
)

