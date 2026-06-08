package com.geetha.geetha.services

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.geetha.geetha.BuildConfig
import com.geetha.geetha.models.LLMAnswer
import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.SearchResult
import com.geetha.geetha.models.VisionSummary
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
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Production-grade LLM Service with Serper integration
 * Supports caching, vision context, location context, and comprehensive error handling
 */
class LLMServiceV2(
    private val context: Context,
    private val serperService: SerperSearchService,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val gson: Gson = Gson()
) {
    companion object {
        private const val TAG = "LLMServiceV2"
        private const val CACHE_PREFS = "LLMCache"
        private const val CACHE_TTL_HOURS = 6L
        private const val MAX_RETRIES = 2
        private const val RATE_LIMIT_DELAY_MS = 2000L // 2 seconds between requests
    }
    
    private val prefs: SharedPreferences = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
    private var lastRequestTime = 0L
    
    /**
     * Main entry point: Ask LLM with web search, vision, and location context
     */
    suspend fun askWithSearch(
        query: String,
        lang: String,
        visionContext: VisionSummary? = null,
        locationContext: String? = null,
        historyContext: List<String>? = null
    ): LLMAnswer {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "askWithSearch: '$query' (lang: $lang)")
        Log.d(TAG, "Vision context: ${visionContext != null}")
        Log.d(TAG, "Location context: ${locationContext != null}")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // Check cache first
        val cacheKey = generateCacheKey(query, lang, visionContext, locationContext)
        val cached = getCachedAnswer(cacheKey)
        if (cached != null) {
            Log.d(TAG, "✅ Using cached answer")
            return cached
        }
        
        val apiKey = BuildConfig.OPENAI_API_KEY
        if (apiKey.isBlank() || apiKey == "your_openai_api_key_here") {
            Log.w(TAG, "OpenAI API key not configured")
            return LLMAnswer(
                text = "OpenAI API key not configured. Please add OPENAI_API_KEY to local.properties",
                sources = emptyList()
            )
        }
        
        // Rate limiting: ensure 2 seconds between requests
        enforceRateLimit()
        
        // Step 1: Get web search results
        val searchResults = try {
            withTimeout(10000) {
                serperService.search(query)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Search failed: ${e.message}", e)
            emptyList()
        }
        
        Log.d(TAG, "Search results: ${searchResults.size}")
        
        // Step 2: Build prompt with all context
        val prompt = buildPrompt(query, lang, searchResults, visionContext, locationContext, historyContext)
        
        // Step 3: Call OpenAI
        val answer = try {
            callOpenAI(prompt, lang, apiKey)
        } catch (e: Exception) {
            Log.e(TAG, "OpenAI call failed: ${e.message}", e)
            // Fallback: use search results directly
            if (searchResults.isNotEmpty()) {
                buildAnswerFromSearch(query, lang, searchResults)
            } else {
                "I couldn't get the answer online. Please check your internet connection and API keys."
            }
        }
        
        // Step 4: Cache the answer
        val sources = searchResults.map { it.link }
        val result = LLMAnswer(answer, sources)
        cacheAnswer(cacheKey, result)
        
        return result
    }
    
    /**
     * Build comprehensive prompt with all context
     */
    private fun buildPrompt(
        query: String,
        lang: String,
        searchResults: List<SearchResult>,
        visionContext: VisionSummary?,
        locationContext: String?,
        historyContext: List<String>?
    ): String {
        val builder = StringBuilder()
        
        builder.append("You are Geetha, a helpful AI assistant for visually impaired users. ")
        builder.append("Answer questions clearly and concisely in the user's language: $lang.\n\n")
        
        // Add location context
        if (locationContext != null) {
            builder.append("User's current location: $locationContext\n\n")
        }
        
        // Add vision context
        if (visionContext != null) {
            builder.append("What the user can see:\n")
            if (visionContext.objects.isNotEmpty()) {
                builder.append("Objects detected: ")
                builder.append(visionContext.objects.joinToString(", ") { obj: SceneObject -> 
                    "${obj.label} (${obj.getRelativePosition()})" 
                })
                builder.append("\n")
            }
            if (visionContext.ocrTexts.isNotEmpty()) {
                builder.append("Text visible: ")
                builder.append(visionContext.ocrTexts.joinToString(", "))
                builder.append("\n")
            }
            builder.append("\n")
        }
        
        // Add search results
        if (searchResults.isNotEmpty()) {
            builder.append("Web search results:\n")
            searchResults.forEachIndexed { idx, result ->
                builder.append("${idx + 1}. ${result.title}\n")
                builder.append("   ${result.snippet}\n")
                builder.append("   Source: ${result.link}\n\n")
            }
        }
        
        // Add history context
        if (historyContext != null && historyContext.isNotEmpty()) {
            builder.append("Recent conversation:\n")
            historyContext.takeLast(3).forEach { builder.append("- $it\n") }
            builder.append("\n")
        }
        
        builder.append("User question: $query\n\n")
        builder.append("Provide a clear, concise answer in $lang. If web search results are provided, use them for accuracy. ")
        builder.append("If vision context is provided, incorporate it naturally into your answer.")
        
        return builder.toString()
    }
    
    /**
     * Ask LLM with custom system and user prompts (for scene description)
     */
    suspend fun askWithPrompt(
        systemPrompt: String,
        userPrompt: String,
        langTag: String
    ): LLMAnswer {
        Log.d(TAG, "askWithPrompt (lang: $langTag)")
        
        val apiKey = BuildConfig.OPENAI_API_KEY
        if (apiKey.isBlank() || apiKey == "your_openai_api_key_here") {
            return LLMAnswer(
                text = "OpenAI API key not configured",
                sources = emptyList()
            )
        }
        
        enforceRateLimit()
        
        val answer = try {
            performOpenAICallWithPrompts(systemPrompt, userPrompt, apiKey)
        } catch (e: Exception) {
            Log.e(TAG, "OpenAI call failed: ${e.message}", e)
            throw e
        }
        
        return LLMAnswer(answer, emptyList())
    }
    
    /**
     * Perform OpenAI call with custom system and user prompts
     */
    private suspend fun performOpenAICallWithPrompts(
        systemPrompt: String,
        userPrompt: String,
        apiKey: String
    ): String = withContext(Dispatchers.IO) {
        val payload = mapOf(
            "model" to "gpt-4o-mini",
            "messages" to listOf(
                mapOf("role" to "system", "content" to systemPrompt),
                mapOf("role" to "user", "content" to userPrompt)
            ),
            "max_tokens" to 200,
            "temperature" to 0.7
        )
        
        val requestBody = gson.toJson(payload).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(requestBody)
            .build()
        
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw Exception("OpenAI API error: ${response.code}")
        }
        
        val body = response.body?.string() ?: throw Exception("Empty response from OpenAI")
        val parsed = gson.fromJson(body, OpenAIResponse::class.java)
        
        parsed.choices.firstOrNull()?.message?.content 
            ?: throw Exception("No answer in OpenAI response")
    }
    
    /**
     * Call OpenAI ChatCompletion API
     */
    private suspend fun callOpenAI(prompt: String, lang: String, apiKey: String): String {
        return withContext(Dispatchers.IO) {
            var lastException: Exception? = null
            
            for (attempt in 1..MAX_RETRIES) {
                try {
                    val response = withTimeout(15000) {
                        performOpenAICall(prompt, lang, apiKey)
                    }
                    
                    Log.d(TAG, "✅ OpenAI response received (length: ${response.length})")
                    return@withContext response
                    
                } catch (e: Exception) {
                    lastException = e
                    Log.e(TAG, "OpenAI attempt $attempt failed: ${e.message}", e)
                    
                    if (attempt < MAX_RETRIES && shouldRetry(e)) {
                        val delayMs = attempt * 2000L // 2s, 4s
                        Log.d(TAG, "Retrying in ${delayMs}ms...")
                        delay(delayMs)
                    }
                }
            }
            
            throw lastException ?: Exception("OpenAI call failed after $MAX_RETRIES attempts")
        }
    }
    
    private suspend fun performOpenAICall(prompt: String, lang: String, apiKey: String): String {
        val payload = mapOf(
            "model" to "gpt-4o-mini",
            "messages" to listOf(
                mapOf(
                    "role" to "system",
                    "content" to "You are Geetha, a helpful AI assistant for visually impaired users. Answer clearly and concisely in $lang."
                ),
                mapOf("role" to "user", "content" to prompt)
            ),
            "max_tokens" to 500,
            "temperature" to 0.7
        )
        
        val requestBody = gson.toJson(payload).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(requestBody)
            .build()
        
        val response = client.newCall(request).execute()
        
        if (!response.isSuccessful) {
            val errorBody = response.body?.string() ?: ""
            Log.e(TAG, "OpenAI API error: ${response.code} - $errorBody")
            
            when (response.code) {
                401 -> throw Exception("Invalid OpenAI API key. Please check your OPENAI_API_KEY")
                429 -> throw Exception("Rate limit exceeded. Please wait a moment")
                500, 502, 503 -> throw Exception("OpenAI service temporarily unavailable")
                else -> throw Exception("OpenAI API error: ${response.code}")
            }
        }
        
        val body = response.body?.string() ?: throw Exception("Empty response from OpenAI")
        val parsed = gson.fromJson(body, OpenAIResponse::class.java)
        
        return parsed.choices.firstOrNull()?.message?.content 
            ?: throw Exception("No answer in OpenAI response")
    }
    
    private fun shouldRetry(e: Exception): Boolean {
        val message = e.message ?: ""
        return message.contains("429") || message.contains("500") || 
               message.contains("502") || message.contains("503") ||
               message.contains("timeout", ignoreCase = true)
    }
    
    /**
     * Build answer from search results when LLM fails
     */
    private fun buildAnswerFromSearch(query: String, lang: String, results: List<SearchResult>): String {
        if (results.isEmpty()) return "I couldn't find information about that."
        
        val builder = StringBuilder()
        builder.append("Based on web search:\n\n")
        results.take(3).forEachIndexed { idx, result ->
            builder.append("${idx + 1}. ${result.title}\n")
            builder.append("${result.snippet}\n\n")
        }
        return builder.toString().trim()
    }
    
    /**
     * Enforce rate limiting (2 seconds between requests)
     */
    private suspend fun enforceRateLimit() {
        val now = System.currentTimeMillis()
        val timeSinceLastRequest = now - lastRequestTime
        if (timeSinceLastRequest < RATE_LIMIT_DELAY_MS) {
            val waitTime = RATE_LIMIT_DELAY_MS - timeSinceLastRequest
            Log.d(TAG, "Rate limiting: waiting ${waitTime}ms")
            delay(waitTime)
        }
        lastRequestTime = System.currentTimeMillis()
    }
    
    /**
     * Generate cache key from query and context
     */
    private fun generateCacheKey(
        query: String,
        lang: String,
        visionContext: VisionSummary?,
        locationContext: String?
    ): String {
        val keyData = "$query|$lang|${visionContext?.objects?.size ?: 0}|$locationContext"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(keyData.toByteArray())
        return hash.joinToString("") { "%02x".format(it) }
    }
    
    /**
     * Get cached answer if available and not expired
     */
    private fun getCachedAnswer(cacheKey: String): LLMAnswer? {
        val cachedText = prefs.getString("$cacheKey:text", null) ?: return null
        val cachedTime = prefs.getLong("$cacheKey:time", 0)
        val cachedUrls = prefs.getStringSet("$cacheKey:urls", emptySet())?.toList() ?: emptyList()
        
        val ageHours = (System.currentTimeMillis() - cachedTime) / (1000 * 60 * 60)
        if (ageHours > CACHE_TTL_HOURS) {
            Log.d(TAG, "Cache expired (age: ${ageHours}h)")
            return null
        }
        
        Log.d(TAG, "Cache hit (age: ${ageHours}h)")
        return LLMAnswer(cachedText, cachedUrls)
    }
    
    /**
     * Cache answer with TTL
     */
    private fun cacheAnswer(cacheKey: String, answer: LLMAnswer) {
        prefs.edit().apply {
            putString("$cacheKey:text", answer.text)
            putLong("$cacheKey:time", System.currentTimeMillis())
            putStringSet("$cacheKey:urls", answer.sources.toSet())
            apply()
        }
        Log.d(TAG, "Answer cached with key: ${cacheKey.take(16)}...")
    }
    
    // OpenAI response models
    private data class OpenAIResponse(
        val choices: List<Choice>
    )
    
    private data class Choice(
        val message: Message
    )
    
    private data class Message(
        val content: String
    )
}

