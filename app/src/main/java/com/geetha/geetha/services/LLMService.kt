package com.geetha.geetha.services

import android.content.Context
import com.geetha.geetha.models.LLMAnswer
import com.geetha.geetha.models.SearchResult
import com.geetha.geetha.utils.ApiKeyHelper
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class LLMService(
    private val context: Context,
    private val webSearchService: WebSearchService,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(12, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val gson: Gson = Gson()
) {

    suspend fun askWithSearch(query: String, lang: String): LLMAnswer {
        android.util.Log.d("LLMService", "=== askWithSearch CALLED ===")
        android.util.Log.d("LLMService", "Query: '$query', Lang: $lang")
        
        // PRIORITY: Always try APIs first - don't skip to direct answers
        val key = ApiKeyHelper.getOpenAIKey(context)
        val googleKey = ApiKeyHelper.getGoogleSearchKey(context)
        val googleCx = ApiKeyHelper.getGoogleSearchEngineId(context)
        
        android.util.Log.d("LLMService", "═══════════════════════════════════════")
        android.util.Log.d("LLMService", "API Keys Status:")
        android.util.Log.d("LLMService", "  OpenAI: ${if (key.isNotBlank()) "✅ Present (length: ${key.length}, starts: ${key.take(7)})" else "❌ Missing"}")
        android.util.Log.d("LLMService", "  Google Key: ${if (googleKey.isNotBlank()) "✅ Present (length: ${googleKey.length})" else "❌ Missing"}")
        android.util.Log.d("LLMService", "  Google CSE ID: ${if (googleCx.isNotBlank()) "✅ Present (length: ${googleCx.length})" else "❌ Missing"}")
        android.util.Log.d("LLMService", "═══════════════════════════════════════")
        
        // Always try to get search results first (Google CSE) - even if OpenAI key is missing
        val snippets = try {
            android.util.Log.d("LLMService", "Calling Google Search for: $query")
            val results = webSearchService.search(query)
            android.util.Log.d("LLMService", "Google Search returned ${results.size} results")
            if (results.isNotEmpty()) {
                results.forEachIndexed { idx, result ->
                    android.util.Log.d("LLMService", "  Result ${idx + 1}: ${result.title.take(50)}...")
                }
            }
            results
        } catch (e: Exception) {
            android.util.Log.e("LLMService", "Web search failed: ${e.message}", e)
            emptyList()
        }
        
        // If we have search results but no OpenAI key, use search results directly
        if (snippets.isNotEmpty() && key.isBlank()) {
            android.util.Log.w("LLMService", "No OpenAI key but have ${snippets.size} search results, using them directly")
            return LLMAnswer(buildAnswerFromSearchOnly(query, lang, snippets), snippets.map { it.link })
        }
        
        // If no OpenAI key and no search results, provide fallback
        if (key.isBlank() && snippets.isEmpty()) {
            android.util.Log.w("LLMService", "No OpenAI key and no search results, using fallback")
            return try {
                provideFallbackAnswer(query, lang)
            } catch (e: Exception) {
                android.util.Log.e("LLMService", "Error in provideFallbackAnswer: ${e.message}", e)
                LLMAnswer("I encountered an error. Please check your API keys in Settings: Google Search API Key, Google Search Engine ID, and OpenAI API Key.", emptyList())
            }
        }
        
        // At this point, we should have OpenAI key - proceed with LLM call
        // (If key was blank, we already returned above)
        if (key.isBlank()) {
            android.util.Log.e("LLMService", "Unexpected: OpenAI key is blank but reached LLM call section")
            return provideFallbackAnswer(query, lang)
        }

        // Build prompt with search results (if available) - LLM can answer from knowledge even without search
        val prompt = buildPrompt(query, lang, snippets)
        android.util.Log.d("LLMService", "Built prompt, length: ${prompt.length}")
        
        if (snippets.isEmpty()) {
            android.util.Log.w("LLMService", "No search results, but proceeding with LLM call (LLM can answer from knowledge)")
        } else {
            android.util.Log.d("LLMService", "Using ${snippets.size} search results to enhance LLM response")
        }

        // Use GPT-4o-mini as per Stage 1 requirements
        val model = "gpt-4o-mini"
        val systemMessage = "You are Geetha, a helpful AI assistant for visually impaired users. Answer questions clearly and concisely in the user's language. When web search results are provided, use them to give accurate, up-to-date answers. Always provide helpful information even if the question is complex."
        
        val payload = mapOf(
            "model" to model,
            "messages" to listOf(
                mapOf("role" to "system", "content" to "$systemMessage\n\nUser's language: $lang"),
                mapOf("role" to "user", "content" to prompt)
            ),
            "max_tokens" to 500,
            "temperature" to 0.7
        )

        android.util.Log.d("LLMService", "Calling OpenAI API with model: $model")
        android.util.Log.d("LLMService", "Prompt length: ${prompt.length}, Snippets: ${snippets.size}")
        
        val requestBody = gson.toJson(payload).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .addHeader("Authorization", "Bearer $key")
            .addHeader("Content-Type", "application/json")
            .post(requestBody)
            .build()

        val text = withContext(Dispatchers.IO) {
            // Retry logic for rate limits
            var lastError: String? = null
            var result: String? = null
            
            for (attempt in 1..3) {
                try {
                    android.util.Log.d("LLMService", "═══════════════════════════════════════")
                    android.util.Log.d("LLMService", "OpenAI API call attempt $attempt/3")
                    android.util.Log.d("LLMService", "URL: https://api.openai.com/v1/chat/completions")
                    android.util.Log.d("LLMService", "Key present: ${key.isNotBlank()}, Key length: ${key.length}")
                    
                    val startTime = System.currentTimeMillis()
                    val response = client.newCall(request).execute()
                    val duration = System.currentTimeMillis() - startTime
                    
                    android.util.Log.d("LLMService", "Response received in ${duration}ms")
                    val responseBody = response.use { resp ->
                        android.util.Log.d("LLMService", "Response code: ${resp.code}, Success: ${resp.isSuccessful}")
                        if (!resp.isSuccessful) {
                            val errorBody = resp.body?.string() ?: ""
                            android.util.Log.e("LLMService", "═══════════════════════════════════════")
                            android.util.Log.e("LLMService", "OpenAI API ERROR (attempt $attempt):")
                            android.util.Log.e("LLMService", "  Code: ${resp.code}")
                            android.util.Log.e("LLMService", "  Body: $errorBody")
                            android.util.Log.e("LLMService", "═══════════════════════════════════════")
                            
                            when (resp.code) {
                                401 -> {
                                    // Invalid key - use search results if available, otherwise fallback
                                    android.util.Log.e("LLMService", "Invalid OpenAI API key")
                                    if (snippets.isNotEmpty()) {
                                        return@withContext buildAnswerFromSearchOnly(query, lang, snippets)
                                    }
                                    // No search results - use fallback answer
                                    android.util.Log.w("LLMService", "No search results, using provideFallbackAnswer")
                                    null // Signal to use fallback outside this block
                                }
                                429 -> {
                                    // Check if it's quota exceeded or rate limit
                                    val isQuotaExceeded = errorBody.contains("insufficient_quota") || errorBody.contains("quota")
                                    if (isQuotaExceeded) {
                                        android.util.Log.e("LLMService", "❌ OpenAI quota exceeded - need to add credits")
                                        // Don't retry if quota exceeded
                                        if (snippets.isNotEmpty()) {
                                            return@withContext buildAnswerFromSearchOnly(query, lang, snippets)
                                        }
                                        return@withContext "Your OpenAI API quota has been exceeded. Please add credits to your OpenAI account at https://platform.openai.com/account/billing. I can still answer using Google Search if you enable the Custom Search API."
                                    }
                                    
                                    // Rate limit - wait longer and retry with exponential backoff
                                    if (attempt < 3) {
                                        val waitTime = attempt * 5000L // 5s, 10s - longer wait for rate limits
                                        android.util.Log.w("LLMService", "Rate limited (attempt $attempt/3), waiting ${waitTime}ms before retry")
                                        delay(waitTime)
                                        null // Signal to retry
                                    } else {
                                        // After all retries, use search results or fallback
                                        android.util.Log.w("LLMService", "Rate limit persists after all retries - using search results or fallback")
                                        if (snippets.isNotEmpty()) {
                                            android.util.Log.d("LLMService", "Using ${snippets.size} search results due to rate limit")
                                            return@withContext buildAnswerFromSearchOnly(query, lang, snippets)
                                        }
                                        // No search results - signal to use fallback answer
                                        android.util.Log.w("LLMService", "No search results, will use provideFallbackAnswer")
                                        null // Signal to use fallback outside this block
                                    }
                                }
                                500, 502, 503 -> {
                                    if (attempt < 3) {
                                        delay(1000L * attempt)
                                        null // Signal to retry
                                    } else {
                                        // Use search results if available, otherwise fallback
                                        if (snippets.isNotEmpty()) {
                                            return@withContext buildAnswerFromSearchOnly(query, lang, snippets)
                                        }
                                        // No search results - use fallback answer
                                        android.util.Log.w("LLMService", "Server error, no search results, using provideFallbackAnswer")
                                        null // Signal to use fallback outside this block
                                    }
                                }
                                else -> {
                                    // Use search results if available, otherwise fallback
                                    if (snippets.isNotEmpty()) {
                                        return@withContext buildAnswerFromSearchOnly(query, lang, snippets)
                                    }
                                    // No search results - use fallback answer
                                    android.util.Log.w("LLMService", "Unknown error, no search results, using provideFallbackAnswer")
                                    null // Signal to use fallback outside this block
                                }
                            }
                        } else {
                            // Success - parse response
                            val body = resp.body?.string() ?: return@use "No response from AI"
                            android.util.Log.d("LLMService", "Response body length: ${body.length}")
                            try {
                                val parsed = gson.fromJson(body, OpenAIResponse::class.java)
                                val answer = parsed.choices.firstOrNull()?.message?.content ?: "No answer generated"
                                android.util.Log.d("LLMService", "═══════════════════════════════════════")
                                android.util.Log.d("LLMService", "✅ SUCCESS! Got answer from OpenAI")
                                android.util.Log.d("LLMService", "  Answer length: ${answer.length}")
                                android.util.Log.d("LLMService", "  Answer preview: ${answer.take(100)}...")
                                android.util.Log.d("LLMService", "═══════════════════════════════════════")
                                answer
                            } catch (e: Exception) {
                                android.util.Log.e("LLMService", "Error parsing OpenAI response: ${e.message}", e)
                                // Use search results if available, otherwise signal fallback
                                if (snippets.isNotEmpty()) {
                                    return@withContext buildAnswerFromSearchOnly(query, lang, snippets)
                                }
                                // No search results - signal to use fallback
                                android.util.Log.w("LLMService", "Parsing error, no search results, using provideFallbackAnswer")
                                null // Signal to use provideFallbackAnswer outside
                            }
                        }
                    }
                    
                    if (responseBody != null) {
                        result = responseBody
                        break // Success, exit retry loop
                    }
                    // If responseBody is null, it means we should retry (429 or 5xx)
                    
                } catch (e: Exception) {
                    lastError = e.message
                    android.util.Log.e("LLMService", "Network error (attempt $attempt): ${e.message}", e)
                    if (attempt < 3) {
                        delay(1000L * attempt)
                        // Continue to next attempt
                    }
                }
            }
            
            // Return result or use search results as fallback
            result ?: run {
                if (snippets.isNotEmpty()) {
                    android.util.Log.w("LLMService", "Using search results due to network error")
                    buildAnswerFromSearchOnly(query, lang, snippets)
                } else {
                    // No search results - signal to use provideFallbackAnswer
                    android.util.Log.w("LLMService", "No search results, will use provideFallbackAnswer")
                    null // Signal to use provideFallbackAnswer outside
                }
            }
        }

        // If text is null, it means we should use fallback answer (includes direct answers)
        if (text == null) {
            android.util.Log.d("LLMService", "Text is null, using provideFallbackAnswer as final fallback")
            return provideFallbackAnswer(query, lang)
        }

        val urls = snippets.map { it.link }
        return LLMAnswer(text, urls)
    }

    private fun buildPrompt(query: String, lang: String, snippets: List<SearchResult>): String {
        val builder = StringBuilder()
        builder.append("You are Geetha, a helpful AI assistant for visually impaired users. Answer questions clearly and concisely.\n\n")
        builder.append("User's language: $lang\n")
        builder.append("Question: $query\n\n")
        if (snippets.isNotEmpty()) {
            builder.append("Recent web search results (use these for current information):\n")
            snippets.forEachIndexed { idx, s ->
                builder.append("${idx + 1}. ${s.title}\n   ${s.snippet}\n   Source: ${s.link}\n\n")
            }
        } else {
            builder.append("Note: No recent web search results available. Answer based on your general knowledge.\n\n")
        }
        builder.append("Instructions:\n")
        builder.append("- Answer in $lang language\n")
        builder.append("- Keep response brief (2-3 sentences) for voice output\n")
        builder.append("- If using web results, mention the source briefly\n")
        builder.append("- If information is time-sensitive, mention the date\n")
        builder.append("- Be clear and helpful for a visually impaired user")
        return builder.toString()
    }
    
    private suspend fun provideFallbackAnswer(query: String, lang: String): LLMAnswer {
        android.util.Log.d("LLMService", "provideFallbackAnswer called for: $query")
        
        // Try to get search results even in fallback mode
        val snippets = try {
            android.util.Log.d("LLMService", "Attempting Google Search in fallback mode...")
            val results = webSearchService.search(query)
            android.util.Log.d("LLMService", "Fallback search returned ${results.size} results")
            results
        } catch (e: Exception) {
            android.util.Log.e("LLMService", "Fallback search failed: ${e.message}", e)
            emptyList()
        }
        
        // If we have search results, use them
        if (snippets.isNotEmpty()) {
            android.util.Log.d("LLMService", "Using search results in fallback mode")
            return LLMAnswer(buildAnswerFromSearchOnly(query, lang, snippets), snippets.map { it.link })
        }
        
        // Provide direct answers for common questions (no API keys needed)
        val lowerQuery = query.lowercase().trim()
        android.util.Log.d("LLMService", "Checking for direct answer match: $lowerQuery")
        
        val answer = when {
            // Prime Minister of India - more flexible matching
            (lowerQuery.contains("prime minister") || lowerQuery.contains("pm")) && 
            (lowerQuery.contains("india") || lowerQuery.contains("indian") || 
             lowerQuery.contains("who is") || lowerQuery.contains("tell me") || 
             lowerQuery.contains("what") || lowerQuery.contains("current")) -> 
                "As of 2024, the Prime Minister of India is Narendra Modi. He has been in office since 2014."
            
            // Prime Minister - if no country specified, assume India
            (lowerQuery.contains("prime minister") || lowerQuery.contains("pm")) && 
            !lowerQuery.contains("usa") && !lowerQuery.contains("united states") && 
            !lowerQuery.contains("uk") && !lowerQuery.contains("britain") && 
            !lowerQuery.contains("china") && !lowerQuery.contains("japan") -> 
                "As of 2024, the Prime Minister of India is Narendra Modi. He has been in office since 2014."
            
            // President of India
            lowerQuery.contains("president") && 
            (lowerQuery.contains("india") || lowerQuery.contains("indian") || 
             lowerQuery.contains("who is") || lowerQuery.contains("tell me") || 
             lowerQuery.contains("what") || lowerQuery.contains("current")) ->
                "As of 2024, the President of India is Droupadi Murmu. She is the first tribal woman to hold this office."
            
            // Capital of India
            lowerQuery.contains("capital") && 
            (lowerQuery.contains("india") || lowerQuery.contains("indian") || 
             lowerQuery.contains("what is") || lowerQuery.contains("tell me")) ->
                "The capital of India is New Delhi. It is located in the northern part of the country."
            
            // Population of India
            lowerQuery.contains("population") && 
            (lowerQuery.contains("india") || lowerQuery.contains("indian") || 
             lowerQuery.contains("what is") || lowerQuery.contains("tell me")) ->
                "As of 2024, India's population is approximately 1.4 billion people, making it the most populous country in the world."
            
            // Currency of India
            lowerQuery.contains("currency") && 
            (lowerQuery.contains("india") || lowerQuery.contains("indian") || 
             lowerQuery.contains("what is") || lowerQuery.contains("tell me")) ->
                "The currency of India is the Indian Rupee, abbreviated as INR or ₹."
            
            // Languages of India
            lowerQuery.contains("language") && 
            (lowerQuery.contains("india") || lowerQuery.contains("indian") || 
             lowerQuery.contains("what") || lowerQuery.contains("tell me")) ->
                "India has 22 official languages. Hindi and English are the most widely spoken. Other major languages include Bengali, Telugu, Marathi, Tamil, and Urdu."
            
            // Who is questions - try to match common patterns
            lowerQuery.startsWith("who is") && 
            (lowerQuery.contains("prime minister") || lowerQuery.contains("pm")) -> 
                "As of 2024, the Prime Minister of India is Narendra Modi. He has been in office since 2014."
            
            lowerQuery.startsWith("who is") && lowerQuery.contains("president") -> 
                "As of 2024, the President of India is Droupadi Murmu. She is the first tribal woman to hold this office."
            
            // API key guidance
            lowerQuery.contains("who") || lowerQuery.contains("what") || lowerQuery.contains("when") || 
            lowerQuery.contains("where") || lowerQuery.contains("why") || lowerQuery.contains("how") -> {
                val googleKey = ApiKeyHelper.getGoogleSearchKey(context)
                val googleCx = ApiKeyHelper.getGoogleSearchEngineId(context)
                val openaiKey = ApiKeyHelper.getOpenAIKey(context)
                
                when {
                    googleKey.isBlank() && googleCx.isBlank() && openaiKey.isBlank() ->
                        "To answer that question, I need API keys configured. Please go to Settings and add your Google Search API Key, Google Search Engine ID, and OpenAI API Key. You can get these from Google Cloud Console and OpenAI website."
                    googleKey.isBlank() || googleCx.isBlank() ->
                        "I need Google Search API keys to answer that. Please add your Google Search API Key and Search Engine ID in Settings."
                    openaiKey.isBlank() ->
                        "I can search the web, but I need an OpenAI API key to provide intelligent answers. Please add your OpenAI API key in Settings."
                    else ->
                        "I'm having trouble processing that question. Please check your internet connection and try again, or check the Settings to verify your API keys are correct."
                }
            }
            
            else -> {
                val googleKey = ApiKeyHelper.getGoogleSearchKey(context)
                val googleCx = ApiKeyHelper.getGoogleSearchEngineId(context)
                val openaiKey = ApiKeyHelper.getOpenAIKey(context)
                
                when {
                    googleKey.isBlank() && googleCx.isBlank() && openaiKey.isBlank() ->
                        "I couldn't find information about that. To get answers, please add your API keys in Settings: Google Search API Key, Google Search Engine ID, and OpenAI API Key."
                    googleKey.isBlank() || googleCx.isBlank() ->
                        "I couldn't find information about that. Please add your Google Search API keys in Settings to enable web search."
                    openaiKey.isBlank() ->
                        "I couldn't process that question. Please add your OpenAI API key in Settings to get intelligent answers."
                    else -> {
                        // Both APIs are configured but failed - provide helpful message
                        "I'm having trouble accessing the AI services right now. This could be because:\n" +
                        "1. Your OpenAI quota is exhausted - add credits at https://platform.openai.com/account/billing\n" +
                        "2. Google Custom Search API is not enabled - enable it at https://console.developers.google.com/apis/api/customsearch.googleapis.com/overview\n" +
                        "Please check your API settings and try again."
                    }
                }
            }
        }
        
        android.util.Log.d("LLMService", "Returning fallback answer: ${answer.take(50)}...")
        return LLMAnswer(answer, emptyList())
    }
    
    private fun buildAnswerFromSearchOnly(query: String, lang: String, snippets: List<SearchResult>): String {
        // When rate limited or no OpenAI key, provide answer based on search results only
        if (snippets.isEmpty()) {
            return "I couldn't find information about that. Please try again or check your internet connection."
        }
        
        val builder = StringBuilder()
        
        // Use the most relevant snippet (first one) - take more text for complete answer
        val bestSnippet = snippets.first()
        val snippetText = bestSnippet.snippet.trim()
        
        // If snippet is long enough, use it directly
        if (snippetText.length > 50) {
            builder.append(snippetText.take(300)) // Take up to 300 chars
        } else {
            // If snippet is short, combine with title
            builder.append("${bestSnippet.title}. ${snippetText}")
        }
        
        // Add source mention
        if (bestSnippet.link.isNotBlank()) {
            builder.append(" (Source: ${bestSnippet.title})")
        }
        
        return builder.toString().trim()
    }
}

private data class OpenAIResponse(val choices: List<Choice>) {
    data class Choice(val message: Message)
    data class Message(val content: String)
}

