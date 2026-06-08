package com.geetha.geetha.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.geetha.geetha.utils.SpeechUtils
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Robust Speech-to-Text controller with watchdog, atomic guards, and fallback support.
 * Handles Android SpeechRecognizer with comprehensive error handling and diagnostics.
 */
class SpeechController(private val context: Context) {
    companion object {
        private const val TAG = "ASR-DIAG"
        private const val WATCHDOG_TIMEOUT_MS = 8000L // 8 seconds for results
        private const val READY_TIMEOUT_MS = 6000L // 6 seconds for onReadyForSpeech
        private const val MAX_CONSECUTIVE_NO_MATCH = 3
    }
    
    private var activeRecognizer: SpeechRecognizer? = null
    private val isListening = AtomicBoolean(false)
    private var consecutiveNoMatchCount = 0
    private var readyForSpeechCalled = AtomicBoolean(false)
    private var beginningOfSpeechCalled = AtomicBoolean(false)
    
    /**
     * Start listening once with watchdog and comprehensive logging.
     * 
     * @param locale Optional locale for recognition
     * @param onResult Callback with (text, confidence)
     * @param onError Callback with error code
     */
    fun startListeningOnce(
        locale: Locale? = null,
        onResult: (String, Float) -> Unit,
        onError: (Int) -> Unit
    ) {
        // Prevent duplicate starts
        if (!isListening.compareAndSet(false, true)) {
            Log.w(TAG, "Already listening - ignoring duplicate start")
            return
        }
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🎤 Starting SpeechRecognizer")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // Cancel any existing recognizer
        activeRecognizer?.let { existing ->
            try {
                Log.d(TAG, "Cancelling existing recognizer")
                existing.cancel()
                existing.destroy()
            } catch (e: Exception) {
                Log.w(TAG, "Error cancelling existing recognizer: ${e.message}")
            }
        }
        
        val mainHandler = Handler(Looper.getMainLooper())
        var hasResult = false
        var speechRecognizer: SpeechRecognizer? = null
        
        // Reset flags
        readyForSpeechCalled.set(false)
        beginningOfSpeechCalled.set(false)
        
        // Watchdog for onReadyForSpeech
        val readyTimeoutHandler = Handler(Looper.getMainLooper())
        val readyTimeoutRunnable = Runnable {
            if (!readyForSpeechCalled.get() && !hasResult) {
                Log.w(TAG, "⚠️ Watchdog: onReadyForSpeech not called within ${READY_TIMEOUT_MS}ms")
                hasResult = true
                isListening.set(false)
                try {
                    speechRecognizer?.cancel()
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                activeRecognizer = null
                onError(SpeechRecognizer.ERROR_CLIENT)
            }
        }
        
        // Watchdog for results
        val resultTimeoutHandler = Handler(Looper.getMainLooper())
        val resultTimeoutRunnable = Runnable {
            if (!hasResult) {
                Log.w(TAG, "⚠️ Watchdog: No results within ${WATCHDOG_TIMEOUT_MS}ms - cancelling")
                hasResult = true
                isListening.set(false)
                try {
                    speechRecognizer?.cancel()
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                activeRecognizer = null
                onError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
            }
        }
        
        mainHandler.post {
            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                if (speechRecognizer == null) {
                    Log.e(TAG, "Failed to create SpeechRecognizer")
                    isListening.set(false)
                    onError(SpeechRecognizer.ERROR_CLIENT)
                    return@post
                }
                
                activeRecognizer = speechRecognizer
                
                val listener = object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        readyForSpeechCalled.set(true)
                        readyTimeoutHandler.removeCallbacks(readyTimeoutRunnable)
                        Log.d(TAG, "✅ onReadyForSpeech called")
                    }
                    
                    override fun onBeginningOfSpeech() {
                        beginningOfSpeechCalled.set(true)
                        Log.d(TAG, "✅ onBeginningOfSpeech - user started speaking")
                    }
                    
                    override fun onRmsChanged(rmsdB: Float) {
                        // Log RMS values to diagnose microphone input
                        if (rmsdB > -30.0) {
                            Log.d(TAG, "onRmsChanged: $rmsdB dB (audio detected)")
                        }
                    }
                    
                    override fun onBufferReceived(buffer: ByteArray?) {
                        Log.d(TAG, "onBufferReceived: len=${buffer?.size ?: 0}")
                    }
                    
                    override fun onEndOfSpeech() {
                        Log.d(TAG, "onEndOfSpeech")
                    }
                    
                    override fun onError(error: Int) {
                        if (hasResult) return
                        hasResult = true
                        
                        readyTimeoutHandler.removeCallbacks(readyTimeoutRunnable)
                        resultTimeoutHandler.removeCallbacks(resultTimeoutRunnable)
                        
                        val errorName = mapErrorCode(error)
                        Log.w(TAG, "onError: code=$error ($errorName)")
                        
                        try {
                            speechRecognizer?.destroy()
                        } catch (_: Exception) {}
                        activeRecognizer = null
                        isListening.set(false)
                        
                        // Handle ERROR_NO_MATCH with consecutive counter
                        if (error == SpeechRecognizer.ERROR_NO_MATCH) {
                            consecutiveNoMatchCount++
                            Log.w(TAG, "ERROR_NO_MATCH count: $consecutiveNoMatchCount/$MAX_CONSECUTIVE_NO_MATCH")
                            
                            if (consecutiveNoMatchCount >= MAX_CONSECUTIVE_NO_MATCH) {
                                Log.w(TAG, "⚠️ Multiple consecutive ERROR_NO_MATCH - suggest fallback")
                                consecutiveNoMatchCount = 0 // Reset after suggesting fallback
                            }
                        } else {
                            consecutiveNoMatchCount = 0 // Reset on other errors
                        }
                        
                        onError(error)
                    }
                    
                    override fun onResults(results: Bundle?) {
                        if (hasResult) return
                        hasResult = true
                        
                        readyTimeoutHandler.removeCallbacks(readyTimeoutRunnable)
                        resultTimeoutHandler.removeCallbacks(resultTimeoutRunnable)
                        
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val confScores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                        val text = matches?.firstOrNull()?.trim() ?: ""
                        val confidence = confScores?.firstOrNull() ?: 0.0f
                        
                        Log.d(TAG, "═══════════════════════════════════════")
                        Log.d(TAG, "✅ onResults: text='$text' conf=$confidence")
                        Log.d(TAG, "═══════════════════════════════════════")
                        
                        // Reset consecutive error count on success
                        consecutiveNoMatchCount = 0
                        
                        try {
                            speechRecognizer?.destroy()
                        } catch (_: Exception) {}
                        activeRecognizer = null
                        isListening.set(false)
                        
                        if (text.isNotBlank()) {
                            onResult(text, confidence)
                        } else {
                            onError(SpeechRecognizer.ERROR_NO_MATCH)
                        }
                    }
                    
                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        Log.d(TAG, "onPartialResults: ${matches?.joinToString()}")
                    }
                    
                    override fun onEvent(eventType: Int, params: Bundle?) {
                        Log.d(TAG, "onEvent: type=$eventType")
                    }
                }
                
                speechRecognizer?.setRecognitionListener(listener)
                
                // Create intent with proper configuration
                val languageCode = locale?.toLanguageTag() ?: Locale.getDefault().toLanguageTag()
                val intent = SpeechUtils.newRecognizerIntent(languageCode).apply {
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                }
                
                // Start listening
                speechRecognizer?.startListening(intent)
                Log.d(TAG, "🎤 SpeechRecognizer.startListening() called")
                
                // Start watchdogs
                readyTimeoutHandler.postDelayed(readyTimeoutRunnable, READY_TIMEOUT_MS)
                resultTimeoutHandler.postDelayed(resultTimeoutRunnable, WATCHDOG_TIMEOUT_MS)
                
            } catch (e: Exception) {
                Log.e(TAG, "Error creating/starting SpeechRecognizer: ${e.message}", e)
                isListening.set(false)
                try {
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                activeRecognizer = null
                onError(SpeechRecognizer.ERROR_CLIENT)
            }
        }
    }
    
    /**
     * Cancel current recognition
     */
    fun cancel() {
        Log.d(TAG, "Cancelling SpeechRecognizer")
        isListening.set(false)
        activeRecognizer?.let {
            try {
                it.cancel()
                it.destroy()
            } catch (e: Exception) {
                Log.w(TAG, "Error cancelling: ${e.message}")
            }
        }
        activeRecognizer = null
    }
    
    /**
     * Cleanup resources
     */
    fun destroy() {
        cancel()
    }
    
    /**
     * Map error code to human-readable name
     */
    private fun mapErrorCode(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO"
            SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS"
            SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT"
            SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY"
            SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT"
            else -> "UNKNOWN_ERROR_$error"
        }
    }
    
    /**
     * Get diagnostics info
     */
    fun getDiagnostics(): String {
        return """
            SpeechController Diagnostics:
            - isListening: ${isListening.get()}
            - activeRecognizer: ${if (activeRecognizer != null) "active" else "null"}
            - consecutiveNoMatchCount: $consecutiveNoMatchCount
            - readyForSpeechCalled: ${readyForSpeechCalled.get()}
            - beginningOfSpeechCalled: ${beginningOfSpeechCalled.get()}
        """.trimIndent()
    }
}

