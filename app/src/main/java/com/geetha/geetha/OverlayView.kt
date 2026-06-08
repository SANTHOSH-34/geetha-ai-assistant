package com.geetha.geetha

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

class OverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    
    // Keep the paint objects for potential future use but don't draw anything
    private val paint = Paint().apply {
        color = Color.TRANSPARENT
        style = Paint.Style.STROKE
        strokeWidth = 0f
        isAntiAlias = true
    }
    
    private val textPaint = Paint().apply {
        color = Color.TRANSPARENT
        textSize = 0f
        isAntiAlias = true
        setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
    }
    
    private val fillPaint = Paint().apply {
        color = Color.TRANSPARENT
        alpha = 0
        style = Paint.Style.FILL
    }
    
    private val textBackgroundPaint = Paint().apply {
        color = Color.TRANSPARENT
        alpha = 0
        style = Paint.Style.FILL
    }
    
    private var detectionResults = listOf<DetectionResult>()
    private var sceneResult: SceneResult? = null
    private var textBlocks = listOf<TextBlock>()
    private var previewWidth = 0
    private var previewHeight = 0
    
    fun updateDetections(results: List<DetectionResult>) {
        detectionResults = results
        // Don't invalidate to avoid redrawing
    }
    
    fun updateScene(scene: SceneResult?) {
        sceneResult = scene
        // Don't invalidate to avoid redrawing
    }
    
    fun updateTextBlocks(blocks: List<TextBlock>) {
        textBlocks = blocks
        // Don't invalidate to avoid redrawing
    }
    
    fun setPreviewSize(width: Int, height: Int) {
        previewWidth = width
        previewHeight = height
    }
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Don't draw anything - overlay is completely invisible
        // All detection data is still available for processing but not displayed visually
    }
}
