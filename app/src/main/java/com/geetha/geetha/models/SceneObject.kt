package com.geetha.geetha.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Detected object in scene with position and confidence
 */
@Parcelize
data class SceneObject(
    val label: String,
    val centerX: Float,  // 0.0 (left) to 1.0 (right)
    val centerY: Float,  // 0.0 (top) to 1.0 (bottom)
    val areaPercent: Float,  // Percentage of image area (0.0 to 1.0)
    val score: Float  // Confidence score (0.0 to 1.0)
) : Parcelable {
    /**
     * Get relative position string (left/center/right)
     */
    fun getRelativePosition(): String {
        return when {
            centerX < 0.33f -> "left"
            centerX > 0.67f -> "right"
            else -> "center"
        }
    }
    
    /**
     * Get approximate distance string based on area
     */
    fun getApproximateDistance(): String {
        return when {
            areaPercent > 0.4f -> "very close"
            areaPercent > 0.2f -> "about 2 meters"
            areaPercent > 0.05f -> "about 5 meters"
            else -> "far"
        }
    }
}

