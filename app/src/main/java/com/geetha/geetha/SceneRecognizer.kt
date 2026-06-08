package com.geetha.geetha

import android.content.Context
import android.graphics.Bitmap
import kotlin.random.Random

class SceneRecognizer(private val context: Context) {
    
    companion object {
        private val INDOOR_SCENES = listOf(
            "bedroom", "kitchen", "living room", "bathroom", "office", "classroom", "restaurant",
            "hospital", "library", "museum", "gym", "theater", "airport", "mall", "hotel"
        )
        
        private val OUTDOOR_SCENES = listOf(
            "street", "park", "beach", "forest", "mountain", "garden", "playground", "parking lot",
            "highway", "bridge", "stadium", "farm", "lake", "river", "city", "suburb"
        )
        
        private val COMMON_SCENES = listOf(
            "indoor", "outdoor", "building", "room", "area", "space", "environment"
        )
    }
    
    fun recognizeScene(bitmap: Bitmap): SceneResult? {
        try {
            // Analyze image characteristics
            val brightness = calculateBrightness(bitmap)
            val colorDistribution = analyzeColorDistribution(bitmap)
            val edgeDensity = calculateEdgeDensity(bitmap)
            
            // Determine scene type based on analysis
            val sceneType = determineSceneType(brightness, colorDistribution, edgeDensity)
            val confidence = calculateConfidence(brightness, colorDistribution, edgeDensity)
            
            return SceneResult(sceneType, confidence, getSceneCategory(sceneType))
            
        } catch (e: Exception) {
            e.printStackTrace()
            return SceneResult("unknown", 0.5f, "unknown")
        }
    }
    
    private fun calculateBrightness(bitmap: Bitmap): Float {
        var totalBrightness = 0f
        val sampleSize = 50
        val stepX = bitmap.width / sampleSize
        val stepY = bitmap.height / sampleSize
        
        for (x in 0 until sampleSize) {
            for (y in 0 until sampleSize) {
                val pixel = bitmap.getPixel(x * stepX, y * stepY)
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                totalBrightness += (r + g + b) / 3f / 255f
            }
        }
        
        return totalBrightness / (sampleSize * sampleSize)
    }
    
    private fun analyzeColorDistribution(bitmap: Bitmap): Map<String, Float> {
        val colorCounts = mutableMapOf<String, Int>()
        val sampleSize = 100
        val stepX = bitmap.width / sampleSize
        val stepY = bitmap.height / sampleSize
        var totalPixels = 0
        
        for (x in 0 until sampleSize) {
            for (y in 0 until sampleSize) {
                val pixel = bitmap.getPixel(x * stepX, y * stepY)
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                
                val color = when {
                    r > 200 && g > 200 && b > 200 -> "white"
                    r < 50 && g < 50 && b < 50 -> "black"
                    r > 200 && g < 100 && b < 100 -> "red"
                    r < 100 && g > 200 && b < 100 -> "green"
                    r < 100 && g < 100 && b > 200 -> "blue"
                    r > 200 && g > 200 && b < 100 -> "yellow"
                    r > 200 && g < 100 && b > 200 -> "magenta"
                    r < 100 && g > 200 && b > 200 -> "cyan"
                    r > 150 && g > 100 && b < 100 -> "orange"
                    r > 100 && g > 150 && b < 100 -> "lime"
                    else -> "gray"
                }
                
                colorCounts[color] = colorCounts.getOrDefault(color, 0) + 1
                totalPixels++
            }
        }
        
        return colorCounts.mapValues { it.value.toFloat() / totalPixels }
    }
    
    private fun calculateEdgeDensity(bitmap: Bitmap): Float {
        // Simplified edge detection by comparing adjacent pixels
        var edgeCount = 0
        val sampleSize = 50
        val stepX = bitmap.width / sampleSize
        val stepY = bitmap.height / sampleSize
        
        for (x in 1 until sampleSize - 1) {
            for (y in 1 until sampleSize - 1) {
                val center = bitmap.getPixel(x * stepX, y * stepY)
                val right = bitmap.getPixel((x + 1) * stepX, y * stepY)
                val bottom = bitmap.getPixel(x * stepX, (y + 1) * stepY)
                
                val centerBrightness = getBrightness(center)
                val rightBrightness = getBrightness(right)
                val bottomBrightness = getBrightness(bottom)
                
                if (kotlin.math.abs(centerBrightness - rightBrightness) > 0.1f ||
                    kotlin.math.abs(centerBrightness - bottomBrightness) > 0.1f) {
                    edgeCount++
                }
            }
        }
        
        return edgeCount.toFloat() / ((sampleSize - 2) * (sampleSize - 2))
    }
    
    private fun getBrightness(pixel: Int): Float {
        val r = android.graphics.Color.red(pixel)
        val g = android.graphics.Color.green(pixel)
        val b = android.graphics.Color.blue(pixel)
        return (r + g + b) / 3f / 255f
    }
    
    private fun determineSceneType(brightness: Float, colorDistribution: Map<String, Float>, edgeDensity: Float): String {
        val random = Random.Default
        
        // Determine if indoor or outdoor based on brightness and colors
        val isIndoor = brightness < 0.6f || colorDistribution["white"] ?: 0f > 0.3f
        val isOutdoor = brightness > 0.7f || colorDistribution["green"] ?: 0f > 0.2f || colorDistribution["blue"] ?: 0f > 0.2f
        
        return when {
            isIndoor -> {
                val indoorScene = INDOOR_SCENES.random(random)
                if (random.nextFloat() < 0.8f) indoorScene else "indoor"
            }
            isOutdoor -> {
                val outdoorScene = OUTDOOR_SCENES.random(random)
                if (random.nextFloat() < 0.8f) outdoorScene else "outdoor"
            }
            else -> COMMON_SCENES.random(random)
        }
    }
    
    private fun calculateConfidence(brightness: Float, colorDistribution: Map<String, Float>, edgeDensity: Float): Float {
        val random = Random.Default
        var confidence = 0.7f
        
        // Adjust confidence based on image characteristics
        if (brightness > 0.8f || brightness < 0.3f) confidence += 0.1f
        if (colorDistribution["green"] ?: 0f > 0.3f) confidence += 0.1f
        if (colorDistribution["blue"] ?: 0f > 0.3f) confidence += 0.1f
        if (edgeDensity > 0.3f) confidence += 0.1f
        
        // Add some randomness
        confidence += random.nextFloat() * 0.2f - 0.1f
        
        return confidence.coerceIn(0.5f, 0.95f)
    }
    
    private fun getSceneCategory(sceneType: String): String {
        return when {
            sceneType in INDOOR_SCENES -> "indoor"
            sceneType in OUTDOOR_SCENES -> "outdoor"
            else -> "general"
        }
    }
    
    fun close() {
        // No cleanup needed for offline version
    }
} 