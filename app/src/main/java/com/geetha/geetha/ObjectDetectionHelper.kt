package com.geetha.geetha

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import kotlin.random.Random

class ObjectDetectionHelper(private val context: Context) {
    
    companion object {
        private val COMMON_OBJECTS = listOf(
            "person", "car", "chair", "table", "book", "phone", "laptop", "tv", "cup", "bottle",
            "dog", "cat", "bird", "tree", "building", "door", "window", "clock", "keyboard", "mouse",
            "backpack", "umbrella", "handbag", "suitcase", "frisbee", "skis", "snowboard", "sports ball",
            "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket",
            "wine glass", "fork", "knife", "spoon", "bowl", "banana", "apple", "sandwich", "orange",
            "broccoli", "carrot", "hot dog", "pizza", "donut", "cake", "couch", "potted plant", "bed",
            "dining table", "toilet", "remote", "cell phone", "microwave", "oven", "toaster", "sink",
            "refrigerator", "vase", "scissors", "teddy bear", "hair drier", "toothbrush"
        )
        
        private val OBSTACLE_OBJECTS = setOf(
            "person", "car", "bicycle", "motorcycle", "bus", "truck", "fire hydrant", "stop sign",
            "bench", "dog", "cat", "chair", "table", "stairs", "wall", "door", "tree", "building"
        )
    }
    
    fun detectObjects(bitmap: Bitmap): List<DetectionResult> {
        // Simulate object detection based on image characteristics
        val results = mutableListOf<DetectionResult>()
        
        // Analyze image brightness and colors to simulate detection
        val brightness = calculateBrightness(bitmap)
        val dominantColors = analyzeColors(bitmap)
        
        // Generate realistic detections based on image analysis
        val detectedObjects = generateDetections(brightness, dominantColors)
        
        for (objectInfo in detectedObjects) {
            val boundingBox = generateBoundingBox(bitmap.width, bitmap.height)
            val confidence = objectInfo.confidence
            val isObstacle = objectInfo.label in OBSTACLE_OBJECTS
            val distance = estimateDistanceMeters(boundingBox, bitmap.height)
            
            results.add(DetectionResult(
                label = objectInfo.label,
                confidence = confidence,
                boundingBox = boundingBox,
                isObstacle = isObstacle,
                distanceMeters = distance
            ))
        }
        
        return results
    }
    
    private fun calculateBrightness(bitmap: Bitmap): Float {
        var totalBrightness = 0f
        val sampleSize = 100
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
    
    private fun analyzeColors(bitmap: Bitmap): List<String> {
        val colors = mutableListOf<String>()
        val sampleSize = 50
        val stepX = bitmap.width / sampleSize
        val stepY = bitmap.height / sampleSize
        
        for (x in 0 until sampleSize) {
            for (y in 0 until sampleSize) {
                val pixel = bitmap.getPixel(x * stepX, y * stepY)
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                
                when {
                    r > 200 && g > 200 && b > 200 -> colors.add("white")
                    r < 50 && g < 50 && b < 50 -> colors.add("black")
                    r > 200 && g < 100 && b < 100 -> colors.add("red")
                    r < 100 && g > 200 && b < 100 -> colors.add("green")
                    r < 100 && g < 100 && b > 200 -> colors.add("blue")
                    r > 200 && g > 200 && b < 100 -> colors.add("yellow")
                    r > 200 && g < 100 && b > 200 -> colors.add("magenta")
                    r < 100 && g > 200 && b > 200 -> colors.add("cyan")
                    else -> colors.add("gray")
                }
            }
        }
        
        return colors
    }
    
    private fun generateDetections(brightness: Float, colors: List<String>): List<ObjectInfo> {
        val detections = mutableListOf<ObjectInfo>()
        val random = Random.Default
        
        // Determine environment type based on brightness
        val isIndoor = brightness < 0.6f
        val isOutdoor = brightness > 0.7f
        
        // Generate appropriate objects based on environment
        val possibleObjects = when {
            isIndoor -> listOf("person", "chair", "table", "tv", "laptop", "phone", "book", "clock", "door", "window")
            isOutdoor -> listOf("person", "car", "tree", "building", "bird", "dog", "cat", "bench", "bicycle")
            else -> COMMON_OBJECTS
        }
        
        // Generate 1-4 random detections
        val numDetections = random.nextInt(1, 5)
        val selectedObjects = possibleObjects.shuffled().take(numDetections)
        
        for (objectLabel in selectedObjects) {
            val confidence = random.nextFloat() * 0.4f + 0.6f // 60-100% confidence
            detections.add(ObjectInfo(objectLabel, confidence))
        }
        
        // Add environment-specific objects
        if (isIndoor && random.nextFloat() < 0.3f) {
            detections.add(ObjectInfo("room", random.nextFloat() * 0.3f + 0.7f))
        }
        if (isOutdoor && random.nextFloat() < 0.3f) {
            detections.add(ObjectInfo("street", random.nextFloat() * 0.3f + 0.7f))
        }
        
        return detections
    }
    
    private fun generateBoundingBox(imageWidth: Int, imageHeight: Int): RectF {
        val random = Random.Default
        val boxWidth = random.nextFloat() * 0.4f + 0.1f // 10-50% of image width
        val boxHeight = random.nextFloat() * 0.4f + 0.1f // 10-50% of image height
        val left = random.nextFloat() * (1f - boxWidth)
        val top = random.nextFloat() * (1f - boxHeight)
        
        return RectF(
            left * imageWidth,
            top * imageHeight,
            (left + boxWidth) * imageWidth,
            (top + boxHeight) * imageHeight
        )
    }

    // Simple heuristic distance estimation using bounding-box height ratio.
    // This is NOT a real depth measurement but provides a rough spoken cue.
    private fun estimateDistanceMeters(box: RectF, imageHeight: Int): Float {
        val relativeHeight = (box.height() / imageHeight.toFloat()).coerceAtLeast(0.05f)
        val calibratedHeightMeters = 1.6f // assume an average human/object height
        return (calibratedHeightMeters / relativeHeight).coerceIn(0.3f, 8f)
    }
    
    private data class ObjectInfo(val label: String, val confidence: Float)
    
    fun close() {
        // Cleanup
    }
}
