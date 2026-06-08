package com.geetha.geetha

import android.graphics.RectF

data class DetectionResult(
    val label: String,
    val confidence: Float,
    val boundingBox: RectF,
    val isObstacle: Boolean = false,
    val distanceMeters: Float? = null
) {
    companion object {
        const val OBSTACLE_THRESHOLD = 0.3f // Threshold for considering object as obstacle
    }
    
    fun checkIfObstacle(): Boolean {
        // Consider object as obstacle if it's large enough in the frame
        val area = boundingBox.width() * boundingBox.height()
        return area > OBSTACLE_THRESHOLD || isObstacle
    }
} 