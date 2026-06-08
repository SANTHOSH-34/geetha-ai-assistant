package com.geetha.geetha.debug

import android.util.Log
import com.geetha.geetha.BuildConfig
import com.geetha.geetha.services.VisionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Demo vision runner - dev-only test endpoint
 * Runs vision pipeline on packaged demo images
 */
object DemoVisionRunner {
    private const val TAG = "DemoVisionRunner"
    
    /**
     * Run vision tests on demo images (DEBUG builds only)
     */
    fun runDemoTests(visionService: VisionService) {
        if (!BuildConfig.DEBUG) {
            Log.w(TAG, "Demo tests only available in DEBUG builds")
            return
        }
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "Running demo vision tests...")
        Log.d(TAG, "═══════════════════════════════════════")
        
        CoroutineScope(Dispatchers.Main).launch {
            try {
                // Test with demo person image
                Log.d(TAG, "Testing demo_person.jpg...")
                val personResult = visionService.testWithAssetImage("demo_person.jpg")
                Log.d(TAG, "Person detection: ${personResult.objects.size} objects")
                personResult.objects.forEach { obj ->
                    Log.d(TAG, "  - ${obj.label} (${obj.score}, ${obj.getRelativePosition()}, ${obj.getApproximateDistance()})")
                }
                
                // Test with demo text image
                Log.d(TAG, "Testing demo_text.jpg...")
                val textResult = visionService.testWithAssetImage("demo_text.jpg")
                Log.d(TAG, "Text detection: ${textResult.ocrTexts.size} text blocks")
                textResult.ocrTexts.forEach { text ->
                    Log.d(TAG, "  - $text")
                }
                
                Log.d(TAG, "═══════════════════════════════════════")
                Log.d(TAG, "Demo tests complete")
                Log.d(TAG, "═══════════════════════════════════════")
            } catch (e: Exception) {
                Log.e(TAG, "Demo test error: ${e.message}", e)
            }
        }
    }
}

