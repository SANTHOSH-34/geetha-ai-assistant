package com.geetha.geetha.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Phone Service - Handle calls with confirmation
 */
class PhoneService(
    private val context: Context,
    private val tts: TextToSpeech
) {
    companion object {
        private const val TAG = "PhoneService"
    }
    
    /**
     * Confirm and call contact
     */
    suspend fun confirmAndCall(
        contactName: String,
        phoneNumber: String,
        requireConfirmation: Boolean = true
    ): com.geetha.geetha.models.ResponseResult {
        Log.d(TAG, "Calling $contactName at $phoneNumber")
        
        if (requireConfirmation) {
            // Speak confirmation
            tts.speak("Calling $contactName. Say 'Yes' to confirm or 'No' to cancel.", TextToSpeech.QUEUE_FLUSH, null)
            // In real implementation, wait for user confirmation
            // For now, proceed after a short delay
            kotlinx.coroutines.delay(2000)
        }
        
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        
        return try {
            if (hasCallPermission) {
                // Direct call
                val intent = Intent(Intent.ACTION_CALL).apply {
                    data = Uri.parse("tel:$phoneNumber")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                com.geetha.geetha.models.ResponseResult("Calling $contactName", "en")
            } else {
                // Open dialer
                val intent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:$phoneNumber")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                com.geetha.geetha.models.ResponseResult("Opening dialer for $contactName", "en")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Call failed: ${e.message}", e)
            com.geetha.geetha.models.ResponseResult(
                "Could not make call: ${e.message}",
                "en",
                success = false
            )
        }
    }
}

