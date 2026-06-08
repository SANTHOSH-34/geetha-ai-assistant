package com.geetha.geetha.controllers

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import com.geetha.geetha.R
import com.geetha.geetha.models.RecognizedResult
import com.geetha.geetha.notification.SettingsNotificationHelper
import com.geetha.geetha.services.IntentRouterV2
import com.geetha.geetha.services.VoiceService
import com.geetha.geetha.utils.AppOpsUtils
import com.geetha.geetha.utils.PermissionHelper
import com.geetha.geetha.utils.PermissionHelperV2
import com.geetha.geetha.utils.SpeechUtils
import com.geetha.geetha.utils.ToastHelper
import com.geetha.geetha.voice.SpeechHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Central controller for Tap-to-Speak button behavior
 * Handles interrupt, permission checks, and STT → IntentRouter flow
 */
class TapController(
    private val activity: ComponentActivity,
    private val voiceService: VoiceService,
    private val intentRouter: IntentRouterV2,
    private val permissionHelper: PermissionHelperV2.InstanceHelper,
    private val scope: CoroutineScope,
    private val getCloudOptIn: () -> Boolean = { false }, // Default to false for privacy
    private val systemSpeechLauncher: androidx.activity.result.ActivityResultLauncher<android.content.Intent>? = null // Optional system speech fallback
) {
    // UI reference for displaying text
    private var detectionResultView: android.widget.TextView? = null
    private val tag = "TapController"
    
    @Volatile
    var currentJob: Job? = null
    
    @Volatile
    var isSpeaking = false
    
    // Prevent multiple recognizers from starting simultaneously
    private val isTapFlowRunning = AtomicBoolean(false)
    
    // SpeechHelper for robust STT
    private var speechHelper: SpeechHelper? = null
    private var permissionHelperNew: PermissionHelper? = null
    
    // Track listening state for UI updates
    @Volatile
    private var isListening = false
    
    init {
        try {
            Log.d(tag, "═══════════════════════════════════════")
            Log.d(tag, "🔧 Initializing TapController...")
            Log.d(tag, "═══════════════════════════════════════")
            
            // Get UI reference for displaying text
            try {
                detectionResultView = activity.findViewById(com.geetha.geetha.R.id.detection_result)
                Log.d(tag, "✅ Detection result TextView found")
            } catch (e: Exception) {
                Log.w(tag, "⚠️ Detection result TextView not found: ${e.message}")
            }
            
            // Initialize SpeechHelper immediately
            try {
                speechHelper = SpeechHelper(activity)
                Log.d(tag, "✅ SpeechHelper initialized successfully")
            } catch (e: Exception) {
                Log.e(tag, "❌ Failed to initialize SpeechHelper: ${e.message}", e)
                // Will try to create on-demand
            }
            
            permissionHelperNew = PermissionHelper(activity) {
                Log.d(tag, "Permission granted callback triggered")
                // After permission granted, check AppOps and start listening
                if (!AppOpsUtils.isMicrophoneAllowed(activity)) {
                    Log.w(tag, "AppOps blocking microphone after permission granted")
                    activity.runOnUiThread {
                        androidx.appcompat.app.AlertDialog.Builder(activity)
                            .setTitle("⚠️ Microphone Blocked by System")
                            .setMessage("Your device (MIUI/OP) is blocking microphone access.\n\n" +
                                "To fix this:\n" +
                                "1. Go to 'Permissions' → 'Microphone' → Tap 'Allow'\n" +
                                "2. Also check: 'App permissions' → 'Permissions' → 'Microphone' → Enable\n" +
                                "3. Return to Geetha and tap the microphone button again")
                            .setPositiveButton("Open Settings") { _, _ ->
                                AppOpsUtils.openAppSettings(activity)
                            }
                            .setNegativeButton("Cancel", null)
                            .show()
                    }
                    return@PermissionHelper
                }
                // Permission and AppOps OK - start listening
                Log.d(tag, "Permission and AppOps OK - starting STT")
                scope.launch {
                    startSttWithSpeechHelper()
                }
            }
            Log.d(tag, "✅ PermissionHelper initialized")
            Log.d(tag, "✅ TapController initialization complete")
        } catch (e: Exception) {
            Log.e(tag, "❌ TapController init failed: ${e.message}", e)
            // Try to create SpeechHelper again on first use
        }
    }
    
    /**
     * Handle microphone button tap
     * Works like Google's tap-to-speak: tap to start, tap again to stop
     */
    fun onMicButtonTap() {
        Log.d(tag, "═══════════════════════════════════════")
        Log.d(tag, "🎤🎤🎤 MIC BUTTON TAPPED 🎤🎤🎤")
        Log.d(tag, "═══════════════════════════════════════")
        
        // If already listening, stop it (Google-style: tap to stop)
        if (isListening || isTapFlowRunning.get()) {
            Log.d(tag, "Stopping listening (tap-to-stop)")
            stopListening()
            return
        }
        
        // Ensure SpeechHelper is initialized
        if (speechHelper == null) {
            Log.w(tag, "⚠️ SpeechHelper is null - initializing now...")
            try {
                speechHelper = SpeechHelper(activity)
                Log.d(tag, "✅ SpeechHelper created on-demand")
            } catch (e: Exception) {
                Log.e(tag, "❌ Failed to create SpeechHelper: ${e.message}", e)
                activity.runOnUiThread {
                    ToastHelper.show(activity, "Speech recognition not available. Please restart the app.")
                }
                return
            }
        }
        
        Log.d(tag, "State check: isSpeaking=$isSpeaking, voiceState=${voiceService.getState()}")
        Log.d(tag, "SpeechHelper status: ${if (speechHelper != null) "ready" else "NULL"}")
        
        // Launch in scope with proper error handling
        scope.launch(Dispatchers.Main) {
            try {
                // If TTS speaking -> interrupt and start listening
                if (isSpeaking || voiceService.getState() == VoiceService.VoiceState.SPEAKING) {
                    Log.d(tag, "Interrupting TTS to start listening")
                    try {
                        voiceService.stopSpeaking()
                        currentJob?.cancel()
                        delay(250) // Brief delay for TTS to stop
                    } catch (e: Exception) {
                        Log.w(tag, "Error stopping TTS", e)
                    }
                    startListenFlow()
                    return@launch
                }
                
                // Not speaking -> start listening
                Log.d(tag, "Starting listen flow from mic button tap")
                startListenFlow()
            } catch (e: CancellationException) {
                Log.d(tag, "TapController cancelled: ${e.message}")
                isTapFlowRunning.set(false)
            } catch (e: Exception) {
                Log.e(tag, "❌ TapController error", e)
                e.printStackTrace() // Print full stack trace
                isTapFlowRunning.set(false)
                activity.runOnUiThread {
                    try {
                        ToastHelper.show(activity, "Error: ${e.message?.take(50) ?: "Unknown error"}")
                    } catch (uiError: Exception) {
                        Log.e(tag, "Failed to show error toast", uiError)
                    }
                }
                try {
                    voiceService.speak("Sorry, an error occurred. Please try again.", "en-IN")
                } catch (speakError: Exception) {
                    Log.e(tag, "Failed to speak error message", speakError)
                }
            }
        }
    }
    
    private suspend fun startListenFlow() {
        if (!isTapFlowRunning.compareAndSet(false, true)) {
            Log.w(tag, "⚠️ Tap flow already running - skipping duplicate start")
            return
        }
        
        try {
            Log.d(tag, "═══════════════════════════════════════")
            Log.d(tag, "🚀 Starting listen flow...")
            Log.d(tag, "═══════════════════════════════════════")
            
            // Quick permission check first (non-blocking)
            val osPerm = PermissionHelperV2.isMicrophonePermissionGranted(activity)
            val appOps = AppOpsUtils.isMicrophoneAllowed(activity)
            Log.d(tag, "Quick check: OSPerm=$osPerm AppOps=$appOps")
            
            if (!osPerm) {
                Log.w(tag, "⚠️ Microphone permission not granted - requesting...")
                activity.runOnUiThread {
                    permissionHelperNew?.request()
                }
                isTapFlowRunning.set(false)
                return
            }
            
            // Final AppOps check (MIUI special handling)
            if (!appOps) {
                Log.w(tag, "⚠️ AppOps RECORD_AUDIO not allowed (MIUI issue)")
                activity.runOnUiThread {
                    androidx.appcompat.app.AlertDialog.Builder(activity)
                        .setTitle("⚠️ Microphone Blocked by System")
                        .setMessage("Your device (MIUI/OP) is blocking microphone access even though permission is granted.\n\n" +
                            "To fix this:\n\n" +
                            "1. Tap 'Open Settings' below\n" +
                            "2. Go to 'Permissions' → 'Microphone' → Tap 'Allow'\n" +
                            "3. Also check: 'App permissions' → 'Permissions' → 'Microphone' → Enable\n" +
                            "4. Return to Geetha and tap the microphone button again\n\n" +
                            "This is a common issue on MIUI/OPPO devices.")
                        .setPositiveButton("Open Settings") { _, _ ->
                            AppOpsUtils.openAppSettings(activity)
                        }
                        .setNegativeButton("Cancel") { _, _ -> }
                        .setCancelable(false)
                        .show()
                }
                ToastHelper.show(activity, "Microphone blocked by system. Opening settings...")
                isTapFlowRunning.set(false)
                return
            }
            
            Log.d(tag, "✅ All permission checks passed - proceeding to start listening")
            
            // Ensure SpeechHelper is initialized
            if (speechHelper == null) {
                try {
                    speechHelper = SpeechHelper(activity)
                    Log.d(tag, "✅ SpeechHelper created on-demand")
                } catch (e: Exception) {
                    Log.e(tag, "Failed to create SpeechHelper", e)
                    startSttWithVoiceService()
                    return
                }
            }
            
            // Use SpeechHelper (robust implementation)
            startSttWithSpeechHelper()
        } catch (e: Exception) {
            Log.e(tag, "startListenFlow error", e)
            isTapFlowRunning.set(false)
            activity.runOnUiThread {
                try {
                    ToastHelper.show(activity, "Error starting speech recognition")
                } catch (uiError: Exception) {
                    Log.e(tag, "Failed to show error toast", uiError)
                }
            }
            try {
                voiceService.speak("Sorry, an error occurred. Please try again.", "en-IN")
            } catch (speakError: Exception) {
                Log.e(tag, "Failed to speak error message", speakError)
            }
        }
    }
    
    /**
     * Start STT using SpeechHelper (new robust implementation)
     * Runs on background thread to avoid blocking camera preview
     */
    private suspend fun startSttWithSpeechHelper() {
        // Haptic feedback (quick, non-blocking)
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = activity.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager?
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                activity.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    it.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    it.vibrate(60)
                }
            }
        } catch (e: Exception) {
            Log.w(tag, "Vibration failed: ${e.message}")
        }
        
        // Play beep (if available) - non-blocking
        try {
            voiceService.playBeepSafe()
            Log.d(tag, "✅ Beep played")
        } catch (e: Exception) {
            Log.d(tag, "Beep not available: ${e.message}")
        }
        
        // Show "Listening..." feedback (quick toast, non-blocking)
        ToastHelper.show(activity, "Listening...")
        
        // Start STT using SpeechHelper
        // Note: SpeechRecognizer.startListening() must be called on main thread
        // But we'll do it quickly and move heavy work off main thread
        currentJob = scope.launch(Dispatchers.Main.immediate) {
            isSpeaking = false
            
            Log.d(tag, "═══════════════════════════════════════")
            Log.d(tag, "🎤 Starting SpeechHelper.listenOnce()")
            Log.d(tag, "═══════════════════════════════════════")
            
            var recognized: RecognizedResult? = null
            var errorOccurred = false
            val resultMutex = java.util.concurrent.locks.ReentrantLock()
            val resultCondition = resultMutex.newCondition()
            
            // Start listening (this will handle AppOps internally)
            // Must call on main thread for SpeechRecognizer
            if (speechHelper == null) {
                Log.e(tag, "❌ SpeechHelper is null - cannot start listening")
                errorOccurred = true
                resultMutex.lock()
                try {
                    resultCondition.signal()
                } finally {
                    resultMutex.unlock()
                }
                return@launch
            }
            
            Log.d(tag, "Calling speechHelper.startListening() on main thread...")
            
            // Don't update button yet - wait for onReadyForSpeech to confirm it's actually listening
            var listeningStarted = false
            
            speechHelper?.startListening(object : SpeechHelper.Callback {
                override fun onReadyForSpeech() {
                    Log.d(tag, "═══════════════════════════════════════")
                    Log.d(tag, "✅ SpeechHelper: onReadyForSpeech - microphone is ready!")
                    Log.d(tag, "═══════════════════════════════════════")
                    
                    // NOW update button to show listening state (red, like Google)
                    listeningStarted = true
                    updateMicButtonState(true)
                    
                    // Show "Listening..." on screen
                    updateDetectionResult("Listening...")
                    
                    // Update UI - we're already on main thread
                    ToastHelper.show(activity, "Listening...")
                }
                
                override fun onBeginningOfSpeech() {
                    Log.d(tag, "🎤 User started speaking - audio detected!")
                }
                
                override fun onPartialResult(text: String) {
                    Log.d(tag, "📝 Real-time partial result: '$text'")
                    // Show partial results on screen in real-time (Google-style)
                    if (text.isNotBlank() && text.length > 3) {
                        // Only show if meaningful (avoid showing single words)
                        updateDetectionResult("You: $text\n\nListening...")
                    }
                }
                
                override fun onResult(text: String, confidence: Float) {
                    Log.d(tag, "═══════════════════════════════════════")
                    Log.d(tag, "✅ SpeechHelper: onResult: text='$text' conf=$confidence")
                    Log.d(tag, "═══════════════════════════════════════")
                    
                    // Show recognized text on screen immediately
                    updateDetectionResult("You: $text")
                    
                    // Reset button state immediately when we get a result
                    updateMicButtonState(false)
                    
                    resultMutex.lock()
                    try {
                        recognized = RecognizedResult(text, "en", confidence)
                        errorOccurred = false // Clear any error flag since we got a result
                        resultCondition.signal()
                        Log.d(tag, "✅ Result set and condition signaled: '$text'")
                    } finally {
                        resultMutex.unlock()
                    }
                    
                    // IMMEDIATELY process the result - don't wait for the timeout loop
                    if (text.isNotBlank()) {
                        Log.d(tag, "🚀 Immediately processing recognized text: '$text'")
                        scope.launch(Dispatchers.Main) {
                            try {
                                handleRecognizedText(RecognizedResult(text, "en", confidence))
                            } catch (e: Exception) {
                                Log.e(tag, "❌ Error in immediate handleRecognizedText: ${e.message}", e)
                                e.printStackTrace()
                            }
                        }
                    }
                }
                
                override fun onError(message: String, code: Int) {
                    Log.e(tag, "═══════════════════════════════════════")
                    Log.e(tag, "❌ SpeechHelper: onError: $message (code=$code)")
                    Log.e(tag, "═══════════════════════════════════════")
                    
                    // Reset button state
                    updateMicButtonState(false)
                    
                    resultMutex.lock()
                    try {
                        errorOccurred = true
                        resultCondition.signal()
                    } finally {
                        resultMutex.unlock()
                    }
                    
                    // Update UI - we're already on main thread
                    ToastHelper.show(activity, "Couldn't hear you — try again")
                    
                    // For permission errors, try system speech fallback
                    if (code == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        triggerSystemSpeechFallback()
                    } else {
                        // Speak error on background to avoid blocking
                        scope.launch(Dispatchers.Default) {
                            try {
                                voiceService.speak("I couldn't hear you. Please try again.", "en-IN")
                            } catch (e: Exception) {
                                Log.e(tag, "Failed to speak error message", e)
                            }
                        }
                    }
                }
            })
            
            // Wait for result (with timeout - 15 seconds max)
            // Switch to IO thread for waiting (non-blocking for UI)
            withContext(Dispatchers.IO) {
                resultMutex.lock()
                try {
                    var waitCount = 0
                    while (recognized == null && !errorOccurred && waitCount < 150) {
                        resultCondition.await(100, java.util.concurrent.TimeUnit.MILLISECONDS)
                        waitCount++
                    }
                } finally {
                    resultMutex.unlock()
                }
            }
            
            // Stop listening if still active
            try {
                speechHelper?.stopListening()
            } catch (e: Exception) {
                Log.w(tag, "Error stopping SpeechHelper", e)
            }
            
            // Reset button state only if we actually started listening
            if (listeningStarted) {
                updateMicButtonState(false)
            }
            isTapFlowRunning.set(false)
            
            // Handle result (already on main thread)
            // Check if result was already processed (to avoid double processing)
            val alreadyProcessed = recognized != null && isTapFlowRunning.get() == false
            
            if (recognized != null && !alreadyProcessed) {
                Log.d(tag, "📝 Processing recognized text from wait loop: '${recognized!!.text}'")
                handleRecognizedText(recognized!!)
            } else if (recognized == null && !errorOccurred) {
                Log.w(tag, "⚠️ SpeechHelper timeout - no result after 15 seconds")
                ToastHelper.show(activity, "Speech recognition timeout")
                try {
                    voiceService.speak("I didn't hear anything. Please try again.", "en-IN")
                } catch (e: Exception) {
                    Log.e(tag, "Failed to speak timeout message", e)
                }
            } else if (alreadyProcessed) {
                Log.d(tag, "✅ Result already processed, skipping duplicate call")
            }
        }
    }
    
    /**
     * Stop listening (called when user taps button again)
     */
    private fun stopListening() {
        Log.d(tag, "Stopping listening...")
        isListening = false
        isTapFlowRunning.set(false)
        currentJob?.cancel()
        try {
            speechHelper?.stopListening()
        } catch (e: Exception) {
            Log.w(tag, "Error stopping SpeechHelper", e)
        }
        updateMicButtonState(false)
        updateDetectionResult("Stopped listening")
        ToastHelper.show(activity, "Stopped listening")
    }
    
    /**
     * Update microphone button visual state (like Google's - red when listening)
     */
    private fun updateMicButtonState(listening: Boolean) {
        isListening = listening
        activity.runOnUiThread {
            try {
                val micButton = activity.findViewById<Button>(R.id.microphone_btn)
                if (micButton != null) {
                    if (listening) {
                        // Red background when listening (like Google)
                        micButton.setBackgroundResource(R.drawable.circle_button_red)
                        micButton.alpha = 1.0f
                        Log.d(tag, "✅ Button updated to RED (listening)")
                    } else {
                        // Black background when not listening
                        micButton.setBackgroundResource(R.drawable.circle_button_black)
                        micButton.alpha = 1.0f
                        Log.d(tag, "✅ Button updated to BLACK (not listening)")
                    }
                } else {
                    Log.w(tag, "⚠️ Microphone button not found in layout")
                }
            } catch (e: Exception) {
                Log.w(tag, "Failed to update mic button state: ${e.message}", e)
            }
        }
    }
    
    /**
     * Handle recognized text - route to IntentRouter and speak response
     * Optimized for fast response - app opening is immediate, Serper/LLM runs async
     */
    private suspend fun handleRecognizedText(recognized: RecognizedResult) {
        Log.d(tag, "═══════════════════════════════════════")
        Log.d(tag, "📝 STT result: text='${recognized.text}' lang='${recognized.langCode}' conf=${recognized.confidence}")
        Log.d(tag, "═══════════════════════════════════════")
        
        if (recognized.text.isBlank()) {
            Log.w(tag, "⚠️ Empty result - no text recognized")
            updateDetectionResult("I didn't hear anything. Please try again.")
            try {
                voiceService.speak("I didn't hear anything. Please try again.", recognized.langCode)
            } catch (e: Exception) {
                Log.e(tag, "Failed to speak error message", e)
            }
            isTapFlowRunning.set(false)
            return
        }
        
        if (recognized.confidence < 0.1f) {
            Log.w(tag, "⚠️ Low confidence (${recognized.confidence}) but proceeding anyway")
        }
        
        // Show "Processing..." immediately
        updateDetectionResult("You: ${recognized.text}\n\nProcessing...")
        
        // Route recognized text to IntentRouter (works in both active and passive mode)
        // Run on IO thread to avoid blocking, but update UI on main thread
        val handleJob = scope.launch(Dispatchers.IO) {
            try {
                Log.d(tag, "🚀 Routing to IntentRouter: '${recognized.text}'")
                
                // Show processing status
                withContext(Dispatchers.Main) {
                    updateDetectionResult("You: ${recognized.text}\n\nSearching for answer...")
                }
                
                val reply = intentRouter.handleRecognizedText(recognized)
                Log.d(tag, "✅ IntentRouter completed - response length: ${reply.text.length} chars")
                Log.d(tag, "   Response preview: '${reply.text.take(100)}${if (reply.text.length > 100) "..." else ""}'")
                
                // Update UI on main thread
                withContext(Dispatchers.Main) {
                    // Show answer on screen
                    val displayText = if (reply.text.isNotBlank()) {
                        "You: ${recognized.text}\n\nGeetha: ${reply.text}"
                    } else {
                        "You: ${recognized.text}\n\nGeetha: I couldn't process that. Please try again."
                    }
                    updateDetectionResult(displayText)
                }
                
                // Handle actions that don't need TTS (app launches, YouTube, etc.)
                if (reply.text.contains("Opening") || reply.text.contains("Playing") || 
                    reply.text.contains("Searching") || reply.text.contains("Starting") ||
                    reply.text.contains("Launching")) {
                    // Action was taken (app opened, YouTube launched, etc.) - show on screen, speak briefly
                    Log.d(tag, "✅ Action completed: ${reply.text}")
                    if (reply.text.isNotBlank() && !reply.text.contains("not available") && !reply.text.contains("could not")) {
                        // Speak confirmation briefly (non-blocking)
                        scope.launch(Dispatchers.Default) {
                            try {
                                isSpeaking = true
                                voiceService.speak(reply.text, reply.langCode, interruptible = true)
                                isSpeaking = false
                            } catch (e: Exception) {
                                Log.e(tag, "Failed to speak confirmation", e)
                            }
                        }
                    }
                } else if (reply.text.isNotBlank() && reply.text.length > 5) {
                    // Normal response - show on screen and speak it (non-blocking)
                    scope.launch(Dispatchers.Default) {
                        try {
                            isSpeaking = true
                            voiceService.speak(reply.text, reply.langCode, interruptible = true)
                            isSpeaking = false
                        } catch (e: Exception) {
                            Log.e(tag, "Failed to speak response", e)
                        }
                    }
                } else {
                    Log.w(tag, "Empty or invalid response from IntentRouter")
                    withContext(Dispatchers.Main) {
                        updateDetectionResult("You: ${recognized.text}\n\nGeetha: I couldn't process that. Please try again or check your internet connection.")
                    }
                    scope.launch(Dispatchers.Default) {
                        try {
                            voiceService.speak("I couldn't process that. Please try again.", recognized.langCode)
                        } catch (e: Exception) {
                            Log.e(tag, "Failed to speak error", e)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(tag, "❌ IntentRouter error", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    updateDetectionResult("You: ${recognized.text}\n\nGeetha: Error - ${e.message ?: "Unknown error"}")
                }
                scope.launch(Dispatchers.Default) {
                    try {
                        voiceService.speak("I couldn't process your request. Please try again.", recognized.langCode)
                    } catch (speakError: Exception) {
                        Log.e(tag, "Failed to speak error message", speakError)
                    }
                }
            } finally {
                isTapFlowRunning.set(false)
            }
        }
        
        currentJob = handleJob
        // Don't wait for job - let it run async for faster response
    }
    
    /**
     * Update detection result TextView on screen
     * Handles long text by truncating if needed
     */
    private fun updateDetectionResult(text: String) {
        activity.runOnUiThread {
            try {
                // Truncate very long text to prevent UI issues (keep first 500 chars)
                val displayText = if (text.length > 500) {
                    text.take(500) + "..."
                } else {
                    text
                }
                
                detectionResultView?.text = displayText
                Log.d(tag, "✅ Updated detection result: ${displayText.take(50)}...")
            } catch (e: Exception) {
                Log.w(tag, "Failed to update detection result: ${e.message}")
            }
        }
    }
    
    /**
     * Fallback: Start STT using VoiceService (legacy)
     */
    private suspend fun startSttWithVoiceService() {
        // Haptic feedback
        activity.runOnUiThread {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vibratorManager = activity.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager?
                    vibratorManager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    activity.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator?.let {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        it.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        it.vibrate(60)
                    }
                }
            } catch (e: Exception) {
                Log.w(tag, "Vibration failed: ${e.message}")
            }
        }
        
        // Play beep (if available)
        try {
            voiceService.playBeepSafe()
        } catch (e: Exception) {
            Log.d(tag, "Beep not available: ${e.message}")
        }
        
        // Start STT and route result
        currentJob = scope.launch {
            isSpeaking = false
            
            val recognized = try {
                Log.d(tag, "Starting VoiceService.listenOnce()")
                voiceService.listenOnce(
                    preferredLang = null,
                    timeoutMs = 15_000L,
                    cloudOptIn = getCloudOptIn()
                )
            } catch (e: Exception) {
                Log.e(tag, "VoiceService.listenOnce failed", e)
                activity.runOnUiThread {
                    ToastHelper.show(activity, "Speech recognition failed: ${e.message}")
                }
                isTapFlowRunning.set(false)
                return@launch
            }
            
            Log.d(tag, "STT result: text='${recognized.text}' lang='${recognized.langCode}' conf=${recognized.confidence}")
            
            if (recognized.text.isBlank() || recognized.confidence < 0.1f) {
                Log.w(tag, "Low confidence or empty result")
                voiceService.speak("I didn't hear anything clearly. Please speak again.", recognized.langCode)
                isTapFlowRunning.set(false)
                return@launch
            }
            
            handleRecognizedText(recognized)
        }
    }
    
    /**
     * Cancel current operation
     */
    fun cancel() {
        Log.d(tag, "Cancelling current operation")
        currentJob?.cancel()
        voiceService.stopSpeaking()
        isSpeaking = false
    }
    
    /**
     * Trigger system speech recognition activity as fallback
     */
    private fun triggerSystemSpeechFallback() {
        if (systemSpeechLauncher == null) {
            Log.w(tag, "System speech launcher not available")
            ToastHelper.show(activity, "Speech recognition unavailable. Please check microphone permission in settings.")
            return
        }
        
        try {
            val intent = SpeechUtils.newRecognizerIntent(null)
            systemSpeechLauncher.launch(intent)
            Log.d(tag, "System speech activity launched as fallback")
            ToastHelper.show(activity, "Using system speech recognition...")
        } catch (e: Exception) {
            Log.e(tag, "Failed to launch system speech activity", e)
            ToastHelper.show(activity, "Speech recognition unavailable. Please check microphone permission.")
        }
    }
    
    /**
     * Shutdown TapController (cleanup)
     */
    fun shutdown() {
        Log.d(tag, "Shutting down TapController")
        speechHelper?.destroy()
        scope.cancel()
        cancel()
    }
}

