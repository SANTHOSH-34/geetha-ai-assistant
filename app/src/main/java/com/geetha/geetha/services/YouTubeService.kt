package com.geetha.geetha.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.geetha.geetha.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * YouTube Service - Search and play videos
 */
class YouTubeService(private val context: Context) {
    companion object {
        private const val TAG = "YouTubeService"
    }
    
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
    
    /**
     * Play song/video on YouTube
     */
    suspend fun playSong(query: String, lang: String): com.geetha.geetha.models.ResponseResult {
        return withContext(Dispatchers.IO) {
            try {
                // Try YouTube API first if key available
                val youtubeKey = BuildConfig.YOUTUBE_API_KEY
                if (youtubeKey.isNotBlank() && youtubeKey != "your_youtube_api_key_here") {
                    val videoId = searchYouTubeAPI(query, youtubeKey)
                    if (videoId != null) {
                        return@withContext openYouTubeVideo(videoId, lang)
                    }
                }
                
                // Fallback: Open YouTube app with search
                return@withContext openYouTubeSearch(query, lang)
            } catch (e: Exception) {
                Log.e(TAG, "YouTube error: ${e.message}", e)
                com.geetha.geetha.models.ResponseResult(
                    "Could not play on YouTube: ${e.message}",
                    lang,
                    success = false
                )
            }
        }
    }
    
    /**
     * Search YouTube using API
     */
    private suspend fun searchYouTubeAPI(query: String, apiKey: String): String? {
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.googleapis.com/youtube/v3/search?part=snippet&q=$encodedQuery&type=video&maxResults=1&key=$apiKey"
            
            val request = Request.Builder().url(url).get().build()
            val response = httpClient.newCall(request).execute()
            
            if (!response.isSuccessful) {
                return null
            }
            
            val body = response.body?.string() ?: return null
            val json = org.json.JSONObject(body)
            val items = json.getJSONArray("items")
            
            if (items.length() > 0) {
                val firstItem = items.getJSONObject(0)
                val id = firstItem.getJSONObject("id")
                return id.getString("videoId")
            }
        } catch (e: Exception) {
            Log.e(TAG, "YouTube API search failed: ${e.message}", e)
        }
        return null
    }
    
    /**
     * Open YouTube video by ID - tries multiple methods to ensure it plays IMMEDIATELY
     */
    private fun openYouTubeVideo(videoId: String, lang: String): com.geetha.geetha.models.ResponseResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🎵 Opening YouTube video: $videoId")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // Try multiple YouTube URL formats to ensure it opens and plays IMMEDIATELY
        val formats = listOf(
            "vnd.youtube:$videoId?autoplay=1",  // YouTube app deep link with autoplay
            "https://www.youtube.com/watch?v=$videoId&autoplay=1",  // Web URL with autoplay
            "vnd.youtube:$videoId",  // YouTube app deep link
            "https://www.youtube.com/watch?v=$videoId",  // Web URL
            "https://youtu.be/$videoId"  // Short URL
        )
        
        for (format in formats) {
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse(format)
                    setPackage("com.google.android.youtube")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("force_fullscreen", true)
                    putExtra("autoplay", true)
                }
                context.startActivity(intent)
                Log.d(TAG, "✅ Opened YouTube video: $videoId using format: $format")
                return com.geetha.geetha.models.ResponseResult("Playing on YouTube", lang)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to open with format $format: ${e.message}")
                // Try next format
            }
        }
        
        // If all YouTube app attempts failed, try browser
        Log.w(TAG, "YouTube app not available, falling back to browser")
        return openYouTubeBrowser(videoId, lang)
    }
    
    /**
     * Open YouTube search - try to play IMMEDIATELY
     */
    private fun openYouTubeSearch(query: String, lang: String): com.geetha.geetha.models.ResponseResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🎵 Opening YouTube search: '$query'")
        Log.d(TAG, "═══════════════════════════════════════")
        
        try {
            // First try: Open YouTube app with search intent that auto-plays
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            try {
                // Try YouTube app with search intent and autoplay
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("https://www.youtube.com/results?search_query=$encodedQuery&autoplay=1")
                    setPackage("com.google.android.youtube")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("autoplay", true)
                }
                context.startActivity(intent)
                return com.geetha.geetha.models.ResponseResult("Playing $query on YouTube", lang)
            } catch (e: Exception) {
                Log.w(TAG, "YouTube app not available, trying browser", e)
                // Fallback to browser
                return openYouTubeBrowser(query, lang)
            }
        } catch (e: Exception) {
            Log.e(TAG, "YouTube search failed", e)
            // Final fallback to browser
            return openYouTubeBrowser(query, lang)
        }
    }
    
    /**
     * Open YouTube in browser
     */
    private fun openYouTubeBrowser(query: String, lang: String): com.geetha.geetha.models.ResponseResult {
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://www.youtube.com/results?search_query=$encodedQuery")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return com.geetha.geetha.models.ResponseResult("Opening YouTube in browser", lang)
        } catch (e: Exception) {
            return com.geetha.geetha.models.ResponseResult(
                "Could not open YouTube",
                lang,
                success = false
            )
        }
    }
}

