package com.geetha.geetha

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.util.*

class SpeechRecognizerHelper(private val context: Context) {
    
    private var speechRecognizer: SpeechRecognizer? = null
    private val resultChannel = Channel<String>()
    private val errorChannel = Channel<String>()
    @Volatile
    private var isInitialized = false
    
    // Lazy initialization - only create SpeechRecognizer when actually needed
    // This prevents AppOps errors during app startup
    private fun ensureInitialized() {
        if (isInitialized) return
        
        synchronized(this) {
            if (isInitialized) return
            
            // Check permissions before creating SpeechRecognizer
            val hasPermission = android.content.pm.PackageManager.PERMISSION_GRANTED == 
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.RECORD_AUDIO
                )
            
            if (!hasPermission) {
                android.util.Log.w("SpeechRecognizerHelper", "RECORD_AUDIO permission not granted - skipping SpeechRecognizer creation")
                return
            }
            
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                try {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                    speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    // Ready to listen
                }
                
                override fun onBeginningOfSpeech() {
                    // Speech started
                }
                
                override fun onRmsChanged(rmsdB: Float) {
                    // Volume level changed
                }
                
                override fun onBufferReceived(buffer: ByteArray?) {
                    // Audio buffer received
                }
                
                override fun onEndOfSpeech() {
                    // Speech ended
                }
                
                override fun onError(error: Int) {
                    val errorMessage = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio error"
                        SpeechRecognizer.ERROR_CLIENT -> "Client error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
                        SpeechRecognizer.ERROR_SERVER -> "Server error"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout"
                        else -> "Unknown error"
                    }
                    errorChannel.trySend(errorMessage)
                }
                
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val bestMatch = matches?.firstOrNull()
                    if (bestMatch != null) {
                        resultChannel.trySend(bestMatch)
                    } else {
                        errorChannel.trySend("No speech detected")
                    }
                }
                
                override fun onPartialResults(partialResults: Bundle?) {
                    // Partial results (optional)
                }
                
                override fun onEvent(eventType: Int, params: Bundle?) {
                    // Events (optional)
                }
                    })
                    isInitialized = true
                    android.util.Log.d("SpeechRecognizerHelper", "SpeechRecognizer initialized successfully")
                } catch (e: Exception) {
                    android.util.Log.w("SpeechRecognizerHelper", "Failed to create SpeechRecognizer: ${e.message}")
                }
            }
        }
    }
    
    fun startListening(languageCode: String = "en") {
        // Lazy initialization - only create when actually needed
        ensureInitialized()
        
        speechRecognizer?.let { recognizer ->
            val locale = when (languageCode) {
                TranslationHelper.HINDI -> Locale("hi")
                TranslationHelper.TELUGU -> Locale("te")
                TranslationHelper.KANNADA -> Locale("kn")
                TranslationHelper.TAMIL -> Locale("ta")
                TranslationHelper.MALAYALAM -> Locale("ml")
                else -> Locale.US
            }
            
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toString())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            recognizer.startListening(intent)
        }
    }
    
    fun stopListening() {
        speechRecognizer?.stopListening()
    }
    
    fun getResults(): Flow<String> = resultChannel.receiveAsFlow()
    
    fun getErrors(): Flow<String> = errorChannel.receiveAsFlow()
    
    fun isAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }
    
    fun close() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        resultChannel.close()
        errorChannel.close()
    }
}