package com.geetha.geetha.models

data class LLMAnswer(
    val text: String,
    val sources: List<String> = emptyList(),
    val success: Boolean = true,
    val error: String? = null
)

