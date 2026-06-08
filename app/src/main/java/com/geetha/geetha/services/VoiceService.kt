package com.geetha.geetha.services

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.Manifest
import android.content.pm.PackageManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.geetha.geetha.BuildConfig
import com.geetha.geetha.LanguageDetector
import com.geetha.geetha.models.RecognizedResult
import com.geetha.geetha.utils.ApiKeyHelper
import com.geetha.geetha.utils.AppOpsUtils
import com.geetha.geetha.utils.PermissionHelperV2
import com.geetha.geetha.utils.SpeechUtils
import com.geetha.geetha.utils.TtsManager
import com.geetha.geetha.utils.ToastHelper

class VoiceService(private val context: Context) {
    companion object {
        private const val TAG = "VoiceService"
    }
    
    enum class VoiceState {
        IDLE, SPEAKING, LISTENING
    }
    
    @Volatile
    private var currentState: VoiceState = VoiceState.IDLE
    
    @Volatile
    private var currentJob: kotlinx.coroutines.Job? = null
    
    // Track active recognizer to prevent multiple instances
    @Volatile
    private var activeRecognizer: SpeechRecognizer? = null
    
    // Atomic flag to prevent duplicate starts
    private val isListening = java.util.concurrent.atomic.AtomicBoolean(false)
    
    // Track if we're backing off after ERROR_NO_MATCH
    @Volatile
    private var isBackingOff = false
    
    private var lastErrorTime = 0L
    private val BACKOFF_DELAY_MS = 700L
    
    // Track consecutive ERROR_NO_MATCH for fallback
    private var consecutiveNoMatchCount = 0
    private val MAX_NO_MATCH_BEFORE_FALLBACK = 3

