package com.geetha.geetha.debug

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.geetha.geetha.BuildConfig
import com.geetha.geetha.permission.PermissionManager
import com.geetha.geetha.utils.AppOpsUtils
import com.geetha.geetha.voice.SpeechController
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/**
 * Diagnostics helper - dumps app state for debugging
 */
class DiagnosticsHelper(private val context: Context) {
    companion object {
        private const val TAG = "DiagnosticsHelper"
        private const val DIAGNOSTIC_FILE = "geetha_diagnostic.txt"
    }
    
    /**
     * Generate comprehensive diagnostics report
     */
    fun generateDiagnostics(
        speechController: SpeechController? = null,
        permissionManager: PermissionManager? = null
    ): String {
        val sb = StringBuilder()
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        
        sb.appendLine("═══════════════════════════════════════")
        sb.appendLine("Geetha Diagnostics Report")
        sb.appendLine("Generated: $timestamp")
        sb.appendLine("═══════════════════════════════════════")
        sb.appendLine()
        
        // Device Info
        sb.appendLine("📱 Device Information:")
        sb.appendLine("  Manufacturer: ${Build.MANUFACTURER}")
        sb.appendLine("  Model: ${Build.MODEL}")
        sb.appendLine("  Android Version: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        sb.appendLine("  App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        sb.appendLine()
        
        // Permissions
        sb.appendLine("🔐 Permissions:")
        if (permissionManager != null) {
            sb.appendLine(permissionManager.getPermissionStatusSummary())
        } else {
            val pm = PermissionManager(context as? android.app.Activity ?: return "Context is not Activity")
            sb.appendLine(pm.getPermissionStatusSummary())
        }
        sb.appendLine()
        
        // AppOps
        sb.appendLine("🔧 AppOps Status:")
        val micAppOps = AppOpsUtils.isMicrophoneAppOpsAllowed(context)
        sb.appendLine("  Microphone AppOps: ${if (micAppOps) "✅ ALLOWED" else "❌ BLOCKED"}")
        sb.appendLine()
        
        // API Keys
        sb.appendLine("🔑 API Keys Status:")
        sb.appendLine("  OpenAI: ${if (BuildConfig.OPENAI_API_KEY.isNotBlank()) "✅ Present" else "❌ Missing"}")
        sb.appendLine("  Serper: ${if (BuildConfig.SERPER_API_KEY.isNotBlank()) "✅ Present" else "❌ Missing"}")
        sb.appendLine("  OpenWeather: ${if (BuildConfig.OPENWEATHER_KEY.isNotBlank()) "✅ Present" else "❌ Missing"}")
        sb.appendLine("  Google Geocode: ${if (BuildConfig.GOOGLE_GEOCODE_KEY.isNotBlank()) "✅ Present" else "❌ Missing"}")
        sb.appendLine("  YouTube: ${if (BuildConfig.YOUTUBE_API_KEY.isNotBlank()) "✅ Present" else "❌ Missing"}")
        sb.appendLine()
        
        // Speech Controller
        if (speechController != null) {
            sb.appendLine("🎤 Speech Controller:")
            sb.appendLine(speechController.getDiagnostics())
            sb.appendLine()
        }
        
        // Network
        sb.appendLine("🌐 Network:")
        try {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            val network = connectivityManager?.activeNetwork
            val capabilities = connectivityManager?.getNetworkCapabilities(network)
            val hasInternet = capabilities?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            sb.appendLine("  Internet: ${if (hasInternet) "✅ Connected" else "❌ Disconnected"}")
        } catch (e: Exception) {
            sb.appendLine("  Internet: ⚠️ Unknown (${e.message})")
        }
        sb.appendLine()
        
        // Camera
        sb.appendLine("📷 Camera:")
        val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        sb.appendLine("  Available: ${if (hasCamera) "✅ Yes" else "❌ No"}")
        sb.appendLine()
        
        // Models
        sb.appendLine("🤖 ML Models:")
        val modelsDir = File(context.filesDir, "models")
        if (modelsDir.exists()) {
            val models = modelsDir.listFiles()?.map { it.name } ?: emptyList()
            if (models.isNotEmpty()) {
                models.forEach { model ->
                    sb.appendLine("  ✅ $model")
                }
            } else {
                sb.appendLine("  ⚠️ No models found in files directory")
            }
        } else {
            sb.appendLine("  ⚠️ Models directory does not exist")
        }
        
        // Check assets
        try {
            val assets = context.assets.list("models")
            if (assets != null && assets.isNotEmpty()) {
                sb.appendLine("  Assets models:")
                assets.forEach { model ->
                    sb.appendLine("    ✅ $model")
                }
            }
        } catch (e: Exception) {
            sb.appendLine("  ⚠️ Could not list assets/models: ${e.message}")
        }
        sb.appendLine()
        
        sb.appendLine("═══════════════════════════════════════")
        sb.appendLine("End of Diagnostics Report")
        sb.appendLine("═══════════════════════════════════════")
        
        return sb.toString()
    }
    
    /**
     * Save diagnostics to file
     */
    fun saveDiagnosticsToFile(
        speechController: SpeechController? = null,
        permissionManager: PermissionManager? = null
    ): File? {
        return try {
            val diagnostics = generateDiagnostics(speechController, permissionManager)
            val file = File(context.getExternalFilesDir(null), DIAGNOSTIC_FILE)
            file.writeText(diagnostics)
            Log.d(TAG, "Diagnostics saved to: ${file.absolutePath}")
            file
        } catch (e: Exception) {
            Log.e(TAG, "Error saving diagnostics", e)
            null
        }
    }
}

