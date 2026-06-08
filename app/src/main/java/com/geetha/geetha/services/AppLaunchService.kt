package com.geetha.geetha.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * App Launch Service - Discover and launch apps
 */
class AppLaunchService(
    private val context: Context,
    private val tts: TextToSpeech
) {
    companion object {
        private const val TAG = "AppLaunchService"
    }
    
    private var appsCache: Map<String, String>? = null // name -> package
    
    /**
     * Open app by name (fuzzy match)
     */
    suspend fun openApp(appName: String, lang: String): com.geetha.geetha.models.ResponseResult {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "═══════════════════════════════════════")
                Log.d(TAG, "🔍 Looking for app: '$appName'")
                Log.d(TAG, "═══════════════════════════════════════")
                
                val apps = getInstalledApps()
                val appNameLower = appName.lowercase().trim()
                
                Log.d(TAG, "Searching through ${apps.size} installed apps...")
                
                // Try exact match first (case-insensitive)
                var match = apps.entries.firstOrNull { (name, _) ->
                    name.lowercase() == appNameLower
                }
                
                // If no exact match, try startsWith match
                if (match == null) {
                    Log.d(TAG, "No exact match, trying startsWith match...")
                    match = apps.entries.firstOrNull { (name, _) ->
                        name.lowercase().startsWith(appNameLower) ||
                        appNameLower.startsWith(name.lowercase())
                    }
                }
                
                // If no match, try contains match
                if (match == null) {
                    Log.d(TAG, "No startsWith match, trying contains match...")
                    match = apps.entries.firstOrNull { (name, _) ->
                        name.lowercase().contains(appNameLower) || 
                        appNameLower.contains(name.lowercase())
                    }
                }
                
                // If still no match, try partial word matching (more aggressive)
                if (match == null) {
                    Log.d(TAG, "No contains match, trying partial word matching...")
                    val appNameWords = appNameLower.split("\\s+".toRegex()).filter { it.length > 2 }
                    if (appNameWords.isNotEmpty()) {
                        match = apps.entries.firstOrNull { (name, _) ->
                            val nameLower = name.lowercase()
                            // Check if any word from query matches any word in app name
                            appNameWords.any { word ->
                                nameLower.contains(word) || nameLower.split("\\s+".toRegex()).any { nameWord ->
                                    nameWord.contains(word) || word.contains(nameWord)
                                }
                            }
                        }
                    }
                }
                
                // Last resort: try single character matching for very short queries
                if (match == null && appNameLower.length >= 3) {
                    Log.d(TAG, "No word match, trying substring matching...")
                    match = apps.entries.firstOrNull { (name, _) ->
                        val nameLower = name.lowercase()
                        // Check if query is a substring of app name or vice versa
                        nameLower.contains(appNameLower) || appNameLower.contains(nameLower)
                    }
                }
                
                if (match == null) {
                    Log.w(TAG, "❌ App not found: '$appName'")
                    // Try Play Store
                    return@withContext openPlayStore(appName, lang)
                }
                
                val packageName = match.value
                val displayName = match.key
                Log.d(TAG, "✅ Found app: '$displayName' (package: $packageName)")
                
                val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                
                if (intent != null) {
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    context.startActivity(intent)
                    Log.d(TAG, "✅ Successfully opened app: $displayName")
                    com.geetha.geetha.models.ResponseResult("Opening $displayName", lang)
                } else {
                    Log.w(TAG, "⚠️ No launch intent for package: $packageName")
                    openPlayStore(appName, lang)
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error opening app: ${e.message}", e)
                com.geetha.geetha.models.ResponseResult(
                    "Could not open app: ${e.message}",
                    lang,
                    success = false
                )
            }
        }
    }
    
    /**
     * Get installed apps
     */
    private suspend fun getInstalledApps(): Map<String, String> {
        if (appsCache != null) {
            return appsCache!!
        }
        
        val apps = mutableMapOf<String, String>()
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        
        val resolveInfos: List<ResolveInfo> = pm.queryIntentActivities(intent, 0)
        
        for (info in resolveInfos) {
            val packageName = info.activityInfo.packageName
            val label = info.loadLabel(pm).toString()
            // Store both exact name and lowercase version for better matching
            apps[label] = packageName
            // Also store lowercase version for case-insensitive matching
            if (label.lowercase() != label) {
                apps[label.lowercase()] = packageName
            }
        }
        
        appsCache = apps
        Log.d(TAG, "Found ${apps.size} installed apps (including lowercase variants)")
        Log.d(TAG, "Sample apps: ${apps.keys.take(10).joinToString(", ")}")
        return apps
    }
    
    /**
     * Open Play Store for app
     */
    private fun openPlayStore(appName: String, lang: String): com.geetha.geetha.models.ResponseResult {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("market://search?q=$appName")
                setPackage("com.android.vending")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return com.geetha.geetha.models.ResponseResult("Opening Play Store for $appName", lang)
        } catch (e: Exception) {
            // Fallback to browser
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("https://play.google.com/store/search?q=$appName")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                return com.geetha.geetha.models.ResponseResult("Opening Play Store in browser", lang)
            } catch (e2: Exception) {
                return com.geetha.geetha.models.ResponseResult(
                    "Could not open Play Store",
                    lang,
                    success = false
                )
            }
        }
    }
}

