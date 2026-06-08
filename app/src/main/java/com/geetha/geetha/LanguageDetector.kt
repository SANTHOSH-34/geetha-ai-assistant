package com.geetha.geetha

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LanguageDetector(private val context: Context) {
    
    companion object {
        private val SUPPORTED_LANGUAGES = setOf("en", "hi", "te", "kn", "ta", "ml")
        private val LANGUAGE_NAMES = mapOf(
            "en" to "English",
            "hi" to "Hindi", 
            "te" to "Telugu",
            "kn" to "Kannada",
            "ta" to "Tamil",
            "ml" to "Malayalam"
        )
    }
    
    fun detectLanguage(text: String): String {
        // Enhanced language detection based on character sets
        // This is a simplified version - in production, use ML Kit Language Identification
        return when {
            text.matches(Regex(".*[\\u0C00-\\u0C7F].*")) -> "te" // Telugu
            text.matches(Regex(".*[\\u0C80-\\u0CFF].*")) -> "kn" // Kannada
            text.matches(Regex(".*[\\u0B80-\\u0BFF].*")) -> "ta" // Tamil
            text.matches(Regex(".*[\\u0D00-\\u0D7F].*")) -> "ml" // Malayalam
            text.matches(Regex(".*[\\u0900-\\u097F].*")) -> "hi" // Hindi
            text.matches(Regex(".*[\\u0980-\\u09FF].*")) -> "bn" // Bengali (fallback to Hindi)
            text.matches(Regex(".*[\\u0A00-\\u0A7F].*")) -> "pa" // Punjabi (fallback to Hindi)
            text.matches(Regex(".*[\\u0A80-\\u0AFF].*")) -> "gu" // Gujarati (fallback to Hindi)
            text.matches(Regex(".*[\\u0B00-\\u0B7F].*")) -> "or" // Odia (fallback to Hindi)
            else -> "en" // Default to English
        }
    }
    
    fun getLanguageName(languageCode: String): String {
        return LANGUAGE_NAMES[languageCode] ?: "Unknown"
    }
    
    fun isSupportedLanguage(languageCode: String): Boolean {
        return SUPPORTED_LANGUAGES.contains(languageCode)
    }
    
    fun close() {
        // No cleanup needed for simplified version
    }
}
