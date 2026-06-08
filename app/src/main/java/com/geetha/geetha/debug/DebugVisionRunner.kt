package com.geetha.geetha.debug

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.geetha.geetha.models.VisionSummary
import com.geetha.geetha.services.VisionStreamService
import kotlinx.coroutines.runBlocking

/**
 * Debug-only utility to run vision pipeline on demo images
 * Not intended for production use
 */
object DebugVisionRunner {
    private const val TAG = "DebugVisionRunner"
    
    /**
     * Run vision on demo image from resources
     */
    fun runOnDemoImage(context: Context, resourceId: Int): VisionSummary? {
        return runBlocking {
            try {
                Log.d(TAG, "Loading demo image from resource $resourceId")
                val bitmap = BitmapFactory.decodeResource(context.resources, resourceId)
                if (bitmap == null) {
                    Log.e(TAG, "Failed to decode demo image")
                    return@runBlocking null
                }
                
                // Note: This is a simplified version - actual implementation would use VisionService
                // For now, just log that we would process it
                Log.d(TAG, "Demo image loaded: ${bitmap.width}x${bitmap.height}")
                Log.d(TAG, "Vision processing would run here (requires VisionService integration)")
                
                // Return empty summary for now
                com.geetha.geetha.models.VisionSummary(
                    objects = emptyList(),
                    ocrTexts = emptyList()
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error processing demo image: ${e.message}", e)
                null
            }
        }
    }
    
    /**
     * Run vision stream on demo images and log results
     */
    fun runVisionStreamTests(context: Context) {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "Starting Vision Stream Debug Tests")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // Test with demo images if available
        try {
            val personImageId = context.resources.getIdentifier("demo_person", "raw", context.packageName)
            if (personImageId != 0) {
                Log.d(TAG, "Testing with demo_person.jpg")
                val result = runOnDemoImage(context, personImageId)
                Log.d(TAG, "Result: ${result?.objects?.size ?: 0} objects, ${result?.ocrTexts?.size ?: 0} OCR texts")
            }
            
            val textImageId = context.resources.getIdentifier("demo_text", "raw", context.packageName)
            if (textImageId != 0) {
                Log.d(TAG, "Testing with demo_text.jpg")
                val result = runOnDemoImage(context, textImageId)
                Log.d(TAG, "Result: ${result?.objects?.size ?: 0} objects, ${result?.ocrTexts?.size ?: 0} OCR texts")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in vision stream tests: ${e.message}", e)
        }
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "Vision Stream Debug Tests Complete")
        Log.d(TAG, "═══════════════════════════════════════")
    }
}

