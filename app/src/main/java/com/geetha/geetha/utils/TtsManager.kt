package com.geetha.geetha.utils

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.*
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * TTS Manager singleton with queue for safe initialization
 * Handles TTS connection state and queues messages until ready
 */
object TtsManager : TextToSpeech.OnInitListener {
    private const val TAG = "TtsManager"
    
    @Volatile
    private var tts: TextToSpeech? = null
    
    private val queue = ConcurrentLinkedQueue<String>()
    
    @Volatile
    private var ready = false
    
    @Volatile
    private var isInitializing = false
    
    /**
     * Initialize TTS (call once on app start)
     */
    fun init(context: Context) {
        if (tts == null && !isInitializing) {
            isInitializing = true
            try {
                tts = TextToSpeech(context.applicationContext, this)
                Log.d(TAG, "TTS initialization started")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create TextToSpeech", e)
                isInitializing = false
            }
        }
    }
    
    override fun onInit(status: Int) {
        isInitializing = false
        ready = status == TextToSpeech.SUCCESS
        
        if (ready) {
            try {
                tts?.language = Locale.getDefault()
                Log.d(TAG, "TTS initialized successfully")
                
                // Flush queued messages
                while (queue.isNotEmpty()) {
                    val text = queue.poll()
                    if (text != null) {
                        speakInternal(text)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error setting TTS language", e)
                ready = false
            }
        } else {
            Log.e(TAG, "TTS initialization failed with status: $status")
        }
    }
    
    /**
     * Safe speak method - queues if not ready
     */
    fun speakSafe(text: String, langTag: String? = null) {
        try {
            if (text.isBlank()) {
                Log.w(TAG, "speakSafe called with empty text")
                return
            }
            
            if (!ready) {
                Log.d(TAG, "TTS not ready, queuing: '$text'")
                queue.add(text)
                // Try to initialize if not already initializing
                if (tts == null && !isInitializing) {
                    Log.w(TAG, "TTS not initialized - call TtsManager.init(context) first")
                }
                return
            }
            
            speakInternal(text, langTag)
            Log.d(TAG, "speakSafe invoked: '$text'")
        } catch (e: Exception) {
            Log.w(TAG, "speak failed: ${e.message}", e)
        }
    }
    
    /**
     * Internal speak method (assumes TTS is ready)
     */
    private fun speakInternal(text: String, langTag: String? = null) {
        try {
            val locale = langTag?.let { 
                try {
                    Locale.forLanguageTag(it)
                } catch (e: Exception) {
                    Locale.getDefault()
                }
            } ?: Locale.getDefault()
            
            tts?.language = locale
            val result = tts?.speak(
                text,
                TextToSpeech.QUEUE_ADD,
                null,
                UUID.randomUUID().toString()
            )
            
            if (result == TextToSpeech.ERROR) {
                Log.e(TAG, "TTS speak returned ERROR")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in speakInternal", e)
        }
    }
    
    /**
     * Stop speaking
     */
    fun stop() {
        try {
            tts?.stop()
            Log.d(TAG, "TTS stopped")
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping TTS", e)
        }
    }
    
    /**
     * Check if TTS is ready
     */
    fun isReady(): Boolean = ready
    
    /**
     * Shutdown TTS (call in onDestroy)
     */
    fun shutdown() {
        try {
            queue.clear()
            tts?.stop()
            tts?.shutdown()
            tts = null
            ready = false
            isInitializing = false
            Log.d(TAG, "TTS shutdown complete")
        } catch (e: Exception) {
            Log.w(TAG, "Error shutting down TTS", e)
        }
    }
}

