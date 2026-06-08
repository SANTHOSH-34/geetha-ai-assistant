package com.geetha.geetha.utils

import java.util.Locale

/**
 * Language utilities - Map language names to BCP-47 codes
 */
object LanguageUtils {
    
    /**
     * Map of language names to BCP-47 codes
     */
    private val LANGUAGE_MAP = mapOf(
        "english" to "en",
        "hindi" to "hi",
        "telugu" to "te",
        "tamil" to "ta",
        "kannada" to "kn",
        "malayalam" to "ml",
        "bengali" to "bn",
        "gujarati" to "gu",
        "marathi" to "mr",
        "punjabi" to "pa",
        "urdu" to "ur",
        "spanish" to "es",
        "french" to "fr",
        "german" to "de",
        "chinese" to "zh",
        "japanese" to "ja",
        "korean" to "ko"
    )
    
    /**
     * Get BCP-47 code from language name
     */
    fun getLanguageCode(languageName: String): String {
        return LANGUAGE_MAP[languageName.lowercase()] ?: "en"
    }
    
    /**
     * Get Locale from language code
     */
    fun getLocale(langCode: String): Locale {
        return when (langCode.lowercase()) {
            "en" -> Locale.ENGLISH
            "hi" -> Locale("hi", "IN")
            "te" -> Locale("te", "IN")
            "ta" -> Locale("ta", "IN")
            "kn" -> Locale("kn", "IN")
            "ml" -> Locale("ml", "IN")
            "bn" -> Locale("bn", "IN")
            "gu" -> Locale("gu", "IN")
            "mr" -> Locale("mr", "IN")
            "pa" -> Locale("pa", "IN")
            "ur" -> Locale("ur", "PK")
            "es" -> Locale("es", "ES")
            "fr" -> Locale("fr", "FR")
            "de" -> Locale("de", "DE")
            "zh" -> Locale("zh", "CN")
            "ja" -> Locale("ja", "JP")
            "ko" -> Locale("ko", "KR")
            else -> Locale.getDefault()
        }
    }
    
    /**
     * Get language name from code
     */
    fun getLanguageName(langCode: String): String {
        return LANGUAGE_MAP.entries.find { it.value == langCode.lowercase() }?.key?.capitalize() 
            ?: "English"
    }
    
    /**
     * Check if language is supported
     */
    fun isSupported(langCode: String): Boolean {
        return LANGUAGE_MAP.containsValue(langCode.lowercase())
    }
}

