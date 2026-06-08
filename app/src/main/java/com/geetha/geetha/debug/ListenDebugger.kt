package com.geetha.geetha.debug

import android.util.Log
import com.geetha.geetha.controllers.TapController
import kotlinx.coroutines.delay

/**
 * Debug helper for testing Tap-to-Speak flows
 * DEBUG only - not for production
 */
class ListenDebugger(private val tapController: TapController) {
    companion object {
        private const val TAG = "ListenDebugger"
    }
    
    /**
     * Run smoke tests for tap-to-speak functionality
     */
    suspend fun runSmokeTests() {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🧪 Starting ListenDebugger smoke tests")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // Test 1: Basic tap
        Log.d(TAG, "Test 1: Basic tap")
        tapController.onMicButtonTap()
        delay(5000) // Wait for STT
        
        // Test 2: Tap while speaking (interrupt test)
        Log.d(TAG, "Test 2: Tap while speaking (interrupt)")
        tapController.onMicButtonTap()
        delay(2000) // Start speaking
        tapController.onMicButtonTap() // Interrupt
        
        // Test 3: Rapid taps
        Log.d(TAG, "Test 3: Rapid taps")
        repeat(3) {
            tapController.onMicButtonTap()
            delay(1000)
        }
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "✅ Smoke tests completed")
        Log.d(TAG, "═══════════════════════════════════════")
    }
}

