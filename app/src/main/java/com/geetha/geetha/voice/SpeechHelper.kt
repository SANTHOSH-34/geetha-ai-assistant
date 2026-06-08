package com.geetha.geetha.voice

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.*

/**
 * Robust Speech-to-Text helper with automatic retry for transient errors
 * Handles SpeechRecognizer lifecycle and provides clean callback interface
 */
class SpeechHelper(private val context: Context) {
    private val TAG = "SpeechHelper"
    private var recognizer: SpeechRecognizer? = null
    private var retryJob: Job? = null
    private var retryCount = 0
    private val MAX_RETRIES = 1 // Retry once for transient errors
    private var appOpsStarted = false // Track if AppOps operation is active
    private var appOpsMode: Int = AppOpsManager.MODE_IGNORED // Track AppOps mode

    interface Callback {
        fun onReadyForSpeech()
        fun onBeginningOfSpeech() {} // Optional - for real-time feedback
        fun onPartialResult(text: String)
        fun onResult(text: String, confidence: Float)
        fun onError(message: String, code: Int)
    }

    /**
     * Start listening for speech
     * @param callback Callback interface for results
     * @param language Optional language code (e.g., "en-IN", "te-IN")
     */
    fun startListening(callback: Callback, language: String? = null) {
        try {
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "🎤 startListening() called")
            Log.d(TAG, "═══════════════════════════════════════")
            
            // Cancel any existing retry
            retryJob?.cancel()
            retryCount = 0

            if (recognizer == null) {
                Log.d(TAG, "Creating SpeechRecognizer...")
                
                // Check if SpeechRecognizer is available on device
                if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                    Log.e(TAG, "❌ SpeechRecognizer is not available on this device")
                    callback.onError("Speech recognition not available on this device", SpeechRecognizer.ERROR_CLIENT)
                    return
                }
                
                recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                if (recognizer == null) {
                    Log.e(TAG, "❌ Failed to create SpeechRecognizer - service not available")
                    callback.onError("Speech recognition service not available", SpeechRecognizer.ERROR_CLIENT)
                    return
                }
                Log.d(TAG, "✅ SpeechRecognizer created successfully")

                Log.d(TAG, "Setting up RecognitionListener...")
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        Log.d(TAG, "═══════════════════════════════════════")
                        Log.d(TAG, "✅ onReadyForSpeech - microphone is ready!")
                        Log.d(TAG, "═══════════════════════════════════════")
                        callback.onReadyForSpeech()
                    }

                    override fun onBeginningOfSpeech() {
                        Log.d(TAG, "✅ onBeginningOfSpeech - user started speaking")
                        callback.onBeginningOfSpeech() // Notify callback
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        // Log RMS values to diagnose mic input
                        if (rmsdB > -20f) {
                            Log.d(TAG, "onRmsChanged: $rmsdB dB (audio detected)")
                        }
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {
                        Log.d(TAG, "onBufferReceived len=${buffer?.size ?: 0}")
                    }

                    override fun onEndOfSpeech() {
                        Log.d(TAG, "onEndOfSpeech")
                    }

                    override fun onError(error: Int) {
                        val msg = errorToString(error)
                        Log.w(TAG, "STT error $error: $msg")
                        
                        // Auto-retry for transient errors (only once)
                        if ((error == SpeechRecognizer.ERROR_NO_MATCH || 
                             error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) && 
                            retryCount < MAX_RETRIES) {
                            retryCount++
                            Log.d(TAG, "Auto-retrying (attempt $retryCount/$MAX_RETRIES) after transient error")
                            retryJob?.cancel()
                            retryJob = CoroutineScope(Dispatchers.Main).launch {
                                delay(400L)
                                startListening(callback, language)
                            }
                        } else {
                            callback.onError(msg, error)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val conf = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                        val text = matches?.firstOrNull()?.trim() ?: ""
                        val confidence = conf?.getOrNull(0) ?: 0f

                        Log.d(TAG, "═══════════════════════════════════════")
                        Log.d(TAG, "✅ onResults: text='$text' conf=$confidence")
                        Log.d(TAG, "═══════════════════════════════════════")

                        if (text.isBlank()) {
                            callback.onError("No speech detected", SpeechRecognizer.ERROR_NO_MATCH)
                        } else {
                            callback.onResult(text, confidence)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        if (!matches.isNullOrEmpty()) {
                            val text = matches[0].trim()
                            if (text.isNotBlank()) {
                                Log.d(TAG, "onPartialResults: '$text'")
                                callback.onPartialResult(text)
                            }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {
                        Log.d(TAG, "onEvent: type=$eventType")
                    }
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true) // Enable real-time partial results
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5) // Get more results
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                
                // Use online recognition for better accuracy (like Google)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false) // Use online for better results
                }
                
                // Shorter silence thresholds for faster response (Google-style)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L) // 2 seconds
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L) // 1.5 seconds
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L) // 1 second minimum
                
