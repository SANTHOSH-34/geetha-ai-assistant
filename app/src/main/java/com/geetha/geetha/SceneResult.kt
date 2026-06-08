package com.geetha.geetha

data class SceneResult(
    val label: String,
    val confidence: Float,
    val category: String = ""
) {
    fun getFormattedLabel(): String {
        return label.replace("_", " ").capitalize()
    }
}
