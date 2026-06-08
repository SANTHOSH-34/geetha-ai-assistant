package com.geetha.geetha.services

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.lifecycle.LifecycleOwner
import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.VisionSummary
import com.geetha.geetha.utils.await
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject as MLKitDetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * Vision Stream Service - Realtime object detection + OCR using CameraX ImageAnalysis
 * Provides continuous vision processing at ~8-10 fps
 */
class VisionStreamService(private val context: Context) {
    companion object {
        private const val TAG = "VisionStreamService"
        private const val MIN_CONFIDENCE = 0.05f  // Very low threshold to catch maximum objects (was 0.10f)
        private const val MIN_AREA_PERCENT = 0.001f  // Very low threshold to catch even tiny objects (was 0.003f)
        private const val MAX_FPS = 10 // Throttle to max 10 fps
        private const val FRAME_INTERVAL_MS = 1000L / MAX_FPS
    }
    
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val objectDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )
    
    // Fallback detector using SINGLE_IMAGE_MODE (more accurate but slower)
    private val singleImageDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )
    
    @Volatile
    private var latest: VisionSummary? = null
    
    @Volatile
    var latestTimestampMs: Long = 0
    
    private val lastProcessTime = AtomicLong(0)
    private val processingScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val cameraExecutor: Executor = Executors.newSingleThreadExecutor()
    
    private var imageAnalysis: ImageAnalysis? = null
    private var analyzer: CameraXAnalyzer? = null
    
    /**
     * Run work on processing scope (public API for external callers)
     */
    fun runOnProcessingScope(block: suspend CoroutineScope.() -> Unit): Job {
        return processingScope.launch { block() }
    }
    
    /**
     * Start vision stream processing
     * Note: Only call after PreviewView.surfaceProvider is ready
     */
    fun start(lifecycleOwner: LifecycleOwner, imageAnalysis: ImageAnalysis) {
        if (this.imageAnalysis != null) {
            Log.w(TAG, "Vision stream already started")
            return
        }
        
        try {
            this.imageAnalysis = imageAnalysis
            this.analyzer = CameraXAnalyzer(this)
            imageAnalysis.setAnalyzer(cameraExecutor, analyzer!!)
            
            Log.d(TAG, "Vision stream started")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting vision stream", e)
            // Cleanup on error
            imageAnalysis?.clearAnalyzer()
            this.imageAnalysis = null
            this.analyzer = null
        }
    }
    
    /**
     * Stop vision stream processing
     * Call this in onPause/onDestroy to prevent leaks
     */
    fun stop() {
        try {
            Log.d(TAG, "Stopping vision stream...")
            imageAnalysis?.clearAnalyzer()
            // Note: Camera unbinding is handled by MainActivity lifecycle
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping vision stream", e)
        }
        imageAnalysis = null
        analyzer = null
        latest = null
        Log.d(TAG, "Vision stream stopped")
    }
    
    /**
     * Get latest vision summary (if fresh enough)
     */
    fun getLatest(maxAgeMs: Int = 2000): VisionSummary? {
        val current = latest ?: return null
        val age = System.currentTimeMillis() - latestTimestampMs
        return if (age <= maxAgeMs) current else null
    }
    
    /**
     * Describe scene on-demand (capture single frame or wait for fresh latest)
     */
    suspend fun describeOnDemand(): VisionSummary = withContext(Dispatchers.Default) {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "describeOnDemand called - waiting for fresh vision data...")
        
        // Try to get fresh latest first
        var fresh = getLatest(2000)
        if (fresh != null && fresh.objects.isNotEmpty()) {
            Log.d(TAG, "✅ Using fresh vision summary with ${fresh.objects.size} objects")
            return@withContext fresh
        }
        
        // Wait for next frame (up to 1 second)
        var attempts = 0
        while (attempts < 10 && (fresh == null || fresh.objects.isEmpty())) {
            delay(100)
            fresh = getLatest(2000)
            attempts++
        }
        
        if (fresh != null && fresh.objects.isNotEmpty()) {
            Log.d(TAG, "✅ Got vision summary after waiting: ${fresh.objects.size} objects")
            return@withContext fresh
        }
        
        // Fallback: return latest even if stale or empty (let caller handle empty case)
        val fallback = latest ?: VisionSummary(emptyList(), emptyList())
        Log.d(TAG, "Returning fallback vision summary: ${fallback.objects.size} objects")
        Log.d(TAG, "═══════════════════════════════════════")
        fallback
    }
    
    /**
     * Read text on-demand - actively capture and process OCR
     */
    suspend fun readTextOnDemand(): String = withContext(Dispatchers.Default) {
        Log.d(TAG, "readTextOnDemand called - actively processing OCR...")
        
        // First try to get fresh OCR from latest vision summary
        val fresh = getLatest(2000)
        if (fresh != null && fresh.ocrTexts.isNotEmpty()) {
            val text = fresh.ocrTexts.joinToString("\n")
            Log.d(TAG, "✅ Got fresh OCR text: ${text.take(100)}...")
            return@withContext text
        }
        
        // Wait for next frame with OCR (up to 1.5 seconds)
        var attempts = 0
        while (attempts < 15) {
            delay(100)
            val latest = getLatest(2000)
            if (latest != null && latest.ocrTexts.isNotEmpty()) {
                val text = latest.ocrTexts.joinToString("\n")
                Log.d(TAG, "✅ Got OCR text after waiting: ${text.take(100)}...")
                return@withContext text
            }
            attempts++
        }
        
        // If still no text, try describeOnDemand to force fresh capture
        Log.d(TAG, "No OCR in stream, calling describeOnDemand for fresh capture...")
        val summary = describeOnDemand()
        if (summary.ocrTexts.isNotEmpty()) {
            val text = summary.ocrTexts.joinToString("\n")
            Log.d(TAG, "✅ Got OCR from describeOnDemand: ${text.take(100)}...")
            return@withContext text
        }
        
        Log.w(TAG, "⚠️ No OCR text found after all attempts")
        ""
    }
    
    /**
     * Process image frame (called by CameraXAnalyzer)
     */
    internal suspend fun processFrame(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        val lastTime = lastProcessTime.get()
        
        // Throttle to max FPS
        if (now - lastTime < FRAME_INTERVAL_MS) {
            imageProxy.close()
            return
        }
        
        if (!lastProcessTime.compareAndSet(lastTime, now)) {
            imageProxy.close()
            return
        }
        
        try {
            val mediaImage = imageProxy.image
            if (mediaImage == null) {
                imageProxy.close()
                return
            }
            
            val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            val imageWidth = imageProxy.width.toFloat()
            val imageHeight = imageProxy.height.toFloat()
            val totalArea = imageWidth * imageHeight
            
            // Process in parallel
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "Starting ML Kit processing...")
            Log.d(TAG, "Image: ${imageProxy.width}x${imageProxy.height}, rotation: ${imageProxy.imageInfo.rotationDegrees}")
            
            val objectsTask = objectDetector.process(inputImage)
            val ocrTask = textRecognizer.process(inputImage)
            
            Log.d(TAG, "Waiting for object detection and OCR results...")
            val detectedObjects = objectsTask.await()
            val ocrResult = ocrTask.await()
            
            Log.d(TAG, "ML Kit results received:")
            Log.d(TAG, "  - Objects: ${detectedObjects.size}")
            Log.d(TAG, "  - OCR blocks: ${ocrResult.textBlocks.size}")
            
            // Process objects with detailed logging
            val sceneObjects = mutableListOf<SceneObject>()
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "Processing ${detectedObjects.size} detected objects from ML Kit...")
            Log.d(TAG, "Image size: ${imageWidth.toInt()}x${imageHeight.toInt()}, total area: $totalArea")
            
            if (detectedObjects.isEmpty()) {
                Log.w(TAG, "⚠️ ML Kit returned 0 objects - this might indicate:")
                Log.w(TAG, "   - Object detector not working properly")
                Log.w(TAG, "   - No objects in frame")
                Log.w(TAG, "   - Camera/image quality issues")
            }
            
            detectedObjects.forEachIndexed { index, obj: MLKitDetectedObject ->
                val labels = obj.labels
                Log.d(TAG, "Object $index: ${labels.size} labels, bbox=${obj.boundingBox}")
                
                if (labels.isEmpty()) {
                    Log.w(TAG, "  ⚠️ Object $index has no labels, skipping")
                    return@forEachIndexed
                }
                
                // Process ALL labels, not just the first one - this helps catch more objects
                labels.forEach { labelObj ->
                    val label = labelObj.text
                    val confidence = labelObj.confidence
                    Log.d(TAG, "  Label: '$label', confidence: $confidence")
                }
                
                // Try to find the best specific label from all labels
                val normalizedLabels = labels.map { normalizeLabel(it.text) to it.confidence }
                val bestNormalized = normalizedLabels.maxByOrNull { it.second }?.first
                
                // If no good label found, use the first one
                val label = bestNormalized ?: normalizeLabel(labels.first().text)
                val confidence = labels.maxOfOrNull { it.confidence } ?: labels.first().confidence
                
                val bbox = obj.boundingBox
                val area = bbox.width() * bbox.height()
                val areaPercent = area / totalArea
                
                Log.d(TAG, "  Processing: '$label' (conf=$confidence, area=${String.format("%.2f", areaPercent * 100)}%)")
                
                // VERY lenient filtering - accept if EITHER confidence OR area is good, OR if it's a specific object
                val isSpecificObject = !label.contains("item") && !label.contains("good") && 
                                       !label.contains("detected_item") && !label.contains("fashion_item") && 
                                       !label.contains("home_item") && !label.contains("electronic_device")
                
                val confidenceOk = confidence >= MIN_CONFIDENCE
                val areaOk = areaPercent >= MIN_AREA_PERCENT
                
                // Accept if: (confidence OR area is good) OR (it's a specific object with any confidence)
                if (!isSpecificObject && !confidenceOk && !areaOk) {
                    Log.d(TAG, "  → Filtered out: confidence too low ($confidence < $MIN_CONFIDENCE) AND area too small (${areaPercent * 100}% < ${MIN_AREA_PERCENT * 100}%)")
                    return@forEachIndexed
                }
                
                if (isSpecificObject) {
                    Log.d(TAG, "  ✅ Accepting specific object '$label' regardless of confidence/area")
                } else if (!confidenceOk) {
                    Log.d(TAG, "  ⚠️ Low confidence ($confidence < $MIN_CONFIDENCE) but area is good, accepting")
                } else if (!areaOk) {
                    Log.d(TAG, "  ⚠️ Small area (${areaPercent * 100}% < ${MIN_AREA_PERCENT * 100}%) but confidence is good, accepting")
                }
                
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
                Log.d(TAG, "  ✅ Added: '$label' (${String.format("%.1f", confidence * 100)}% conf, ${String.format("%.1f", areaPercent * 100)}% area)")
            }
            
            Log.d(TAG, "Final scene objects: ${sceneObjects.size} objects detected")
            Log.d(TAG, "═══════════════════════════════════════")
            
            // Process OCR - get all text blocks, lines, and elements for maximum coverage
            val ocrTexts = mutableListOf<String>()
            
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "Processing OCR: ${ocrResult.textBlocks.size} text blocks")
            
            // Process all text blocks
            ocrResult.textBlocks.forEachIndexed { blockIdx, block: com.google.mlkit.vision.text.Text.TextBlock ->
                val blockText = block.text.trim()
                Log.d(TAG, "OCR Block $blockIdx: '$blockText' (${blockText.length} chars)")
                
                // Accept text blocks with at least 1 character (very lenient)
                if (blockText.length >= 1 && blockText.isNotBlank()) {
                    ocrTexts.add(blockText)
                    Log.d(TAG, "  ✅ Added block text: '$blockText'")
                }
                
                // Process lines within blocks
                block.lines.forEachIndexed { lineIdx, line ->
                    val lineText = line.text.trim()
                    Log.d(TAG, "  OCR Line $lineIdx: '$lineText' (${lineText.length} chars)")
                    
                    if (lineText.length >= 1 && lineText.isNotBlank() && !ocrTexts.contains(lineText)) {
                        ocrTexts.add(lineText)
                        Log.d(TAG, "  ✅ Added line text: '$lineText'")
                    }
                    
                    // Process elements within lines (individual words/phrases)
                    line.elements.forEachIndexed { elemIdx, element ->
                        val elemText = element.text.trim()
                        if (elemText.length >= 2 && elemText.isNotBlank() && !ocrTexts.contains(elemText)) {
                            ocrTexts.add(elemText)
                            Log.d(TAG, "    ✅ Added element text: '$elemText'")
                        }
                    }
                }
            }
            
            Log.d(TAG, "Total OCR texts extracted: ${ocrTexts.size} texts")
            if (ocrTexts.isNotEmpty()) {
                Log.d(TAG, "OCR texts: ${ocrTexts.joinToString(", ")}")
            }
            Log.d(TAG, "═══════════════════════════════════════")
            
            // Update latest
            val timestamp = System.currentTimeMillis()
            latest = VisionSummary(
                objects = sceneObjects,
                ocrTexts = ocrTexts,
                timestamp = timestamp
            )
            latestTimestampMs = timestamp
            
            // Log summary for debugging
            if (sceneObjects.isNotEmpty()) {
                Log.d(TAG, "VisionStream: objects=[${sceneObjects.joinToString(", ") { "${it.label}:${String.format("%.2f", it.score)}" }}] ocr=[${ocrTexts.size} texts]")
            } else {
                Log.d(TAG, "VisionStream: objects=[] ocr=[${ocrTexts.size} texts]")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error processing frame: ${e.message}", e)
        } finally {
            imageProxy.close()
        }
    }
    
    /**
     * Normalize object labels - maps ML Kit labels to specific, recognizable objects
     * Enhanced to recognize more day-to-day items: person, shoes, tv, mobile, bottle, laptop, 
     * pen, clothes, bike/scooter, book, keyboard, knife, stairs, potholes, window, door
     */
    private fun normalizeLabel(label: String): String {
        val normalized = label.lowercase().trim()
        
        // Comprehensive mapping of ML Kit labels to specific objects
        val labelMap = mapOf(
            // Generic labels - keep as hints for LLM inference
            "fashion good" to "fashion_item",
            "home good" to "home_item",
            "item" to "detected_item",
            "object" to "detected_item",
            "fashion accessory" to "accessory",
            "electronic device" to "electronic_device",
            
            // People
            "person" to "person",
            "people" to "person",
            "man" to "person",
            "woman" to "person",
            "child" to "person",
            
            // Vehicles & Transportation
            "bicycle" to "bike",
            "bike" to "bike",
            "motorcycle" to "scooter",
            "scooter" to "scooter",
            "car" to "car",
            "vehicle" to "car",
            "bus" to "bus",
            "truck" to "truck",
            
            // Bags & Accessories
            "handbag" to "bag",
            "backpack" to "backpack",
            "bag" to "bag",
            "suitcase" to "suitcase",
            "purse" to "bag",
            
            // Electronics
            "laptop computer" to "laptop",
            "notebook computer" to "laptop",
            "laptop" to "laptop",
            "computer" to "laptop",
            "portable computer" to "laptop",
            "mobile phone" to "phone",
            "cell phone" to "phone",
            "smartphone" to "phone",
            "phone" to "phone",
            "tv" to "tv",
            "television" to "tv",
            "monitor" to "tv",
            "keyboard" to "keyboard",
            "mouse" to "mouse",
            "remote" to "remote",
            
            // Furniture
            "bed" to "bed",
            "chair" to "chair",
            "table" to "table",
            "dining table" to "table",
            "desk" to "table",
            "sofa" to "sofa",
            "couch" to "sofa",
            
            // Books & Stationery
            "book" to "book",
            "books" to "books",
            "pen" to "pen",
            "pencil" to "pen",
            
            // Containers & Food Items
            "bottle" to "bottle",
            "cup" to "cup",
            "mug" to "cup",
            "wine glass" to "cup",
            "bowl" to "bowl",
            "fork" to "fork",
            "knife" to "knife",
            "spoon" to "spoon",
            
            // Clothing & Fashion
            "clothes" to "clothes",
            "clothing" to "clothes",
            "shirt" to "clothes",
            "pants" to "clothes",
            "dress" to "clothes",
            "shoes" to "shoes",
            "shoe" to "shoes",
            "sneakers" to "shoes",
            "sandals" to "shoes",
            "flip flops" to "shoes",
            "slippers" to "shoes",
            
            // Obstacles & Structures
            "door" to "door",
            "window" to "window",
            "stairs" to "stairs",
            "stair" to "stairs",
            "step" to "stairs",
            "wall" to "wall",
            "building" to "building",
            "tree" to "tree",
            "road" to "road",
            "street" to "road",
            "path" to "road",
            "pothole" to "pothole",
            "hole" to "pothole",
            
            // Other Common Objects
            "umbrella" to "umbrella",
            "clock" to "clock",
            "watch" to "clock",
            "vase" to "vase",
            "scissors" to "scissors",
            "toothbrush" to "toothbrush",
            "hair drier" to "hair dryer",
            "hair dryer" to "hair dryer",
            "microwave" to "microwave",
            "oven" to "oven",
            "refrigerator" to "refrigerator",
            "sink" to "sink",
            "toilet" to "toilet",
            "potted plant" to "plant",
            "plant" to "plant"
        )
        
        // Check if label matches any key (case-insensitive, partial match)
        labelMap.forEach { (key, value) ->
            if (normalized.contains(key, ignoreCase = true)) {
                return value
            }
        }
        
        // If no match, return normalized original (might be a specific object name)
        return normalized
    }
}

/**
 * CameraX ImageAnalysis Analyzer
 */
class CameraXAnalyzer(private val visionStream: VisionStreamService) : ImageAnalysis.Analyzer {
    override fun analyze(imageProxy: ImageProxy) {
        // Process in background scope using public API
        visionStream.runOnProcessingScope {
            visionStream.processFrame(imageProxy)
        }
    }
}

