package com.geetha.geetha

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import java.util.*

class TTSHelper(private val context: Context) {
    
    private var textToSpeech: TextToSpeech? = null
    private var isInitialized = false
    
    companion object {
        private val LANGUAGE_CODES = mapOf(
            TranslationHelper.ENGLISH to Locale.US,
            TranslationHelper.HINDI to Locale("hi"),
            TranslationHelper.TELUGU to Locale("te"),
            TranslationHelper.KANNADA to Locale("kn"),
            TranslationHelper.TAMIL to Locale("ta"),
            TranslationHelper.MALAYALAM to Locale("ml")
        )
    }
    
    init {
        initializeTTS()
    }
    
    private fun initializeTTS() {
        textToSpeech = TextToSpeech(context) { status ->
            isInitialized = status == TextToSpeech.SUCCESS
            if (isInitialized) {
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        // TTS started
                    }
                    
                    override fun onDone(utteranceId: String?) {
                        // TTS completed
                    }
                    
                    override fun onError(utteranceId: String?) {
                        // TTS error
                    }
                })
            }
        }
    }
    
    suspend fun speakText(text: String, languageCode: String): Boolean {
        if (!isInitialized || textToSpeech == null) return false
        
        return suspendCancellableCoroutine { continuation ->
            try {
                val locale = LANGUAGE_CODES[languageCode] ?: Locale.US
                val result = textToSpeech?.setLanguage(locale)
                
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Try to find a similar language or fallback to English
                    val fallbackLocale = when (languageCode) {
                        TranslationHelper.HINDI -> Locale("hi", "IN")
                        TranslationHelper.TELUGU -> Locale("te", "IN")
                        TranslationHelper.KANNADA -> Locale("kn", "IN")
                        TranslationHelper.TAMIL -> Locale("ta", "IN")
                        TranslationHelper.MALAYALAM -> Locale("ml", "IN")
                        else -> Locale.US
                    }
                    
                    val fallbackResult = textToSpeech?.setLanguage(fallbackLocale)
                    if (fallbackResult == TextToSpeech.LANG_MISSING_DATA || fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        // Final fallback to English
                        textToSpeech?.setLanguage(Locale.US)
                    }
                }
                
                textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "utterance_id")
                continuation.resume(true)
                
            } catch (e: Exception) {
                e.printStackTrace()
                continuation.resume(false)
            }
        }
    }
    
    fun stopSpeaking() {
        textToSpeech?.stop()
    }
    
    fun isSpeaking(): Boolean {
        return textToSpeech?.isSpeaking == true
    }
    
    fun setSpeechRate(rate: Float) {
        textToSpeech?.setSpeechRate(rate)
    }
    
    fun setPitch(pitch: Float) {
        textToSpeech?.setPitch(pitch)
    }
    
    fun getAvailableLanguages(): List<String> {
        return textToSpeech?.availableLanguages?.map { it.language } ?: emptyList()
    }
    
    fun close() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        isInitialized = false
    }
} 