                // Enable continuous recognition (Google-style)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, true)
                }
                
                if (!language.isNullOrBlank()) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                } else {
                    // Default to device language for better recognition
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toString())
                }
            }

            // Start AppOps operation before using microphone (required for Android 11+)
            // Only start if not already started
            if (!appOpsStarted) {
                try {
                    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                    if (appOps != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val op = AppOpsManager.OPSTR_RECORD_AUDIO
                        appOpsMode = appOps.startOpNoThrow(op, Process.myUid(), context.packageName)
                        appOpsStarted = true
                        Log.d(TAG, "AppOps operation started: mode=$appOpsMode (0=ALLOWED, 1=IGNORED, 2=ERRORED)")
                        
                        // If AppOps blocks us, don't start listening
                        if (appOpsMode != AppOpsManager.MODE_ALLOWED) {
                            Log.w(TAG, "AppOps blocking microphone access (mode=$appOpsMode)")
                            callback.onError("Microphone access blocked by system", SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
                            appOpsStarted = false // Reset since we're not proceeding
                            return
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to start AppOps operation: ${e.message}")
                    appOpsStarted = false
                }
            }
            
            Log.d(TAG, "🎤 Starting SpeechRecognizer with intent...")
            Log.d(TAG, "Intent extras: language=${intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)}")
            Log.d(TAG, "AppOps mode: $appOpsMode (0=ALLOWED)")
            
            // Start listening - SpeechRecognizer must be called on main thread but we'll do it quickly
            try {
                if (recognizer == null) {
                    Log.e(TAG, "❌ Recognizer is null - cannot start listening")
                    callback.onError("Speech recognizer not initialized", SpeechRecognizer.ERROR_CLIENT)
                    return
                }
                
                Log.d(TAG, "Calling recognizer.startListening()...")
                recognizer?.startListening(intent)
                Log.d(TAG, "✅ startListening() called successfully - waiting for onReadyForSpeech callback...")
                
                // Log a reminder to check if onReadyForSpeech is called
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    Log.d(TAG, "⏰ 2 seconds after startListening() - check if onReadyForSpeech was called")
                }, 2000)
            } catch (e: Exception) {
                Log.e(TAG, "❌ startListening failed: ${e.message}", e)
                e.printStackTrace()
                callback.onError("Failed to start listening: ${e.message}", SpeechRecognizer.ERROR_CLIENT)
            }
        } catch (e: Exception) {
            Log.e(TAG, "startListening failed", e)
            callback.onError("Failed to start listening: ${e.message}", SpeechRecognizer.ERROR_CLIENT)
        }
    }

    fun stopListening() {
        try {
            retryJob?.cancel()
            // Stop listening - must be on main thread but quick
            try {
                recognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "stopListening failed", e)
            }
            
            // Finish AppOps operation ONLY if we started it
            if (appOpsStarted) {
                try {
                    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                    if (appOps != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val op = AppOpsManager.OPSTR_RECORD_AUDIO
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            // Android R+ requires attributionTag parameter (can be null)
                            appOps.finishOp(op, Process.myUid(), context.packageName, null)
                        } else {
                            // Android Q only
                            appOps.finishOp(op, Process.myUid(), context.packageName)
                        }
                        Log.d(TAG, "AppOps operation finished (mode was $appOpsMode)")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to finish AppOps operation: ${e.message}")
                } finally {
                    appOpsStarted = false // Always reset flag
                }
            }
            
            Log.d(TAG, "Stopped listening")
        } catch (e: Exception) {
            Log.w(TAG, "stopListening failed", e)
        }
    }

    fun destroy() {
        retryJob?.cancel()
        try {
            // Finish AppOps operation if still active
            if (appOpsStarted) {
                try {
                    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                    if (appOps != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val op = AppOpsManager.OPSTR_RECORD_AUDIO
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            // Android R+ requires attributionTag parameter (can be null)
                            appOps.finishOp(op, Process.myUid(), context.packageName, null)
                        } else {
                            // Android Q only
                            appOps.finishOp(op, Process.myUid(), context.packageName)
                        }
                        Log.d(TAG, "AppOps operation finished in destroy")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to finish AppOps operation in destroy: ${e.message}")
                } finally {
                    appOpsStarted = false // Always reset
                }
            }
            
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "destroy failed", e)
        }
        recognizer = null
        retryCount = 0
        appOpsStarted = false
        appOpsMode = AppOpsManager.MODE_IGNORED
        Log.d(TAG, "SpeechHelper destroyed")
    }

    private fun errorToString(error: Int) = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
        SpeechRecognizer.ERROR_CLIENT -> "Client side error"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
        SpeechRecognizer.ERROR_NETWORK -> "Network error"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
        SpeechRecognizer.ERROR_NO_MATCH -> "No match"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
        SpeechRecognizer.ERROR_SERVER -> "Server error"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input (timeout)"
        else -> "Unknown error ($error)"
    }
    
    /**
     * TODO: Optional cloud STT fallback (disabled by default)
     * 
     * This function can record audio to a WAV file and upload to a cloud STT service
     * (e.g., OpenAI Whisper, Google Cloud Speech-to-Text) as a fallback when
     * on-device recognition fails repeatedly.
     * 
     * To enable:
     * 1. Add cloud STT API key to BuildConfig or Settings
     * 2. Uncomment the code below
     * 3. Add required dependencies (OkHttp, audio recording libraries)
     * 4. Configure endpoint URL in Settings
     * 
     * Example implementation:
     * 
     * private suspend fun recordAndUploadToCloudSTT(
     *     audioData: ByteArray,
     *     language: String?,
     *     apiKey: String
     * ): String? = withContext(Dispatchers.IO) {
     *     try {
     *         // Save audio to temporary WAV file
     *         val tempFile = File(context.cacheDir, "stt_${System.currentTimeMillis()}.wav")
     *         tempFile.writeBytes(audioData)
     *         
     *         // Upload to cloud STT endpoint (e.g., OpenAI Whisper API)
     *         val requestBody = MultipartBody.Builder()
     *             .setType(MultipartBody.FORM)
     *             .addFormDataPart("file", tempFile.name, 
     *                 tempFile.asRequestBody("audio/wav".toMediaType()))
     *             .addFormDataPart("model", "whisper-1")
     *             .addFormDataPart("language", language ?: "en")
     *             .build()
     *         
     *         val request = Request.Builder()
     *             .url("https://api.openai.com/v1/audio/transcriptions")
     *             .header("Authorization", "Bearer $apiKey")
     *             .post(requestBody)
     *             .build()
     *         
     *         val response = okHttpClient.newCall(request).execute()
     *         val responseBody = response.body?.string()
     *         
     *         // Parse JSON response
     *         val json = JSONObject(responseBody ?: return@withContext null)
     *         val text = json.getString("text")
     *         
     *         // Cleanup
     *         tempFile.delete()
     *         
     *         return@withContext text
     *     } catch (e: Exception) {
     *         Log.e(TAG, "Cloud STT fallback failed: ${e.message}", e)
     *         return@withContext null
     *     }
     * }
     */
}
