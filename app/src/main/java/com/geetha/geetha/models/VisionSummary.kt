package com.geetha.geetha.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Vision summary from camera frame analysis
 * Updated to use SceneObject for consistency
 */
@Parcelize
data class VisionSummary(
    val objects: List<SceneObject>,
    val ocrTexts: List<String>,  // Simplified to just text strings
    val timestamp: Long = System.currentTimeMillis(),
    val imagePath: String? = null,
    val location: String? = null
) : Parcelable
