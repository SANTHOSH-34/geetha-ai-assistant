package com.geetha.geetha.models

data class RecognizedResult(
    val text: String,
    val langCode: String,
    val confidence: Float = 1.0f,
    val rawAudioPath: String? = null
)

