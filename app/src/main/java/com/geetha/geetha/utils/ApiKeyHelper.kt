package com.geetha.geetha.utils

import android.content.Context
import android.content.SharedPreferences
import com.geetha.geetha.BuildConfig

object ApiKeyHelper {
    private const val PREFS_NAME = "GeethaSettings"
    
    fun getOpenAIKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedKey = prefs.getString("openai_api_key", "") ?: ""
        
        // Check if saved key is valid (not blank and not placeholder)
        if (savedKey.isNotBlank() && savedKey != "your_openai_api_key_here" && savedKey.trim().isNotEmpty()) {
            android.util.Log.d("ApiKeyHelper", "✅ Using OpenAI key from Settings (length: ${savedKey.length}, starts with: ${savedKey.take(3)})")
            return savedKey.trim()
        }
        
        // Fallback to BuildConfig
        val buildKey = BuildConfig.OPENAI_API_KEY
        if (buildKey.isNotBlank() && buildKey != "your_openai_api_key_here" && buildKey.trim().isNotEmpty()) {
            android.util.Log.d("ApiKeyHelper", "✅ Using OpenAI key from BuildConfig (length: ${buildKey.length})")
            return buildKey.trim()
        }
        
        android.util.Log.w("ApiKeyHelper", "❌ No OpenAI key found - Settings: '${savedKey.take(10)}...', BuildConfig: '${buildKey.take(10)}...'")
        return ""
    }
    
    fun getBingSearchKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedKey = prefs.getString("bing_search_key", "") ?: ""
        return if (savedKey.isNotBlank()) {
            savedKey
        } else {
            val buildKey = BuildConfig.BING_SEARCH_KEY
            if (buildKey.isNotBlank() && buildKey != "your_bing_search_key_here") {
                buildKey
            } else {
                ""
            }
        }
    }
    
    fun getGoogleSearchKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedKey = prefs.getString("google_search_key", "") ?: ""
        
        // Check if saved key is valid (not blank and not placeholder)
        if (savedKey.isNotBlank() && savedKey != "your_google_search_key_here" && savedKey.trim().isNotEmpty()) {
            android.util.Log.d("ApiKeyHelper", "✅ Using Google Search key from Settings (length: ${savedKey.length})")
            return savedKey.trim()
        }
        
        // Fallback to BuildConfig
        val buildKey = BuildConfig.GOOGLE_SEARCH_KEY
        if (buildKey.isNotBlank() && buildKey != "your_google_search_key_here" && buildKey.trim().isNotEmpty()) {
            android.util.Log.d("ApiKeyHelper", "✅ Using Google Search key from BuildConfig (length: ${buildKey.length})")
            return buildKey.trim()
        }
        
        android.util.Log.w("ApiKeyHelper", "❌ No Google Search key found - Settings: '${savedKey.take(10)}...', BuildConfig: '${buildKey.take(10)}...'")
        return ""
    }
    
    fun getGoogleSearchEngineId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedKey = prefs.getString("google_search_engine_id", "") ?: ""
        
        // Check if saved key is valid (not blank and not placeholder)
        if (savedKey.isNotBlank() && savedKey != "your_search_engine_id_here" && savedKey.trim().isNotEmpty()) {
            android.util.Log.d("ApiKeyHelper", "✅ Using Google CSE ID from Settings (length: ${savedKey.length})")
            return savedKey.trim()
        }
        
        // Fallback to BuildConfig
        val buildKey = BuildConfig.GOOGLE_SEARCH_ENGINE_ID
        if (buildKey.isNotBlank() && buildKey != "your_search_engine_id_here" && buildKey.trim().isNotEmpty()) {
            android.util.Log.d("ApiKeyHelper", "✅ Using Google CSE ID from BuildConfig (length: ${buildKey.length})")
            return buildKey.trim()
        }
        
        android.util.Log.w("ApiKeyHelper", "❌ No Google CSE ID found - Settings: '${savedKey.take(10)}...', BuildConfig: '${buildKey.take(10)}...'")
        return ""
    }
}

