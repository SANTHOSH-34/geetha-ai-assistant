package com.geetha.geetha.search

import android.content.Context
import android.util.Log
import com.geetha.geetha.BuildConfig
import com.geetha.geetha.models.SearchResult
import com.geetha.geetha.services.LLMServiceV2
import com.geetha.geetha.services.SerperSearchService
import com.geetha.geetha.services.SearchException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Search client that combines web search with answer summarization.
 * Uses Serper.dev for search, OpenAI (if available) for summarization, or heuristics fallback.
 */
class SearchClient(private val context: Context) {
    companion object {
        private const val TAG = "SearchClient"
    }
    
    private val serperService = SerperSearchService(context)
    private val llmService = LLMServiceV2(context, serperService)
    
    /**
     * Search and generate a concise answer.
     * 
     * @param query User's search query
     * @param lang Language code for response (e.g., "en", "te", "hi")
     * @return Concise answer text (max 50 words)
     */
    suspend fun searchAndAnswer(query: String, lang: String = "en"): String {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "═══════════════════════════════════════")
                Log.d(TAG, "🔍 Searching and answering: '$query' (lang=$lang)")
                Log.d(TAG, "═══════════════════════════════════════")
                
                // Step 1: Search web using Serper
                val searchResults = try {
                    Log.d(TAG, "═══════════════════════════════════════")
                    Log.d(TAG, "Calling serperService.search() for: '$query'")
                    Log.d(TAG, "═══════════════════════════════════════")
                    val results = serperService.search(query)
                    Log.d(TAG, "✅ Serper search successful: ${results.size} results")
                    if (results.isEmpty()) {
                        Log.w(TAG, "⚠️ Serper returned empty results")
                    } else {
                        results.forEachIndexed { idx, result ->
                            Log.d(TAG, "  Result ${idx + 1}: ${result.title}")
                        }
                    }
                    results
                } catch (e: SearchException) {
                    Log.e(TAG, "❌ Serper SearchException: ${e.message}", e)
                    e.printStackTrace()
                    throw e // Re-throw to let caller handle fallback
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Serper search error: ${e.javaClass.simpleName}: ${e.message}", e)
                    e.printStackTrace()
                    throw e // Re-throw to let caller handle fallback
                }
                
                if (searchResults.isEmpty()) {
                    Log.w(TAG, "⚠️ No search results found")
                    return@withContext "I couldn't find any information about that. Please try rephrasing your question."
                }
                
                Log.d(TAG, "Found ${searchResults.size} search results")
                searchResults.forEachIndexed { idx, result ->
                    Log.d(TAG, "  Result ${idx + 1}: ${result.title} - ${result.snippet.take(50)}...")
                }
                
                // Step 2: Extract top 3 snippets
                val topSnippets = searchResults.take(3).map { result ->
                    "${result.title}: ${result.snippet}"
                }
                
                // Step 3: Generate answer using LLM if available, else use heuristics
                val answer = if (BuildConfig.OPENAI_API_KEY.isNotBlank() && BuildConfig.OPENAI_API_KEY != "your_openai_api_key_here") {
                    try {
                        Log.d(TAG, "Using LLM to generate answer from search results...")
                        generateAnswerWithLLM(query, topSnippets, lang)
                    } catch (e: Exception) {
                        Log.w(TAG, "LLM summarization failed, using heuristics: ${e.message}", e)
                        generateAnswerHeuristic(query, topSnippets)
                    }
                } else {
                    Log.d(TAG, "OpenAI key not available, using heuristic summarization")
                    generateAnswerHeuristic(query, topSnippets)
                }
                
                Log.d(TAG, "✅ Generated answer (length: ${answer.length} chars): '$answer'")
                answer
                
            } catch (e: SearchException) {
                Log.e(TAG, "SearchException in searchAndAnswer: ${e.message}", e)
                throw e // Re-throw SearchException so caller can handle it
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error in searchAndAnswer", e)
                e.printStackTrace()
                throw e // Re-throw so caller can handle fallback
            }
        }
    }
    
    /**
     * Generate answer using OpenAI LLM
     */
    private suspend fun generateAnswerWithLLM(
        query: String,
        snippets: List<String>,
        lang: String
    ): String {
        val contextText = snippets.joinToString("\n\n")
        
        val prompt = """
            You are Geetha, a concise voice assistant for visually impaired users.
            Answer the user's question based on the search results below.
            
            User question: $query
            Language: $lang
            
            Search results:
            $contextText
            
            Instructions:
            - Answer completely and clearly (2-3 sentences, up to 100 words)
            - Provide a full, complete answer to the user's question
            - Use simple, clear sentences
            - If information is contradictory, state uncertainty
            - Respond in language: $lang
            - Do not include URLs or technical details
            - Do not cut off mid-sentence or say "Additional information is available"
        """.trimIndent()
        
        return try {
            val response = llmService.askWithPrompt(
                systemPrompt = "You are Geetha, a helpful voice assistant. Answer the user's question completely and clearly in 2-3 sentences (up to 100 words). Use simple, clear language. Respond in language: $lang. Always provide a complete answer - never cut off mid-sentence.",
                userPrompt = prompt,
                langTag = lang
            )
            // Don't truncate - return full answer (but limit to 500 chars to prevent UI issues)
            val fullAnswer = response.text.trim()
            if (fullAnswer.length > 500) {
                // If too long, try to cut at sentence boundary
                val sentences = fullAnswer.split(".").filter { it.isNotBlank() }
                if (sentences.size > 1) {
                    sentences.take(3).joinToString(". ") + "."
                } else {
                    fullAnswer.take(500)
                }
            } else {
                fullAnswer
            }
        } catch (e: Exception) {
            Log.w(TAG, "LLM call failed: ${e.message}")
            generateAnswerHeuristic(query, snippets)
        }
    }
    
    /**
     * Generate answer using heuristics (fallback when LLM unavailable)
     */
    private fun generateAnswerHeuristic(query: String, snippets: List<String>): String {
        if (snippets.isEmpty()) {
            return "I couldn't find information about that."
        }
        
        // Combine snippets to create a complete answer
        val combinedSnippet = snippets.joinToString(" ") { snippet ->
            // Extract meaningful content from each snippet
            val parts = snippet.split(":")
            if (parts.size > 1) {
                // If it's "Title: Description" format, use the description part
                parts.drop(1).joinToString(":").trim()
            } else {
                snippet.trim()
            }
        }
        
        // Extract complete sentences (at least 2-3 sentences for a proper answer)
        val sentences = combinedSnippet.split(".").filter { 
            it.trim().length > 10 // Filter out very short fragments
        }
        
        // Take first 2-3 complete sentences
        val answer = if (sentences.size >= 2) {
            sentences.take(3).joinToString(". ").trim() + "."
        } else if (sentences.isNotEmpty()) {
            sentences.first().trim() + "."
        } else {
            // Fallback: take first 200 characters but try to end at sentence boundary
            val text = combinedSnippet.take(200)
            val lastPeriod = text.lastIndexOf(".")
            if (lastPeriod > 50) {
                text.substring(0, lastPeriod + 1)
            } else {
                text
            }
        }
        
        // Remove any "Additional information is available" or similar endings
        val cleanAnswer = answer
            .replace(Regex("Additional information is available\\.?$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\.\\.+"), ".") // Remove multiple periods
            .trim()
        
        if (cleanAnswer.isBlank()) {
            return "I found some information, but couldn't format it properly. Please try rephrasing your question."
        }
        
        return cleanAnswer
    }
}

