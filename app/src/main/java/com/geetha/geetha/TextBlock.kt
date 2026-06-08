package com.geetha.geetha

import android.graphics.RectF

data class TextBlock(
    val text: String,
    val confidence: Float,
    val boundingBox: RectF,
    val language: String = "en"
) {
    fun isConfident(): Boolean {
        return confidence > 0.7f
    }
    
    fun getCleanText(): String {
        return text.trim().replace(Regex("\\s+"), " ")
    }
}