    private val okHttp = OkHttpClient.Builder()
        .callTimeout(15, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val languageDetector = LanguageDetector(context)
    
    private val audioManager: AudioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    
    /**
     * Get current voice state
     */
    fun getState(): VoiceState = currentState
    
    /**
     * Stop TTS and cancel current job (for interrupt)
     * Also abandons audio focus to ensure mic is free for ASR
     */
    fun stopSpeaking() {
        android.util.Log.d(TAG, "Stopping TTS: state=$currentState")
        if (currentState == VoiceState.SPEAKING) {
            TtsManager.stop()
            currentJob?.cancel()
            currentState = VoiceState.IDLE
            // Abandon audio focus to free mic
            try {
                audioManager.abandonAudioFocus(null)
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Error abandoning audio focus: ${e.message}")
            }
            android.util.Log.d(TAG, "TTS stopped and job cancelled, audio focus abandoned")
        }
    }
    
    /**
     * Legacy interrupt method (for backward compatibility)
     */
    fun interrupt() {
        stopSpeaking()
    }

    /**
     * Listen once with preferred language hint
     * @param preferredLang Language code hint (e.g., "te", "hi", "en") or null for auto-detect
     * @param timeoutMs Maximum time to wait
     * @param cloudOptIn Whether to use cloud Whisper if available
     */
    suspend fun listenOnce(
        preferredLang: String? = null,
        timeoutMs: Long = 15_000L,
        cloudOptIn: Boolean = false
    ): RecognizedResult {
        // Interrupt any ongoing TTS and wait for audio focus to be released
        if (currentState == VoiceState.SPEAKING) {
            interrupt()
            // Wait 250ms after stopping TTS to ensure mic is free
            delay(250)
        }
        
        // Check if already listening (prevent duplicate starts)
        if (!isListening.compareAndSet(false, true)) {
            android.util.Log.w(TAG, "Already listening - ignoring duplicate start")
            return RecognizedResult("", "en", confidence = 0.0f)
        }
        
        currentState = VoiceState.LISTENING
        currentJob = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
        
        try {
            if (!hasRecordPermission()) {
                isListening.set(false)
                throw IllegalStateException("Microphone permission not granted")
            }
            
            android.util.Log.d(TAG, "═══════════════════════════════════════")
            android.util.Log.d(TAG, "🎤 Starting listenOnce() preferredLang=$preferredLang cloudOptIn=$cloudOptIn")
            android.util.Log.d(TAG, "═══════════════════════════════════════")
        
        // Try Whisper if cloud is enabled and API key is available
        if (cloudOptIn) {
            // Prefer BuildConfig.OPENAI_API_KEY, fallback to ApiKeyHelper for backward compatibility
            val apiKey = if (com.geetha.geetha.BuildConfig.OPENAI_API_KEY.isNotBlank() && 
                            com.geetha.geetha.BuildConfig.OPENAI_API_KEY != "your_openai_api_key_here") {
                com.geetha.geetha.BuildConfig.OPENAI_API_KEY
            } else {
                ApiKeyHelper.getOpenAIKey(context)
            }
            if (apiKey.isNotBlank() && apiKey != "your_openai_api_key_here") {
                android.util.Log.d(TAG, "Cloud enabled - attempting Whisper STT")
                try {
                    val result = withTimeout(timeoutMs) {
                        runWhisper(minOf(timeoutMs, 12_000L), apiKey) // Cap at 12s for Whisper
                    }
                    // Fallback to Android STT if confidence too low
                    if (result.confidence < 0.35f || result.text.isBlank()) {
                        android.util.Log.w(TAG, "Whisper low confidence (${result.confidence}), falling back to Android STT")
                    } else {
                        return result
                    }
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "Whisper failed, falling back to Android STT: ${e.message}")
                    // Fall through to Android STT fallback
                }
            }
        }
        
        // Fallback to on-device Android SpeechRecognizer
        return runSpeechRecognizer(timeoutMs, preferredLang)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "listenOnce error", e)
            throw e
        } finally {
            isListening.set(false)
            if (currentState == VoiceState.LISTENING) {
                currentState = VoiceState.IDLE
            }
        }
    }

    /**
     * Speak text with interrupt support
     * @param text Text to speak
     * @param langTag Language tag (e.g., "te", "hi", "en")
     * @param interruptible If true, can be interrupted by tap
     */
    suspend fun speak(text: String, langTag: String, interruptible: Boolean = true) {
        // Use TtsManager for reliable TTS
        currentState = VoiceState.SPEAKING
        TtsManager.speakSafe(text, langTag)
        // Wait a bit to allow TTS to start
        kotlinx.coroutines.delay(100)
        currentState = VoiceState.IDLE
    }
    
    /**
     * Normalize language tag to ISO format (te-IN, hi-IN, etc.)
     */
    private fun normalizeLangTag(lang: String): String {
        val normalized = lang.lowercase().trim()
        return when {
            normalized.startsWith("te") -> "te-IN"
            normalized.startsWith("hi") -> "hi-IN"
            normalized.startsWith("kn") -> "kn-IN"
            normalized.startsWith("ta") -> "ta-IN"
            normalized.startsWith("ml") -> "ml-IN"
            normalized.startsWith("en") -> "en-IN"
            else -> {
                // Try to parse as BCP 47 tag, default to en-IN
                try {
                    val locale = Locale.forLanguageTag(normalized)
                    if (locale.language.isNotBlank()) {
                        "${locale.language}-IN"
                    } else {
                        "en-IN"
                    }
                } catch (e: Exception) {
                    "en-IN"
                }
            }
        }
    }
    
    /**
     * Map language tag to Locale
     * Supports: te-IN, hi-IN, kn-IN, ta-IN, ml-IN, en-IN
     */
    private fun mapLangTagToLocale(langTag: String): Locale {
        // Normalize langTag (remove -IN suffix if present, handle both formats)
        val normalized = langTag.lowercase().replace("-in", "").trim()
        return when (normalized) {
            "te", "te-in" -> Locale("te", "IN")
            "hi", "hi-in" -> Locale("hi", "IN")
            "kn", "kn-in" -> Locale("kn", "IN")
            "ta", "ta-in" -> Locale("ta", "IN")
            "ml", "ml-in" -> Locale("ml", "IN")
            "en", "en-in" -> Locale("en", "IN")
            else -> {
                try {
                    // Try parsing as BCP 47 tag (e.g., "te-IN")
                    Locale.forLanguageTag(langTag)
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "Failed to parse langTag: $langTag, using default")
                    Locale.getDefault()
                }
            }
        }
    }
    
    /**
     * Legacy speak method (kept for backward compatibility)
     */
    fun speak(text: String, lang: Locale) {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            val langTag = when {
                lang.language == "te" -> "te"
                lang.language == "hi" -> "hi"
                lang.language == "kn" -> "kn"
                lang.language == "ta" -> "ta"
                lang.language == "ml" -> "ml"
                else -> "en"
            }
            speak(text, langTag)
        }
    }
    
    /**
     * Legacy speak method with langCode (kept for backward compatibility)
     */
    fun speak(text: String, langCode: String) {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            speak(text, langCode)
        }
    }

    // --- Whisper STT ---
    private suspend fun runWhisper(timeoutMs: Long, apiKey: String): RecognizedResult {
        val audioFile = recordAudio(timeoutMs)
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", "whisper-1")
            .addFormDataPart(
                "file",
                audioFile.name,
                audioFile.asRequestBody("audio/m4a".toMediaType())
            )
            .build()

        val request = Request.Builder()
            .url("https://api.openai.com/v1/audio/transcriptions")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(requestBody)
            .build()

        val responseBody = withContext(Dispatchers.IO) {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Whisper failed ${resp.code}")
                resp.body?.string() ?: ""
            }
        }
        
        val json = JSONObject(responseBody)
        val text = json.optString("text", "").trim()
        
        // Whisper may return language in response, but we detect from text
        val detectedLang = languageDetector.detectLanguage(text)
        // Normalize to ISO format (te-IN, hi-IN, etc.)
        val langTag = normalizeLangTag(detectedLang)
        
        android.util.Log.d(TAG, "═══════════════════════════════════════")
        android.util.Log.d(TAG, "✅ Whisper result: text='$text' lang='$langTag' confidence=0.9")
        android.util.Log.d(TAG, "═══════════════════════════════════════")
        return RecognizedResult(text = text, langCode = langTag, confidence = 0.9f)
    }

    /**
     * Map SpeechRecognizer error codes to human-readable strings
     */
    private fun mapErrorCode(code: Int): String {
        return when (code) {
            SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO (1)"
            SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT (5)"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS (9)"
            SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK (2)"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT (3)"
            SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH (7)"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY (8)"
            SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER (4)"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT (6)"
            else -> "UNKNOWN($code)"
        }
    }
    
    /**
     * Create and start SpeechRecognizer with comprehensive logging
     * This helper provides detailed diagnostics for all RecognitionListener callbacks
     */
    @android.annotation.SuppressLint("MissingPermission")
    private fun createAndStartListening(
        context: Context,
        intent: Intent,
        listenerCallback: (String, Float) -> Unit,
        errorCallback: (Int) -> Unit
    ): SpeechRecognizer? {
        val sr = SpeechRecognizer.createSpeechRecognizer(context) ?: return null
        
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                android.util.Log.d(TAG, "ASR: onReadyForSpeech")
                ToastHelper.show(context, "Listening...")
            }
            
            override fun onBeginningOfSpeech() {
                android.util.Log.d(TAG, "ASR: onBeginningOfSpeech")
                ToastHelper.show(context, "Speech detected")
            }
            
            override fun onRmsChanged(rmsdB: Float) {
                // Log RMS values to diagnose mic input issues
                // Values typically range from -10 to 0 dB when speech is present
                if (rmsdB > -20f) {
                    android.util.Log.d(TAG, "ASR: onRmsChanged: $rmsdB dB (audio detected)")
                }
            }
            
            override fun onBufferReceived(buffer: ByteArray?) {
                android.util.Log.d(TAG, "ASR: onBufferReceived len=${buffer?.size ?: 0}")
            }
            
            override fun onEndOfSpeech() {
                android.util.Log.d(TAG, "ASR: onEndOfSpeech")
            }
            
            override fun onError(error: Int) {
                val errorName = mapErrorCode(error)
                android.util.Log.w(TAG, "ASR: onError code=$error ($errorName)")
                errorCallback(error)
                listenerCallback("", 0f)
                try {
                    sr.destroy()
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "Error destroying recognizer: ${e.message}")
                }
            }
            
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val confScores = results?.getFloatArray("confidence_scores")
                val conf = confScores?.firstOrNull() ?: results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull() ?: 0f
                val text = matches?.firstOrNull()?.trim() ?: ""
                android.util.Log.d(TAG, "ASR: onResults text='$text' conf=$conf")
                listenerCallback(text, conf)
                try {
                    sr.destroy()
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "Error destroying recognizer: ${e.message}")
                }
            }
            
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                android.util.Log.d(TAG, "ASR: onPartialResults: ${matches?.joinToString()}")
            }
            
            override fun onEvent(eventType: Int, params: Bundle?) {
                android.util.Log.d(TAG, "ASR: onEvent type=$eventType")
            }
        })
        
        android.util.Log.d(TAG, "ASR: starting listening")
        sr.startListening(intent)
        return sr
    }
    
    // --- Local SpeechRecognizer (optimized for speed) ---
    private suspend fun runSpeechRecognizer(timeoutMs: Long, preferredLang: String? = null): RecognizedResult =
        suspendCancellableCoroutine { cont ->
            // Check runtime permission using PermissionHelperV2
            if (!PermissionHelperV2.isMicrophonePermissionGranted(context)) {
                android.util.Log.e(TAG, "RECORD_AUDIO permission not granted")
                android.util.Log.d(TAG, "Mic check: OSPerm=false AppOps=unknown")
                if (cont.isActive) {
                    cont.resumeWithException(IllegalStateException("Microphone permission not granted"))
                }
                return@suspendCancellableCoroutine
            }
            
            // Check AppOps for MIUI devices using AppOpsUtils
            val appOpsAllowed = AppOpsUtils.isMicrophoneAllowed(context)
            android.util.Log.d(TAG, "Mic check: OSPerm=true AppOps=$appOpsAllowed")
            if (!appOpsAllowed) {
                android.util.Log.e(TAG, "AppOps RECORD_AUDIO not allowed (MIUI issue)")
                ToastHelper.show(context, "Microphone blocked. Open app settings to allow microphone.")
                AppOpsUtils.openAppSettings(context)
                if (cont.isActive) {
                    cont.resumeWithException(IllegalStateException("Microphone AppOps not allowed"))
                }
                return@suspendCancellableCoroutine
            }
            
            // Check backoff - don't retry immediately after ERROR_NO_MATCH
            val now = System.currentTimeMillis()
            if (isBackingOff && (now - lastErrorTime) < BACKOFF_DELAY_MS) {
                android.util.Log.d(TAG, "Still in backoff period, waiting...")
                if (cont.isActive) {
                    cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                }
                return@suspendCancellableCoroutine
            }
            isBackingOff = false
            
            // Log diagnostics before starting
            android.util.Log.d(TAG, "═══════════════════════════════════════")
            android.util.Log.d(TAG, "Starting SpeechRecognizer with diagnostics:")
            android.util.Log.d(TAG, dumpASRDiagnostics())
            android.util.Log.d(TAG, "═══════════════════════════════════════")
            
            val mainHandler = Handler(Looper.getMainLooper())
            var hasResult = false
            var speechRecognizer: SpeechRecognizer? = null
            
            // Use a timeout handler to cancel if no result (defined outside mainHandler.post for scope)
            val timeoutHandler = Handler(Looper.getMainLooper())
            val timeoutRunnable = Runnable {
                if (!hasResult && cont.isActive) {
                    android.util.Log.w(TAG, "SpeechRecognizer timeout - cancelling")
                    hasResult = true
                    mainHandler.post {
                        try {
                            speechRecognizer?.cancel()
                            speechRecognizer?.destroy()
                        } catch (_: Exception) {}
                    }
                    activeRecognizer = null
                    cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                }
            }
            
            mainHandler.post {
                // Double-check permission on main thread
                if (!hasRecordPermission()) {
                    android.util.Log.e(TAG, "RECORD_AUDIO permission not granted on main thread")
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException("Microphone permission not granted"))
                    }
                    return@post
                }
                
                if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                    android.util.Log.w(TAG, "Speech recognition not available on this device")
                    if (cont.isActive) {
                        cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                    }
                    return@post
                }
                
                // Create callback flags outside try block so they're accessible in watchdog
                val readyForSpeechCalled = java.util.concurrent.atomic.AtomicBoolean(false)
                val beginningOfSpeechCalled = java.util.concurrent.atomic.AtomicBoolean(false)
                var recognizerInstance: SpeechRecognizer? = null
                
                try {
                    // Cancel any existing recognizer first
                    activeRecognizer?.let { existing ->
                        try {
                            android.util.Log.d(TAG, "Cancelling existing recognizer before creating new one")
                            existing.cancel()
                            existing.destroy()
                        } catch (e: Exception) {
                            android.util.Log.w(TAG, "Error cancelling existing recognizer: ${e.message}")
                        }
                    }
                    
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                    if (speechRecognizer == null) {
                        android.util.Log.e(TAG, "Failed to create SpeechRecognizer")
                        if (cont.isActive) {
                            cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                        }
                        return@post
                    }
                    
                    // Store as active recognizer
                    activeRecognizer = speechRecognizer
                    
                    // Store a local non-null reference to avoid smart cast issues
                    recognizerInstance = speechRecognizer
                    
                    // Set listener BEFORE creating intent to ensure it's ready
                    val listener = object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            readyForSpeechCalled.set(true)
                            android.util.Log.d(TAG, "ASR: onReadyForSpeech ✅")
                            android.os.Handler(Looper.getMainLooper()).post {
                                ToastHelper.show(context, "Listening...")
                            }
                        }
                        override fun onBeginningOfSpeech() {
                            beginningOfSpeechCalled.set(true)
                            android.util.Log.d(TAG, "ASR: onBeginningOfSpeech ✅")
                            android.os.Handler(Looper.getMainLooper()).post {
                                ToastHelper.show(context, "Speech detected")
                            }
                        }
                        override fun onRmsChanged(rmsdB: Float) {
                            // Log RMS values to diagnose mic input issues
                            // Values typically range from -10 to 0 dB when speech is present
                            if (rmsdB > -20f) {
                                android.util.Log.d(TAG, "ASR: onRmsChanged: $rmsdB dB (audio detected)")
                            } else {
                                android.util.Log.v(TAG, "ASR: onRmsChanged: $rmsdB dB (silence)")
                            }
                        }
                        override fun onBufferReceived(buffer: ByteArray?) {
                            android.util.Log.d(TAG, "ASR: onBufferReceived len=${buffer?.size ?: 0}")
                        }
                        override fun onEndOfSpeech() {
                            android.util.Log.d(TAG, "ASR: onEndOfSpeech")
                        }
                        
                        override fun onError(error: Int) {
                            if (hasResult) return
                            hasResult = true
                            val errorName = mapErrorCode(error)
                            android.util.Log.w(TAG, "ASR: onError code=$error ($errorName)")
                            android.util.Log.w(TAG, "ASR: Diagnostics - readyCalled=${readyForSpeechCalled.get()}, beginningCalled=${beginningOfSpeechCalled.get()}")
                            
                            // If onReadyForSpeech was never called, this indicates a deeper issue (likely AppOps blocking)
                            if (!readyForSpeechCalled.get()) {
                                android.util.Log.e(TAG, "⚠️ CRITICAL: onReadyForSpeech was NEVER called - SpeechRecognizer may not be properly initialized")
                                android.util.Log.e(TAG, "   This usually means AppOps is blocking microphone access despite permission being granted")
                                android.os.Handler(Looper.getMainLooper()).post {
                                    ToastHelper.show(context, "Microphone blocked by system. Opening settings...")
                                    AppOpsUtils.openAppSettings(context)
                                }
                            }
                            
                            timeoutHandler.removeCallbacks(timeoutRunnable)
                            
                            if (cont.isActive) {
                                when (error) {
                                    SpeechRecognizer.ERROR_NO_MATCH -> {
                                        consecutiveNoMatchCount++
                                        android.util.Log.w(TAG, "No speech match (ERROR 7) - count=$consecutiveNoMatchCount")
                                        lastErrorTime = System.currentTimeMillis()
                                        isBackingOff = true
                                        try {
                                            speechRecognizer?.destroy()
                                        } catch (_: Exception) {}
                                        activeRecognizer = null
                                        
                                        // If multiple consecutive failures, offer fallback
                                        if (consecutiveNoMatchCount >= MAX_NO_MATCH_BEFORE_FALLBACK) {
                                            android.util.Log.w(TAG, "Multiple ERROR_NO_MATCH - this may indicate AppOps blocking")
                                            android.os.Handler(Looper.getMainLooper()).post {
                                                ToastHelper.show(context, "Speech recognition not working. Check microphone permission in settings.")
                                                AppOpsUtils.openAppSettings(context)
                                            }
                                            consecutiveNoMatchCount = 0 // Reset after offering fallback
                                        } else {
                                            android.os.Handler(Looper.getMainLooper()).post {
                                                TtsManager.speakSafe("Couldn't hear you. Try again.", "en-IN")
                                            }
                                        }
                                        cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                                    }
                                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                        android.util.Log.w(TAG, "Speech timeout - no speech detected")
                                        try {
                                            speechRecognizer?.destroy()
                                        } catch (_: Exception) {}
                                        activeRecognizer = null
                                        cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                                    }
                                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                                        android.util.Log.w(TAG, "Recognizer busy - cancelling and will retry after delay")
                                        try {
                                            speechRecognizer?.cancel()
                                            speechRecognizer?.destroy()
                                        } catch (_: Exception) {}
                                        activeRecognizer = null
                                        // Retry after short delay
                                        Handler(Looper.getMainLooper()).postDelayed({
                                            if (cont.isActive && !hasResult) {
                                                android.util.Log.d(TAG, "Retrying after recognizer busy")
                                                // Will be retried by caller
                                            }
                                        }, 300)
                                        cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                                    }
                                    else -> {
                                        val errorMsg = when (error) {
                                            SpeechRecognizer.ERROR_AUDIO -> "Audio error"
                                            SpeechRecognizer.ERROR_CLIENT -> "Client error"
                                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                        // Check AppOps and show settings if needed
                                        if (!AppOpsUtils.isMicrophoneAppOpsAllowed(context)) {
                                            android.os.Handler(Looper.getMainLooper()).post {
                                                ToastHelper.show(context, "Microphone blocked. Open app settings to allow microphone.")
                                                AppOpsUtils.openAppSettings(context)
                                            }
                                        }
                                        "Permission denied"
                                    }
                                            SpeechRecognizer.ERROR_NETWORK -> "Network error"
                                            SpeechRecognizer.ERROR_SERVER -> "Server error"
                                            else -> "Recognition error: $error"
                                        }
                                        android.util.Log.e(TAG, errorMsg)
                                        try {
                                            speechRecognizer?.destroy()
                                        } catch (_: Exception) {}
                                        activeRecognizer = null
                                        cont.resumeWithException(IllegalStateException(errorMsg))
                                    }
                                }
                            } else {
                                try {
                                    speechRecognizer?.destroy()
                                } catch (_: Exception) {}
                                activeRecognizer = null
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            if (hasResult) return
                            hasResult = true
                            val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = texts?.firstOrNull()?.trim() ?: ""
                            val confidenceScores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                            val confidence = confidenceScores?.firstOrNull() ?: 0.85f
                            
                            android.util.Log.d(TAG, "═══════════════════════════════════════")
                            android.util.Log.d(TAG, "✅ STT result: text='$best' (from ${texts?.size ?: 0} results)")
                            android.util.Log.d(TAG, "   Confidence: $confidence")
                            android.util.Log.d(TAG, "═══════════════════════════════════════")
                            
                            // Clear backoff and reset consecutive error count on successful result
                            isBackingOff = false
                            consecutiveNoMatchCount = 0
                            
                            timeoutHandler.removeCallbacks(timeoutRunnable)
                            
                            if (best.isBlank()) {
                                try {
                                    speechRecognizer?.destroy()
                                } catch (_: Exception) {}
                                activeRecognizer = null
                                if (cont.isActive) {
                                    cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                                }
                                return
                            }
                            
                            val detectedLang = languageDetector.detectLanguage(best)
                            val langTag = normalizeLangTag(detectedLang)
                            android.util.Log.d(TAG, "Detected language: $langTag for text: '$best'")
                            try {
                                speechRecognizer?.destroy()
                            } catch (_: Exception) {}
                            activeRecognizer = null
                            if (cont.isActive) {
                                cont.resume(RecognizedResult(best, langTag, confidence = confidence))
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            android.util.Log.d(TAG, "ASR: onPartialResults: ${matches?.joinToString()}")
                            // Don't use partial results - wait for complete sentence
                        }
                        
                        override fun onEvent(eventType: Int, params: Bundle?) {
                            android.util.Log.d(TAG, "ASR: onEvent type=$eventType")
                        }
                    }
                    
                    // Set listener BEFORE starting (use local copy to avoid smart cast issue)
                    recognizerInstance?.setRecognitionListener(listener)
                    android.util.Log.d(TAG, "RecognitionListener set on SpeechRecognizer")
                } catch (e: Exception) {
                    android.util.Log.e(TAG, "Error creating SpeechRecognizer: ${e.message}", e)
                    timeoutHandler.removeCallbacks(timeoutRunnable)
                    try {
                        speechRecognizer?.destroy()
                    } catch (_: Exception) {}
                    activeRecognizer = null
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException("Failed to create SpeechRecognizer: ${e.message}"))
                    }
                    return@post
                }
                
                // Use SpeechUtils to create properly configured intent
                val languageCode = preferredLang?.let { lang ->
                    when (lang.lowercase()) {
                        "te" -> "te-IN"
                        "hi" -> "hi-IN"
                        "kn" -> "kn-IN"
                        "ta" -> "ta-IN"
                        "ml" -> "ml-IN"
                        "en" -> "en-US"
                        else -> lang
                    }
                } ?: null
                val intent = SpeechUtils.newRecognizerIntent(languageCode).apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                }

                try {
                    // Ensure permission is still granted before starting
                    if (!hasRecordPermission()) {
                        android.util.Log.e(TAG, "Permission lost before starting SpeechRecognizer")
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        try {
                            speechRecognizer?.destroy()
                        } catch (_: Exception) {}
                        activeRecognizer = null
                        if (cont.isActive && !hasResult) {
                            hasResult = true
                            cont.resumeWithException(IllegalStateException("Microphone permission not granted"))
                        }
                        return@post
                    }
                    
                    // Start listening immediately after setting listener
                    try {
                        if (!hasResult && cont.isActive && recognizerInstance != null) {
                            // Start timeout handler BEFORE starting listening
                            timeoutHandler.postDelayed(timeoutRunnable, timeoutMs)
                            
                            // Add watchdog to check if onReadyForSpeech is called within 2 seconds
                            Handler(Looper.getMainLooper()).postDelayed({
                                if (!readyForSpeechCalled.get() && !hasResult && cont.isActive) {
                                    android.util.Log.e(TAG, "⚠️ WATCHDOG: onReadyForSpeech not called within 2s - recognizer may be stuck")
                                    android.util.Log.e(TAG, "   This usually means: 1) Permission issue, 2) AppOps blocked, 3) Recognizer service unavailable")
                                    // Don't cancel yet - give it more time, but log the issue
                                }
                            }, 2000)
                            
                            // Ensure listener is set before starting (use local copy to avoid smart cast issue)
                            recognizerInstance?.startListening(intent)
                            android.util.Log.d(TAG, "═══════════════════════════════════════")
                            android.util.Log.d(TAG, "🎤 SpeechRecognizer.startListening() called")
                            android.util.Log.d(TAG, "   Intent language: ${intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)}")
                            android.util.Log.d(TAG, "   Intent model: ${intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL)}")
                            android.util.Log.d(TAG, "   Package: ${intent.getStringExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE)}")
                            android.util.Log.d(TAG, "═══════════════════════════════════════")
                        } else {
                            android.util.Log.w(TAG, "Not starting - hasResult=$hasResult, isActive=${cont.isActive}, recognizer=${speechRecognizer != null}")
                            timeoutHandler.removeCallbacks(timeoutRunnable)
                            try {
                                speechRecognizer?.destroy()
                            } catch (_: Exception) {}
                            activeRecognizer = null
                            if (cont.isActive && !hasResult) {
                                hasResult = true
                                cont.resume(RecognizedResult("", "en", confidence = 0.0f))
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.e(TAG, "Error starting SpeechRecognizer: ${e.message}", e)
                        android.util.Log.e(TAG, "Stack trace:", e)
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        try {
                            speechRecognizer?.destroy()
                        } catch (_: Exception) {}
                        activeRecognizer = null
                        if (cont.isActive && !hasResult) {
                            hasResult = true
                            cont.resumeWithException(IllegalStateException("Failed to start listening: ${e.message}"))
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e(TAG, "Error starting SpeechRecognizer: ${e.message}", e)
                    timeoutHandler.removeCallbacks(timeoutRunnable)
                    try {
                        speechRecognizer?.destroy()
                    } catch (_: Exception) {}
                    activeRecognizer = null
                    if (cont.isActive && !hasResult) {
                        hasResult = true
                        cont.resumeWithException(IllegalStateException("Failed to start listening: ${e.message}"))
                    }
                }
            }

            cont.invokeOnCancellation {
                if (!hasResult) {
                    hasResult = true
                    android.util.Log.d(TAG, "SpeechRecognizer cancelled")
                    timeoutHandler.removeCallbacks(timeoutRunnable)
                    mainHandler.post {
                        try {
                            speechRecognizer?.cancel()
                            speechRecognizer?.destroy()
                        } catch (_: Exception) {}
                    }
                    activeRecognizer = null
                }
            }
        }

    // Record short audio clip for Whisper (max 10 seconds for efficiency)
    private suspend fun recordAudio(timeoutMs: Long): File = withContext(Dispatchers.IO) {
        // Check permission before recording
        if (!hasRecordPermission()) {
            throw IllegalStateException("Microphone permission not granted")
        }
        
        val output = File.createTempFile("geetha_stt", ".m4a", context.cacheDir)
        val recordDuration = minOf(timeoutMs, 10_000L) // Cap at 10 seconds
        var recorder: MediaRecorder? = null
        
        try {
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(output.absolutePath)
            }
            
            recorder.prepare()
            android.util.Log.d(TAG, "MediaRecorder prepared, starting...")
            recorder.start()
            android.util.Log.d(TAG, "MediaRecorder started, recording for ${recordDuration}ms")
            
            Thread.sleep(recordDuration)
            
            recorder.stop()
            android.util.Log.d(TAG, "MediaRecorder stopped")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Error during audio recording: ${e.message}", e)
            try {
                recorder?.stop()
            } catch (_: Exception) {}
            throw e
        } finally {
            try {
                recorder?.release()
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Error releasing MediaRecorder: ${e.message}")
            }
        }
        
        output
    }
    
    /**
     * Diagnostic helper to dump ASR state and permissions
     * Useful for debugging microphone issues
     */
    fun dumpASRDiagnostics(): String {
        val osPerm = PermissionHelperV2.isMicrophonePermissionGranted(context)
        val appOps = AppOpsUtils.isMicrophoneAppOpsAllowed(context)
        val isRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        val isCurrentlyListening = isListening.get()
        val currentStateStr = currentState.name
        
        val diagnostics = """
            ASR Diagnostics:
            - OS Permission: $osPerm
            - AppOps Allowed: $appOps
            - Recognition Available: $isRecognitionAvailable
            - Currently Listening: $isCurrentlyListening
            - Current State: $currentStateStr
            - Consecutive No-Match Count: $consecutiveNoMatchCount
            - Is Backing Off: $isBackingOff
            - Active Recognizer: ${if (activeRecognizer != null) "exists" else "null"}
        """.trimIndent()
        
        android.util.Log.d(TAG, diagnostics)
        return diagnostics
    }

    private fun hasRecordPermission(): Boolean {
        val osPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!osPerm) return false
        // Also check AppOps for MIUI devices
        return AppOpsUtils.isMicrophoneAppOpsAllowed(context)
    }
    
    /**
     * Play a short beep sound (optional - safe no-op if not implemented)
     */
    fun playBeep() {
        // Optional: Implement beep sound
        // For now, this is a safe no-op
        android.util.Log.d(TAG, "Beep requested (not implemented)")
    }
    
    /**
     * Safe beep method (alias for playBeep)
     */
    fun playBeepSafe() {
        playBeep()
    }
    
    /**
     * Get friendly error text for STT failures
     */
    fun friendlyErrorText(): String {
        return "I couldn't hear you clearly. Please try again."
    }
}

