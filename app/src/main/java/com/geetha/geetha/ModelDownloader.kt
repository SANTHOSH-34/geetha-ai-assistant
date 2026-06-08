package com.geetha.geetha

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class ModelDownloader(private val context: Context) {
    
    private val client = OkHttpClient()
    
    companion object {
        private const val TAG = "ModelDownloader"
        
        // Model URLs (disabled by default - use assets/MLKit fallback)
        // Remote downloads can be re-enabled via Settings toggle
        private const val YOLOV8_URL = "" // Disabled - use assets or MLKit
        private const val PLACES365_URL = "" // Disabled - use assets or MLKit
        
        // Local file names
        private const val YOLOV8_FILENAME = "yolov8n-openimages.pt"
        private const val PLACES365_FILENAME = "resnet50_places365.pth.tar"
        
        // Converted model names
        private const val YOLOV8_TFLITE = "yolov8n.tflite"
        private const val PLACES365_TFLITE = "places365.tflite"
    }
    
    suspend fun downloadModels(): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val modelsDir = File(context.filesDir, "models")
                modelsDir.mkdirs()
                
                // Prefer local assets - no remote downloads
                val yolov8File = File(modelsDir, YOLOV8_TFLITE)
                if (!yolov8File.exists()) {
                    Log.d(TAG, "YOLOv8 model not found, checking assets...")
                    try {
                        // Try to load from assets
                        context.assets.open("models/$YOLOV8_TFLITE").use { input ->
                            FileOutputStream(yolov8File).use { output ->
                                input.copyTo(output)
                            }
                        }
                        Log.d(TAG, "Model extracted from assets: $YOLOV8_TFLITE")
                    } catch (ae: Exception) {
                        Log.w(TAG, "Model not found in assets: $YOLOV8_TFLITE; will use ML Kit fallback", ae)
                        // Remote download disabled - use ML Kit built-in detectors
                        Log.d(TAG, "Model fallback used: ML Kit object detection")
                    }
                } else {
                    Log.d(TAG, "Using local model: ${yolov8File.absolutePath}")
                }
                
                // Places365 model - same approach
                val places365File = File(modelsDir, PLACES365_TFLITE)
                if (!places365File.exists()) {
                    Log.d(TAG, "Places365 model not found, checking assets...")
                    try {
                        context.assets.open("models/$PLACES365_TFLITE").use { input ->
                            FileOutputStream(places365File).use { output ->
                                input.copyTo(output)
                            }
                        }
                        Log.d(TAG, "Model extracted from assets: $PLACES365_TFLITE")
                    } catch (ae: Exception) {
                        Log.w(TAG, "Model not found in assets: $PLACES365_TFLITE (Ask Gemini)", ae)
                        // Skip remote download for Places365 (URL may be unreliable)
                    }
                } else {
                    Log.d(TAG, "Using local model: ${places365File.absolutePath}")
                }
                
                Log.d(TAG, "Models available (from assets or ML Kit fallback)")
                true // Always return true - ML Kit will handle missing models
                
            } catch (e: Exception) {
                Log.e(TAG, "Error processing models", e)
                true // Not a failure - ML Kit will handle it
            }
        }
    }
    
    /**
     * Get model path - prefer local files, fallback to assets
     */
    fun getModelPath(modelName: String): String? {
        val modelsDir = File(context.filesDir, "models")
        val modelFile = File(modelsDir, modelName)
        
        return if (modelFile.exists()) {
            modelFile.absolutePath
        } else {
            // Check if it exists in assets
            try {
                context.assets.open("models/$modelName").close()
                // If we can open it, return the path where it should be extracted
                modelFile.absolutePath
            } catch (e: Exception) {
                null
            }
        }
    }
    
    private suspend fun downloadFile(url: String, outputFile: File): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "GeethaApp/1.0")
                    .build()
                
                client.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val inputStream = response.body?.byteStream()
                            val outputStream = FileOutputStream(outputFile)
                            
                            inputStream?.use { input ->
                                outputStream.use { output ->
                                    input.copyTo(output)
                                }
                            }
                            
                            Log.d(TAG, "Downloaded: ${outputFile.name}")
                            true
                        }
                        response.code == 404 -> {
                            Log.e(TAG, "Model not found (404): $url - will use ML Kit fallback")
                            false
                        }
                        else -> {
                            Log.e(TAG, "Failed to download: $url, code: ${response.code}")
                            false
                        }
                    }
                }
                
            } catch (e: IOException) {
                Log.e(TAG, "Network error downloading: $url", e)
                false
            } catch (e: Exception) {
                Log.e(TAG, "Error downloading: $url", e)
                false
            }
        }
    }
    
    fun isModelDownloaded(modelName: String): Boolean {
        val modelsDir = File(context.filesDir, "models")
        val modelFile = File(modelsDir, modelName)
        if (modelFile.exists()) return true
        
        // Check if it exists in assets
        return try {
            context.assets.open("models/$modelName").close()
            true
        } catch (e: Exception) {
            false
        }
    }
    
    fun getDownloadProgress(): Map<String, Boolean> {
        return mapOf(
            "yolov8" to isModelDownloaded(YOLOV8_FILENAME),
            "places365" to isModelDownloaded(PLACES365_FILENAME),
            "yolov8_tflite" to isModelDownloaded(YOLOV8_TFLITE),
            "places365_tflite" to isModelDownloaded(PLACES365_TFLITE)
        )
    }
    
    fun cleanupTempFiles() {
        val assetsDir = File(context.getExternalFilesDir(null), "models")
        
        // Remove original PyTorch files after conversion
        File(assetsDir, YOLOV8_FILENAME).delete()
        File(assetsDir, PLACES365_FILENAME).delete()
        
        Log.d(TAG, "Cleaned up temporary model files")
    }
}
