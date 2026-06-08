package com.geetha.geetha.utils

import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.SearchResult
import com.geetha.geetha.models.VisionSummary

/**
 * LLM prompt templates for different query types
 */
object PromptTemplates {
    
    /**
     * Build prompt for vision queries
     */
    fun buildVisionPrompt(
        query: String,
        lang: String,
        visionSummary: VisionSummary
    ): String {
        val builder = StringBuilder()
        builder.append("You are Geetha, a helpful AI assistant for visually impaired users. ")
        builder.append("Answer in language: $lang.\n\n")
        builder.append("What the user can see:\n")
        
        if (visionSummary.objects.isNotEmpty()) {
            builder.append("Objects detected:\n")
            visionSummary.objects.forEach { obj: SceneObject ->
                builder.append("- ${obj.label}")
                builder.append(" (position: ${obj.getRelativePosition()})")
                builder.append(", distance: ${obj.getApproximateDistance()}")
                builder.append("\n")
            }
        }
        
        if (visionSummary.ocrTexts.isNotEmpty()) {
            builder.append("Text visible:\n")
            visionSummary.ocrTexts.forEach { text: String ->
                builder.append("- $text\n")
            }
        }
        
        visionSummary.location?.let {
            builder.append("Location: $it\n")
        }
        
        builder.append("\nUser question: $query\n\n")
        builder.append("Provide a clear, concise description of what the user can see, ")
        builder.append("incorporating the detected objects and text naturally into your answer.")
        
        return builder.toString()
    }
    
    /**
     * Build prompt for factual queries with web search
     */
    fun buildFactualPrompt(
        query: String,
        lang: String,
        searchResults: List<SearchResult>
    ): String {
        val builder = StringBuilder()
        builder.append("You are Geetha, a helpful AI assistant. Answer in language: $lang.\n\n")
        
        if (searchResults.isNotEmpty()) {
            builder.append("Web search results:\n")
            searchResults.forEachIndexed { idx, result ->
                builder.append("${idx + 1}. ${result.title}\n")
                builder.append("   ${result.snippet}\n")
                builder.append("   Source: ${result.link}\n\n")
            }
        }
        
        builder.append("User question: $query\n\n")
        builder.append("Provide a clear, concise answer using the web search results. ")
        builder.append("If the results don't fully answer the question, say so.")
        
        return builder.toString()
    }
    
    /**
     * Build prompt for general queries
     */
    fun buildGeneralPrompt(
        query: String,
        lang: String,
        searchResults: List<SearchResult>? = null,
        visionContext: VisionSummary? = null,
        locationContext: String? = null
    ): String {
        val builder = StringBuilder()
        builder.append("You are Geetha, a helpful AI assistant for visually impaired users. ")
        builder.append("Answer clearly and concisely in language: $lang.\n\n")
        
        locationContext?.let {
            builder.append("User's location: $it\n\n")
        }
        
        visionContext?.let {
            builder.append("Vision context:\n")
            if (it.objects.isNotEmpty()) {
                builder.append("Objects: ${it.objects.joinToString(", ") { obj -> obj.label }}\n")
            }
            if (it.ocrTexts.isNotEmpty()) {
                builder.append("Text: ${it.ocrTexts.joinToString(", ")}\n")
            }
            builder.append("\n")
        }
        
        searchResults?.let { results ->
            if (results.isNotEmpty()) {
                builder.append("Web search results:\n")
                results.take(3).forEachIndexed { idx, result ->
                    builder.append("${idx + 1}. ${result.title}: ${result.snippet}\n")
                }
                builder.append("\n")
            }
        }
        
        builder.append("User question: $query\n\n")
        builder.append("Provide a helpful answer. Use web search results if provided. ")
        builder.append("If vision context is provided, incorporate it naturally.")
        
        return builder.toString()
    }
}

