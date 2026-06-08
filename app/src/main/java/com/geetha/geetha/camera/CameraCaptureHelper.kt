package com.geetha.geetha.camera

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.geetha.geetha.utils.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Camera capture helper for single-frame capture
 * Returns center-cropped low-res (640x480) bitmap
 * Accepts LifecycleOwner for camera binding
 */
class CameraCaptureHelper(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {
    companion object {
        private const val TAG = "CameraCaptureHelper"
        private const val TARGET_WIDTH = 640
        private const val TARGET_HEIGHT = 480
    }
    
    private val cameraExecutor: Executor = Executors.newSingleThreadExecutor()
    
    /**
     * Check if camera permission is granted
     */
    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * Capture a single frame as bitmap
     * Returns center-cropped 640x480 bitmap or null if capture fails
     */
    suspend fun captureBitmap(): Bitmap? = withContext(Dispatchers.IO) {
        if (!hasCameraPermission()) {
            Log.e(TAG, "Camera permission not granted")
            throw IllegalStateException("Camera permission required")
        }
        
        try {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val cameraProvider = cameraProviderFuture.await()
            val imageCapture = ImageCapture.Builder()
                .setTargetResolution(android.util.Size(TARGET_WIDTH, TARGET_HEIGHT))
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            
            // Bind camera
            cameraProvider.unbindAll()
            val camera = cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                imageCapture
            )
            
            // Capture image
            val bitmap = suspendCancellableCoroutine<Bitmap?> { continuation ->
                imageCapture.takePicture(
                    cameraExecutor,
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            try {
                                val capturedBitmap = imageProxyToBitmap(image)
                                val croppedBitmap = centerCrop(capturedBitmap, TARGET_WIDTH, TARGET_HEIGHT)
                                continuation.resume(croppedBitmap)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error processing image: ${e.message}", e)
                                continuation.resume(null)
                            } finally {
                                image.close()
                            }
                        }
                        
                        override fun onError(exception: ImageCaptureException) {
                            Log.e(TAG, "Image capture failed: ${exception.message}", exception)
                            continuation.resume(null)
                        }
                    }
                )
            }
            
            // Unbind camera
            cameraProvider.unbindAll()
            
            bitmap
        } catch (e: Exception) {
            Log.e(TAG, "Camera capture error: ${e.message}", e)
            null
        }
    }
    
    /**
     * Convert ImageProxy to Bitmap
     */
    private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
        val yBuffer = imageProxy.planes[0].buffer
        val uBuffer = imageProxy.planes[1].buffer
        val vBuffer = imageProxy.planes[2].buffer
        
        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()
        
        val nv21 = ByteArray(ySize + uSize + vSize)
        
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)
        
        val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
        val outputStream = ByteArrayOutputStream()
        yuvImage.compressToJpeg(
            Rect(0, 0, imageProxy.width, imageProxy.height),
            90,
            outputStream
        )
        
        val jpegArray = outputStream.toByteArray()
        return BitmapFactory.decodeByteArray(jpegArray, 0, jpegArray.size)
    }
    
    /**
     * Center crop bitmap to target dimensions
     */
    private fun centerCrop(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        
        val scale = maxOf(
            targetWidth.toFloat() / width,
            targetHeight.toFloat() / height
        )
        
        val scaledWidth = (width * scale).toInt()
        val scaledHeight = (height * scale).toInt()
        
        val scaledBitmap = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)
        
        val x = (scaledWidth - targetWidth) / 2
        val y = (scaledHeight - targetHeight) / 2
        
        return Bitmap.createBitmap(scaledBitmap, x, y, targetWidth, targetHeight)
    }
}
