package com.geetha.geetha.services

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.geetha.geetha.BuildConfig
import com.geetha.geetha.camera.CameraCaptureHelper
import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.VisionSummary
import com.geetha.geetha.utils.await
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject as MLKitDetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Vision Service - Object detection + OCR + scene description
 * Production-grade implementation for visually impaired users
 */
class VisionService(private val context: Context) {
    companion object {
        private const val TAG = "VisionService"
        private const val MIN_CONFIDENCE = 0.05f  // Lowered to match VisionStreamService
        private const val MIN_AREA_PERCENT = 0.001f  // Lowered to catch more objects
    }
    
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val objectDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )
    
    // CameraCaptureHelper will be initialized with LifecycleOwner from MainActivity
    private var cameraCaptureHelper: CameraCaptureHelper? = null
    
    fun setLifecycleOwner(lifecycleOwner: androidx.lifecycle.LifecycleOwner) {
        cameraCaptureHelper = CameraCaptureHelper(context, lifecycleOwner)
    }
    
    /**
     * Describe scene: capture frame, detect objects + OCR, return summary
     */
    suspend fun describeScene(): VisionSummary = withContext(Dispatchers.Default) {
        try {
            Log.d(TAG, "Starting scene description...")
            
            // Capture bitmap
            val bitmap = cameraCaptureHelper?.captureBitmap() ?: run {
                Log.w(TAG, "CameraCaptureHelper not initialized - cannot capture")
                return@withContext VisionSummary(emptyList(), emptyList())
            }
            if (bitmap == null) {
                Log.w(TAG, "Failed to capture bitmap")
                return@withContext VisionSummary(emptyList(), emptyList())
            }
            
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val imageWidth = bitmap.width.toFloat()
            val imageHeight = bitmap.height.toFloat()
            val totalArea = imageWidth * imageHeight
            
            // Run object detection and OCR in parallel
            val objectsTask = objectDetector.process(inputImage)
            val ocrTask = textRecognizer.process(inputImage)
            
            val detectedObjects = objectsTask.await()
            val ocrResult = ocrTask.await()
            
            // Process objects
            val sceneObjects = mutableListOf<SceneObject>()
            detectedObjects.forEach { obj: MLKitDetectedObject ->
                val label = obj.labels.firstOrNull()?.text ?: return@forEach
                val confidence = obj.labels.firstOrNull()?.confidence ?: 0f
                
                if (confidence < MIN_CONFIDENCE) return@forEach
                
                val bbox = obj.boundingBox
                val area = bbox.width() * bbox.height()
                val areaPercent = area / totalArea
                
                if (areaPercent < MIN_AREA_PERCENT) return@forEach
                
                val centerX = (bbox.left + bbox.right) / 2f / imageWidth
                val centerY = (bbox.top + bbox.bottom) / 2f / imageHeight
                
                sceneObjects.add(
                    SceneObject(
                        label = label,
                        centerX = centerX,
                        centerY = centerY,
                        areaPercent = areaPercent,
                        score = confidence
                    )
                )
            }
            
            // Process OCR - top 3 blocks, strip whitespace
            val ocrTexts = mutableListOf<String>()
            ocrResult.textBlocks.take(3).forEach { block: com.google.mlkit.vision.text.Text.TextBlock ->
                val text = block.text.trim()
                if (text.length > 3) {  // Ignore very short tokens
                    ocrTexts.add(text)
                }
            }
            
            // Save compressed image
            val imagePath = saveImageToCache(bitmap)
            
            Log.d(TAG, "Detected: ${sceneObjects.map { "${it.label}:${it.score}" }.joinToString()}, ocr:${ocrTexts.size}")
            
            VisionSummary(
                objects = sceneObjects,
                ocrTexts = ocrTexts,
                imagePath = imagePath
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error describing scene: ${e.message}", e)
            VisionSummary(emptyList(), emptyList())
        }
    }
    
    /**
     * Read text from camera - returns concatenated OCR text
     */
    suspend fun readText(): String = withContext(Dispatchers.Default) {
        try {
            Log.d(TAG, "Reading text from camera...")
            
            val bitmap = cameraCaptureHelper?.captureBitmap() ?: run {
                Log.w(TAG, "CameraCaptureHelper not initialized")
                return@withContext ""
            }
            if (bitmap == null) {
                Log.w(TAG, "Failed to capture bitmap for text reading")
                return@withContext ""
            }
            
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val ocrResult = textRecognizer.process(inputImage).await()
            
            // Collect all text blocks in natural order
            val textLines = mutableListOf<String>()
            ocrResult.textBlocks.forEach { block ->
                val text = block.text.trim()
                if (text.isNotBlank()) {
                    textLines.add(text)
                }
            }
            
            val fullText = textLines.joinToString("\n")
            
            // Trim to 300 chars if needed
            val result = if (fullText.length > 300) {
                fullText.take(300) + "..."
            } else {
                fullText
            }
            
            Log.d(TAG, "Read text: ${result.take(50)}...")
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error reading text: ${e.message}", e)
            ""
        }
    }
    
    /**
     * Test with asset image (dev-only)
     */
    suspend fun testWithAssetImage(filename: String): VisionSummary = withContext(Dispatchers.IO) {
        if (!BuildConfig.DEBUG) {
            Log.w(TAG, "testWithAssetImage only available in DEBUG builds")
            return@withContext VisionSummary(emptyList(), emptyList())
        }
        
        try {
            val inputStream = context.assets.open(filename)
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            
            if (bitmap == null) {
                Log.e(TAG, "Failed to decode asset image: $filename")
                return@withContext VisionSummary(emptyList(), emptyList())
            }
            
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val imageWidth = bitmap.width.toFloat()
            val imageHeight = bitmap.height.toFloat()
            val totalArea = imageWidth * imageHeight
            
            val detectedObjects = objectDetector.process(inputImage).await()
            val ocrResult = textRecognizer.process(inputImage).await()
            
            val sceneObjects = mutableListOf<SceneObject>()
            detectedObjects.forEach { obj: MLKitDetectedObject ->
                val label = obj.labels.firstOrNull()?.text ?: return@forEach
                val confidence = obj.labels.firstOrNull()?.confidence ?: 0f
                
                if (confidence < MIN_CONFIDENCE) return@forEach
                
                val bbox = obj.boundingBox
                val area = bbox.width() * bbox.height()
                val areaPercent = area / totalArea
                
                if (areaPercent < MIN_AREA_PERCENT) return@forEach
                
                val centerX = (bbox.left + bbox.right) / 2f / imageWidth
                val centerY = (bbox.top + bbox.bottom) / 2f / imageHeight
                
                sceneObjects.add(
                    SceneObject(label, centerX, centerY, areaPercent, confidence)
                )
            }
            
            val ocrTexts = ocrResult.textBlocks.take(3).map { block: com.google.mlkit.vision.text.Text.TextBlock -> 
                block.text.trim()
            }.filter { text: String -> text.length > 3 }
            
            VisionSummary(sceneObjects, ocrTexts)
        } catch (e: Exception) {
            Log.e(TAG, "Error testing with asset: ${e.message}", e)
            VisionSummary(emptyList(), emptyList())
        }
    }
    
    /**
     * Save bitmap to cache directory
     */
    private suspend fun saveImageToCache(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        try {
            val cacheDir = context.cacheDir
            val imageFile = File(cacheDir, "vision_${System.currentTimeMillis()}.jpg")
            
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            }
            
            Log.d(TAG, "Image saved to: ${imageFile.absolutePath}")
            imageFile.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Error saving image: ${e.message}", e)
            null
        }
    }
}
