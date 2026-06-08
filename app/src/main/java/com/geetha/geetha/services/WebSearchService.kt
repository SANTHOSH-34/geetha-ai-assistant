package com.geetha.geetha.services

import android.content.Context
import com.geetha.geetha.models.SearchResult
import com.geetha.geetha.utils.ApiKeyHelper
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class WebSearchService(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build(),
    private val gson: Gson = Gson()
) {

    suspend fun search(query: String): List<SearchResult> {
        android.util.Log.d("WebSearchService", "=== SEARCH CALLED ===")
        android.util.Log.d("WebSearchService", "Query: $query")
        
        // Use Google Custom Search Engine as primary (as per Stage 1 requirements)
        val googleKey = ApiKeyHelper.getGoogleSearchKey(context)
        val googleCx = ApiKeyHelper.getGoogleSearchEngineId(context)
        
        android.util.Log.d("WebSearchService", "═══════════════════════════════════════")
        android.util.Log.d("WebSearchService", "Google Key present: ${googleKey.isNotBlank()} (length: ${googleKey.length})")
        android.util.Log.d("WebSearchService", "Google CSE ID present: ${googleCx.isNotBlank()} (length: ${googleCx.length})")
        
        return when {
            googleKey.isNotBlank() && googleCx.isNotBlank() -> {
                android.util.Log.d("WebSearchService", "✅ Using Google Search API...")
                android.util.Log.d("WebSearchService", "Query: '$query'")
                try {
                    val startTime = System.currentTimeMillis()
                    val results = searchGoogle(query, googleKey)
                    val duration = System.currentTimeMillis() - startTime
                    android.util.Log.d("WebSearchService", "═══════════════════════════════════════")
                    android.util.Log.d("WebSearchService", "✅ Google search completed in ${duration}ms")
                    android.util.Log.d("WebSearchService", "  Results: ${results.size}")
                    if (results.isEmpty()) {
                        android.util.Log.w("WebSearchService", "⚠️ Google search returned empty results - check API keys and quota")
                    } else {
                        results.forEachIndexed { idx, result ->
                            android.util.Log.d("WebSearchService", "  [${idx + 1}] ${result.title.take(50)}...")
                        }
                    }
                    android.util.Log.d("WebSearchService", "═══════════════════════════════════════")
                    results
                } catch (e: Exception) {
                    android.util.Log.e("WebSearchService", "═══════════════════════════════════════")
                    android.util.Log.e("WebSearchService", "❌ Google search exception: ${e.message}", e)
                    android.util.Log.e("WebSearchService", "═══════════════════════════════════════")
                    emptyList()
                }
            }
            else -> {
                android.util.Log.w("WebSearchService", "Google Search not configured, trying Bing fallback")
                // Fallback to Bing if Google not configured
                val bingKey = ApiKeyHelper.getBingSearchKey(context)
                if (bingKey.isNotBlank()) {
                    android.util.Log.d("WebSearchService", "Using Bing Search API...")
                    try {
                        val results = searchBing(query, bingKey)
                        android.util.Log.d("WebSearchService", "Bing search returned ${results.size} results")
                        results
                    } catch (e: Exception) {
                        android.util.Log.e("WebSearchService", "Bing search exception: ${e.message}", e)
                        emptyList()
                    }
                } else {
                    android.util.Log.e("WebSearchService", "No search API keys configured - neither Google nor Bing")
                    emptyList()
                }
            }
        }
    }
    
    private suspend fun searchBing(query: String, key: String): List<SearchResult> {
        val request = Request.Builder()
            .url("https://api.bing.microsoft.com/v7.0/search?q=${query.encode()}")
            .addHeader("Ocp-Apim-Subscription-Key", key)
            .get()
            .build()

        return withContext(Dispatchers.IO) {
            try {
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<SearchResult>()
                    val body = resp.body?.string() ?: return@use emptyList<SearchResult>()
                    val json = gson.fromJson(body, BingResponse::class.java)
                    json.webPages?.value?.take(3)?.map {
                        SearchResult(
                            title = it.name ?: "",
                            snippet = it.snippet ?: "",
                            link = it.url ?: ""
                        )
                    } ?: emptyList()
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
    
    private suspend fun searchGoogle(query: String, key: String): List<SearchResult> {
        val cx = ApiKeyHelper.getGoogleSearchEngineId(context) // Custom Search Engine ID
        if (cx.isBlank()) {
            android.util.Log.e("WebSearchService", "❌ Google CSE ID is blank - cannot search")
            return emptyList()
        }
        
        val url = "https://www.googleapis.com/customsearch/v1?key=$key&cx=$cx&q=${query.encode()}"
        android.util.Log.d("WebSearchService", "Google Search URL: ${url.take(100)}...")
        android.util.Log.d("WebSearchService", "Key length: ${key.length}, CSE ID length: ${cx.length}")
        
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        return withContext(Dispatchers.IO) {
            try {
                val startTime = System.currentTimeMillis()
                val response = client.newCall(request).execute()
                val duration = System.currentTimeMillis() - startTime
                
                response.use { resp ->
                    android.util.Log.d("WebSearchService", "Google API response: code=${resp.code}, success=${resp.isSuccessful}, duration=${duration}ms")
                    
                    if (!resp.isSuccessful) {
                        val errorBody = resp.body?.string() ?: ""
                        android.util.Log.e("WebSearchService", "═══════════════════════════════════════")
                        android.util.Log.e("WebSearchService", "❌ Google Search API ERROR:")
                        android.util.Log.e("WebSearchService", "  Code: ${resp.code}")
                        android.util.Log.e("WebSearchService", "  Body: ${errorBody.take(500)}")
                        when (resp.code) {
                            400 -> android.util.Log.e("WebSearchService", "  → Bad request - check query format or CSE ID")
                            401 -> android.util.Log.e("WebSearchService", "  → Unauthorized - check Google API key")
                            403 -> {
                                // Check if it's API not enabled
                                val isApiNotEnabled = errorBody.contains("not been used") || errorBody.contains("disabled") || errorBody.contains("SERVICE_DISABLED")
                                if (isApiNotEnabled) {
                                    android.util.Log.e("WebSearchService", "  → ❌ Custom Search API is NOT ENABLED")
                                    android.util.Log.e("WebSearchService", "  → Enable at: https://console.developers.google.com/apis/api/customsearch.googleapis.com/overview")
                                } else {
                                    android.util.Log.e("WebSearchService", "  → Forbidden - check API key permissions or quota")
                                }
                            }
                            429 -> android.util.Log.w("WebSearchService", "  → Rate limited - too many requests")
                            else -> android.util.Log.e("WebSearchService", "  → Unknown error: ${resp.code}")
                        }
                        android.util.Log.e("WebSearchService", "═══════════════════════════════════════")
                        return@use emptyList<SearchResult>()
                    }
                    val body = resp.body?.string() ?: return@use emptyList<SearchResult>()
                    android.util.Log.d("WebSearchService", "Google API response body length: ${body.length}")
                    try {
                        val json = gson.fromJson(body, GoogleResponse::class.java)
                        val items = json.items
                        android.util.Log.d("WebSearchService", "Google API returned ${items?.size ?: 0} items")
                        
                        if (items == null || items.isEmpty()) {
                            android.util.Log.w("WebSearchService", "Google API returned no items - check query and API quota")
                            return@use emptyList<SearchResult>()
                        }
                        
                        val results = items.take(3).map {
                            SearchResult(
                                title = it.title ?: "",
                                snippet = it.snippet ?: "",
                                link = it.link ?: ""
                            )
                        }
                        android.util.Log.d("WebSearchService", "Parsed ${results.size} Google results")
                        results.forEachIndexed { idx, result ->
                            android.util.Log.d("WebSearchService", "Result ${idx + 1}: ${result.title.take(50)}...")
                        }
                        results
                    } catch (e: Exception) {
                        android.util.Log.e("WebSearchService", "Error parsing Google response: ${e.message}", e)
                        android.util.Log.e("WebSearchService", "Response body: ${body.take(500)}")
                        emptyList()
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("WebSearchService", "Google Search exception: ${e.message}", e)
                emptyList()
            }
        }
    }

    private fun String.encode(): String = java.net.URLEncoder.encode(this, "UTF-8")
}

private data class BingResponse(
    val webPages: WebPages?
) {
    data class WebPages(
        val value: List<Value>?
    )

    data class Value(
        val name: String?,
        val url: String?,
        val snippet: String?
    )
}

private data class GoogleResponse(
    val items: List<GoogleItem>?
) {
    data class GoogleItem(
        val title: String?,
        val snippet: String?,
        val link: String?
    )
}

