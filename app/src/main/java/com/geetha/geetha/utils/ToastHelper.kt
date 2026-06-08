package com.geetha.geetha.utils

import android.content.Context
import android.widget.Toast
import android.util.Log

/**
 * Helper to prevent toast spam - throttles toasts to avoid "queued 5 toasts" errors
 */
object ToastHelper {
    private const val TAG = "ToastHelper"
    private var lastToast: Toast? = null
    private var lastShownAt = 0L
    private const val MIN_INTERVAL_MS = 1500L
    
    /**
     * Show toast with rate limiting
     */
    fun show(context: Context, text: String) {
        val now = System.currentTimeMillis()
        if (now - lastShownAt < MIN_INTERVAL_MS) {
            Log.d(TAG, "Toast suppressed (shown ${now - lastShownAt}ms ago)")
            return
        }
        lastShownAt = now
        lastToast?.cancel()
        lastToast = Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).also { it.show() }
    }
    
    /**
     * Legacy method for backward compatibility
     */
    fun showToast(toast: Toast, minIntervalMs: Long = MIN_INTERVAL_MS) {
        val now = System.currentTimeMillis()
        if (now - lastShownAt < minIntervalMs) {
            Log.d(TAG, "Toast suppressed (shown ${now - lastShownAt}ms ago)")
            return
        }
        lastShownAt = now
        lastToast?.cancel()
        lastToast = toast
        toast.show()
    }
}

