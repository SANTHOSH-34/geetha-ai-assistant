package com.geetha.geetha.services

import android.content.Context
import android.util.Log
import com.geetha.geetha.BuildConfig
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Serper.dev search service - simple, fast web search
 * Primary search provider for Geetha
 */
import com.geetha.geetha.models.SearchResult

class SerperSearchService(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val gson: Gson = Gson()
) {
    companion object {
        private const val TAG = "SerperSearchService"
        private const val SERPER_API_URL = "https://google.serper.dev/search"
        private const val MAX_RETRIES = 2
    }
    
    /**
     * Search the web using Serper.dev API
     * Returns top 3 organic results
     */
    suspend fun search(query: String): List<SearchResult> {
        val apiKey = BuildConfig.SERPER_API_KEY
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🔍 Serper search called for: '$query'")
        Log.d(TAG, "API Key present: ${apiKey.isNotBlank()}")
        Log.d(TAG, "API Key length: ${apiKey.length}")
        if (apiKey.isNotBlank()) {
            Log.d(TAG, "API Key preview: ${apiKey.take(10)}...${apiKey.takeLast(5)}")
        }
        Log.d(TAG, "═══════════════════════════════════════")
        
        if (apiKey.isBlank() || apiKey == "your_serper_api_key_here") {
            Log.e(TAG, "❌ Serper API key not configured or using placeholder")
            throw SearchException("Serper API key not configured. Please add SERPER_API_KEY to local.properties or BuildConfig")
        }
        
        Log.d(TAG, "✅ Serper API key found, proceeding with search...")
        
        return withContext(Dispatchers.IO) {
            var lastException: Exception? = null
            
            for (attempt in 1..MAX_RETRIES) {
                try {
                    val response = withTimeout(15000) {
                        performSearch(query, apiKey)
                    }
                    
                    Log.d(TAG, "Search successful: ${response.size} results")
                    return@withContext response
                    
                } catch (e: Exception) {
                    lastException = e
                    Log.e(TAG, "Search attempt $attempt failed: ${e.message}", e)
                    
                    if (attempt < MAX_RETRIES) {
                        val delayMs = attempt * 1000L // Exponential backoff: 1s, 2s
                        Log.d(TAG, "Retrying in ${delayMs}ms...")
                        delay(delayMs)
                    }
                }
            }
            
            // All retries failed
            throw lastException ?: SearchException("Search failed after $MAX_RETRIES attempts")
        }
    }
    
    private suspend fun performSearch(query: String, apiKey: String): List<SearchResult> {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "Performing Serper API call...")
        Log.d(TAG, "URL: $SERPER_API_URL")
        Log.d(TAG, "Query: '$query'")
        Log.d(TAG, "═══════════════════════════════════════")
        
        val requestBody = gson.toJson(mapOf("q" to query))
            .toRequestBody("application/json".toMediaType())
        
        Log.d(TAG, "Request body: $requestBody")
        
        val request = Request.Builder()
            .url(SERPER_API_URL)
            .addHeader("X-API-KEY", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(requestBody)
            .build()
        
        Log.d(TAG, "Request headers: X-API-KEY=${apiKey.take(10)}..., Content-Type=application/json")
        Log.d(TAG, "Executing HTTP request...")
        
        val response = client.newCall(request).execute()
        Log.d(TAG, "Response code: ${response.code}")
        Log.d(TAG, "Response successful: ${response.isSuccessful}")
        
        if (!response.isSuccessful) {
            val errorBody = response.body?.string() ?: ""
            Log.e(TAG, "❌ Search API error: ${response.code}")
            Log.e(TAG, "Error body: $errorBody")
            
            when (response.code) {
                401 -> {
                    Log.e(TAG, "❌ Invalid Serper API key")
                    throw SearchException("Invalid Serper API key. Please check your SERPER_API_KEY in local.properties")
                }
                403 -> {
                    Log.e(TAG, "❌ Serper API access forbidden")
                    throw SearchException("Serper API access forbidden. Please check your API key permissions")
                }
                429 -> {
                    Log.e(TAG, "❌ Rate limit exceeded")
                    throw SearchException("Search rate limit exceeded. Please wait a moment and try again")
                }
                500, 502, 503 -> {
                    Log.e(TAG, "❌ Server error: ${response.code}")
                    throw SearchException("Search service temporarily unavailable. Please try again later")
                }
                else -> {
                    Log.e(TAG, "❌ Unknown error: ${response.code}")
                    throw SearchException("Search failed with error code: ${response.code}. Error: $errorBody")
                }
            }
        }
        
        val body = response.body?.string()
        if (body.isNullOrBlank()) {
            Log.e(TAG, "❌ Empty response body")
            throw SearchException("Empty response from search API")
        }
        
        Log.d(TAG, "Response body length: ${body.length} chars")
        Log.d(TAG, "Response body preview: ${body.take(200)}...")
        
        return try {
            Log.d(TAG, "Parsing JSON response...")
            val serperResponse = gson.fromJson(body, SerperResponse::class.java)
            val organicResults = serperResponse.organic ?: emptyList()
            
            Log.d(TAG, "✅ Parsed ${organicResults.size} organic results")
            
            // Return top 3 results
            val results = organicResults.take(3).map { result ->
                SearchResult(
                    title = result.title ?: "",
                    snippet = result.snippet ?: "",
                    link = result.link ?: ""
                )
            }
            
            Log.d(TAG, "✅ Returning ${results.size} search results")
            results.forEachIndexed { idx, result ->
                Log.d(TAG, "  Result ${idx + 1}: ${result.title} - ${result.snippet.take(50)}...")
            }
            
            results
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error parsing search response: ${e.message}", e)
            e.printStackTrace()
            throw SearchException("Failed to parse search results: ${e.message}")
        }
    }
    
    // Serper API response models
    private data class SerperResponse(
        @SerializedName("organic") val organic: List<OrganicResult>?
    )
    
    private data class OrganicResult(
        val title: String?,
        val snippet: String?,
        val link: String?
    )
}

/**
 * Custom exception for search errors
 */
class SearchException(message: String, cause: Throwable? = null) : Exception(message, cause)
