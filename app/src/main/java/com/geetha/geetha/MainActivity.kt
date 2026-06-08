package com.geetha.geetha

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.widget.Toast
import com.geetha.geetha.utils.ToastHelper
import com.geetha.geetha.utils.TtsManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    
    private lateinit var cameraExecutor: ExecutorService
    
    // Core components
    private lateinit var yoloHelper: ObjectDetectionHelper
    private lateinit var sceneRecognizer: SceneRecognizer
    private lateinit var ocrHelper: OCRHelper
    private lateinit var tesseractOCRHelper: TesseractOCRHelper
    private lateinit var translationHelper: TranslationHelper
    private lateinit var ttsHelper: TTSHelper
    private lateinit var speechRecognizer: SpeechRecognizerHelper
    private lateinit var languageDetector: LanguageDetector
    private lateinit var chatGPTHelper: EnhancedChatGPTHelper
    private lateinit var modelDownloader: ModelDownloader
    // Core Services (Production-Grade)
    private lateinit var voiceService: com.geetha.geetha.services.VoiceService
    private lateinit var serperSearchService: com.geetha.geetha.services.SerperSearchService
    private lateinit var llmServiceV2: com.geetha.geetha.services.LLMServiceV2
    private lateinit var intentRouterV2: com.geetha.geetha.services.IntentRouterV2
    private lateinit var localQueryService: com.geetha.geetha.services.LocalQueryService
    private lateinit var visionService: com.geetha.geetha.services.VisionService
    private var visionStreamService: com.geetha.geetha.services.VisionStreamService? = null
    private lateinit var locationService: com.geetha.geetha.services.LocationService
    private lateinit var contactService: com.geetha.geetha.services.ContactService
    private lateinit var phoneService: com.geetha.geetha.services.PhoneService
    private lateinit var appLaunchService: com.geetha.geetha.services.AppLaunchService
    private lateinit var youtubeService: com.geetha.geetha.services.YouTubeService
    private lateinit var weatherService: com.geetha.geetha.services.WeatherService
    private lateinit var setupService: com.geetha.geetha.services.SetupService
    private lateinit var historyService: com.geetha.geetha.services.HistoryService
    private lateinit var permissionHelper: com.geetha.geetha.services.PermissionHelper
    private lateinit var permissionHelperV2: com.geetha.geetha.utils.PermissionHelperV2.InstanceHelper
    private lateinit var connectivityService: com.geetha.geetha.services.ConnectivityService
    private var tapController: com.geetha.geetha.controllers.TapController? = null
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    
    // Legacy services (for backward compatibility)
    private lateinit var webSearchService: com.geetha.geetha.services.WebSearchService
    private lateinit var llmService: com.geetha.geetha.services.LLMService
    private lateinit var intentRouter: com.geetha.geetha.services.IntentRouter
    
    // State management
    private var isPassiveMode = true
    private var isListening = false
    private var currentLanguage = TranslationHelper.ENGLISH
    private var userInputLanguage = TranslationHelper.ENGLISH
    private var vibrationEnabled = true
    private var autoReadText = true
    private var detectionInterval = 3 // seconds - optimized for better responsiveness
    private var openAIApiKey = ""
    private var tokenUsage = 0
    private var tokenLimit = 100000
    
    // Detection results cache
    private var lastDetectionResults = listOf<DetectionResult>()
    private var lastSceneResult: SceneResult? = null
    private var lastTextBlocks = listOf<TextBlock>()
    private var lastSpokenText: String? = null
    private var lastSpokenTime = 0L // Track when we last spoke to prevent excessive speech
    
    // Camera
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var camera: Camera? = null
    
    // Permission launcher
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        handlePermissionResult(permissions)
    }
    
    // System speech recognition launcher (fallback when on-device fails)
    private val systemSpeechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val results = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val text = results?.firstOrNull()?.trim() ?: ""
            if (text.isNotBlank()) {
                android.util.Log.d("MainActivity", "System speech result: '$text'")
                // Route to IntentRouter
                lifecycleScope.launch {
                    try {
                        val recognized = com.geetha.geetha.models.RecognizedResult(text, "en", confidence = 0.85f)
                        val reply = intentRouterV2.handleRecognizedText(recognized)
                        if (reply.text.isNotBlank()) {
                            voiceService.speak(reply.text, reply.langCode, interruptible = true)
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("MainActivity", "Error handling system speech result", e)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        cameraExecutor = Executors.newSingleThreadExecutor()
        
        initializeComponents()
        setupUI()
        
        // Request all permissions on startup (immediately, not in coroutine)
        requestAllPermissionsComprehensiveSync()
        
        // Run setup flow if first launch
        lifecycleScope.launch {
            if (!setupService.isSetupComplete()) {
                setupService.oneTapSetupFlow()
            }
            checkPermissions()
        }
    }
    
    private fun initializeComponents() {
        // Lightweight UI components on main thread
        yoloHelper = ObjectDetectionHelper(this)
        sceneRecognizer = SceneRecognizer(this)
        ocrHelper = OCRHelper(this)
        tesseractOCRHelper = TesseractOCRHelper(this)
        translationHelper = TranslationHelper(this)
        ttsHelper = TTSHelper(this)
        speechRecognizer = SpeechRecognizerHelper(this)
        languageDetector = LanguageDetector(this)
        chatGPTHelper = EnhancedChatGPTHelper(this)
        modelDownloader = ModelDownloader(this)
        
        // Move heavy model downloads off main thread
        lifecycleScope.launch(Dispatchers.Default) {
            try {
                modelDownloader.downloadModels()
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Model download failed (will use ML Kit fallback)", e)
            }
        }
        // Initialize TtsManager early
        TtsManager.init(this)
        
        // Initialize core services
        voiceService = com.geetha.geetha.services.VoiceService(this)
        localQueryService = com.geetha.geetha.services.LocalQueryService()
        serperSearchService = com.geetha.geetha.services.SerperSearchService(this)
        llmServiceV2 = com.geetha.geetha.services.LLMServiceV2(this, serperSearchService)
        visionService = com.geetha.geetha.services.VisionService(this)
        visionService.setLifecycleOwner(this)
        // Initialize VisionStreamService for realtime vision (will be started when CameraX preview is available)
        visionStreamService = com.geetha.geetha.services.VisionStreamService(this)
        locationService = com.geetha.geetha.services.LocationService(this)
        contactService = com.geetha.geetha.services.ContactService(this)
        // Note: Services that need TTS will use VoiceService instead
        // For now, create a temporary TTS instance for services that still need it
        val tempTts = android.speech.tts.TextToSpeech(this) { }
        phoneService = com.geetha.geetha.services.PhoneService(this, tempTts)
        appLaunchService = com.geetha.geetha.services.AppLaunchService(this, tempTts)
        youtubeService = com.geetha.geetha.services.YouTubeService(this)
        weatherService = com.geetha.geetha.services.WeatherService()
        historyService = com.geetha.geetha.services.HistoryService(this, tempTts)
        connectivityService = com.geetha.geetha.services.ConnectivityService(this)
        permissionHelper = com.geetha.geetha.services.PermissionHelper(this, tempTts)
        permissionHelperV2 = com.geetha.geetha.utils.PermissionHelperV2.InstanceHelper(this)
        setupService = com.geetha.geetha.services.SetupService(this, permissionHelper, tempTts)
        
        // Initialize new services (SearchClient, WeatherClient, etc. are already used by IntentRouterV2)
        // These are initialized automatically when IntentRouterV2 is created
        android.util.Log.d("MainActivity", "✅ All services initialized")
        
        // Initialize enhanced intent router with all services
        // Pass VisionStreamService if available, otherwise VisionService
        intentRouterV2 = com.geetha.geetha.services.IntentRouterV2(
            context = this,
            localQueryService = localQueryService,
            llmService = llmServiceV2,
            visionService = visionStreamService ?: visionService, // Prefer stream service if available
            contactService = contactService,
            phoneService = phoneService,
            appLaunchService = appLaunchService,
            youtubeService = youtubeService,
            weatherService = weatherService,
            locationService = locationService
        )
        
        // Initialize TapController
        android.util.Log.d("MainActivity", "Initializing TapController...")
        tapController = com.geetha.geetha.controllers.TapController(
            activity = this,
            voiceService = voiceService,
            intentRouter = intentRouterV2,
            permissionHelper = permissionHelperV2,
            scope = appScope,
            getCloudOptIn = { setupService.isCloudOptedIn() }, // Get cloud opt-in from setup service
            systemSpeechLauncher = systemSpeechLauncher // Pass system speech fallback
        )
        android.util.Log.d("MainActivity", "✅ TapController initialized: ${if (tapController != null) "ready" else "NULL"}")
        
        // Legacy services (for backward compatibility)
        webSearchService = com.geetha.geetha.services.WebSearchService(this)
        llmService = com.geetha.geetha.services.LLMService(this, webSearchService)
        intentRouter = com.geetha.geetha.services.IntentRouter(this, localQueryService, llmService)
        
        // Load settings
        loadSettings()
        
        // Validate API keys and show status
        lifecycleScope.launch {
            validateApiKeys()
            checkAndDownloadModels()
        }
    }
    
    private fun setupUI() {
        // Mode toggle - use SwitchMaterial instead of View
        findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.mode_switch).setOnCheckedChangeListener { _, isChecked ->
            isPassiveMode = isChecked
            toggleMode()
        }
        
        // Microphone button - use TapController
        val micButton = findViewById<View>(R.id.microphone_btn)
        if (micButton == null) {
            android.util.Log.e("MainActivity", "❌ microphone_btn not found in layout!")
        } else {
            android.util.Log.d("MainActivity", "✅ microphone_btn found, setting click listener...")
            micButton.setOnClickListener {
                android.util.Log.d("MainActivity", "═══════════════════════════════════════")
                android.util.Log.d("MainActivity", "🎤🎤🎤 MICROPHONE BUTTON CLICKED 🎤🎤🎤")
                android.util.Log.d("MainActivity", "tapController=${if (tapController != null) "ready" else "NULL"}")
                android.util.Log.d("MainActivity", "═══════════════════════════════════════")
                if (tapController == null) {
                    android.util.Log.e("MainActivity", "❌ TapController is NULL - cannot handle mic tap!")
                    ToastHelper.show(this, "App not ready. Please wait...")
                    return@setOnClickListener
                }
                try {
                    tapController?.onMicButtonTap()
                    android.util.Log.d("MainActivity", "✅ onMicButtonTap() called")
                } catch (e: Exception) {
                    android.util.Log.e("MainActivity", "❌ Error calling onMicButtonTap: ${e.message}", e)
                    e.printStackTrace()
                    ToastHelper.show(this, "Error: ${e.message}")
                }
            }
            android.util.Log.d("MainActivity", "✅ Microphone button click listener set")
        }

        // Emergency button
        findViewById<View>(R.id.emergency_btn).setOnClickListener {
            handleEmergency()
        }

        // Settings button - long press to grant all permissions
        findViewById<View>(R.id.settings_btn).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.settings_btn).setOnLongClickListener {
            // Long press to grant all permissions
            requestAllPermissionsComprehensiveSync()
            true
        }
        
        // Emergency button - long press to grant all permissions
        findViewById<View>(R.id.emergency_btn).setOnLongClickListener {
            requestAllPermissionsComprehensiveSync()
            true
        }
        
        // Diagnostics: Long-press microphone button twice quickly
        var lastMicLongPress = 0L
        findViewById<View>(R.id.microphone_btn).setOnLongClickListener {
            val now = System.currentTimeMillis()
            if (now - lastMicLongPress < 1000 && lastMicLongPress > 0) {
                // Double long-press detected - show diagnostics
                showDiagnostics()
                lastMicLongPress = 0
            } else {
                lastMicLongPress = now
            }
            true
        }
        
        // Set initial mode
        updateModeUI()
        
        // Start passive mode detection if in passive mode
        if (isPassiveMode) {
            startPassiveModeDetection()
        }
    }
    
    private fun toggleMode() {
        updateModeUI()
        
        if (isPassiveMode) {
            startPassiveModeDetection()
            ToastHelper.showToast(Toast.makeText(this@MainActivity, "Passive Mode: I'll speak what I see automatically", Toast.LENGTH_LONG))
            // Clear any previous AI response
            findViewById<android.widget.TextView>(R.id.detection_result).text = "Passive Mode Active"
        } else {
            stopPassiveModeDetection()
            ToastHelper.showToast(Toast.makeText(this@MainActivity, "Active Mode: Ask me anything - time, weather, jokes, navigation, etc.", Toast.LENGTH_LONG))
            // Clear detection result for active mode
            findViewById<android.widget.TextView>(R.id.detection_result).text = "Active Mode - Ask me anything!"
        }
    }
    
    private fun updateModeUI() {
        val modeLabel = findViewById<android.widget.TextView>(R.id.mode_label)
        val modeSwitch = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.mode_switch)
        
        if (isPassiveMode) {
            modeLabel.text = "Passive Mode"
            modeSwitch.isChecked = true
        } else {
            modeLabel.text = "Active Mode"
            modeSwitch.isChecked = false
        }
    }
    
    private var passiveModeJob: Job? = null
    private var lastSpokenObjects: Set<String> = emptySet()
    private var lastSpokenTimePassive: Long = 0
    private val minTimeBetweenPassiveSpeech = 2000L // 2 seconds between detections
    
    private fun startPassiveModeDetection() {
        // Cancel any existing job
        passiveModeJob?.cancel()
        lastSpokenObjects = emptySet()
        lastSpokenTimePassive = 0
        
        passiveModeJob = lifecycleScope.launch(Dispatchers.Default) {
            while (isPassiveMode) {
                try {
                    // Use VisionStreamService for continuous object detection
                    val visionSummary = visionStreamService?.getLatest(3000) // Get latest within 3 seconds
                    
                    if (visionSummary != null && visionSummary.objects.isNotEmpty()) {
                        // Process detected objects
                        val detectedObjects = visionSummary.objects
                        val objectLabels = detectedObjects.map { it.label }.toSet()
                        
                        // Only speak if objects changed or enough time passed
                        val currentTime = System.currentTimeMillis()
                        val timeSinceLastSpoken = currentTime - lastSpokenTimePassive
                        
                        if (objectLabels != lastSpokenObjects && timeSinceLastSpoken > minTimeBetweenPassiveSpeech) {
                            // Build natural description
                            val description = buildPassiveModeDescription(detectedObjects)
                            
                            if (description.isNotBlank()) {
                                lastSpokenObjects = objectLabels
                                lastSpokenTimePassive = currentTime
                                
                                // Speak on main thread
                                withContext(Dispatchers.Main) {
                                    val translated = translationHelper.translateText(description, currentLanguage)
                                    voiceService.speak(translated, currentLanguage, interruptible = true)
                                    
                                    // Update UI
                                    findViewById<android.widget.TextView>(R.id.detection_result).text = 
                                        "Passive Mode: $description"
                                }
                            }
                        }
                    }
                    
                    // Check OCR text if available
                    if (visionSummary?.ocrTexts?.isNotEmpty() == true) {
                        val ocrText = visionSummary.ocrTexts.joinToString(", ")
                        val currentTime = System.currentTimeMillis()
                        val timeSinceLastSpoken = currentTime - lastSpokenTimePassive
                        
                        if (timeSinceLastSpoken > minTimeBetweenPassiveSpeech && ocrText != lastSpokenText) {
                            lastSpokenTimePassive = currentTime
                            withContext(Dispatchers.Main) {
                                val translated = translationHelper.translateText(ocrText, currentLanguage)
                                voiceService.speak(translated, currentLanguage, interruptible = true)
                                lastSpokenText = ocrText
                            }
                        }
                    }
                    
                    // Wait before next check (shorter interval for more responsive detection)
                    delay(1500L) // Check every 1.5 seconds
                } catch (e: Exception) {
                    android.util.Log.e("MainActivity", "Error in passive mode detection: ${e.message}", e)
                    delay(2000L) // Wait longer on error
                }
            }
        }
    }
    
    /**
     * Build natural description for passive mode from detected objects
     * Applies inference to convert generic labels to specific object names
     */
    private fun buildPassiveModeDescription(objects: List<com.geetha.geetha.models.SceneObject>): String {
        if (objects.isEmpty()) return ""
        
        // Sort by area (largest first) and take top 3
        val topObjects = objects.sortedByDescending { it.areaPercent }.take(3)
        
        // Apply inference to convert generic labels to specific objects
        val inferredObjects = topObjects.map { obj ->
            val inferredLabel = inferObjectForPassiveMode(obj.label, obj.areaPercent, obj.score, topObjects.map { it.label })
            obj.copy(label = inferredLabel)
        }
        
        return when (inferredObjects.size) {
            1 -> {
                val obj = inferredObjects[0]
                when {
                    obj.label == "wall" -> "I see a wall in front of you"
                    obj.label == "shoes" || obj.label == "footwear" -> "I see shoes in front of you"
                    obj.label == "trees" -> "You are in front of trees"
                    obj.label == "road" -> "You are in front of a road"
                    obj.label == "stairs" -> "There are stairs in front of you"
                    obj.label == "door" -> "There is a door in front of you"
                    obj.label == "window" -> "There is a window in front of you"
                    obj.label == "person" -> "I see a person in front of you"
                    obj.label == "backpack" -> "I see a backpack in front of you"
                    obj.label == "laptop" -> "I see a laptop in front of you"
                    obj.label == "bottle" -> "I see a bottle in front of you"
                    obj.label == "book" -> "I see a book in front of you"
                    obj.label == "chair" -> "There is a chair in front of you"
                    obj.label == "table" -> "There is a table in front of you"
                    obj.label == "bike" -> "I see a bike in front of you"
                    obj.label == "scooter" -> "I see a scooter in front of you"
                    obj.label == "car" -> "I see a car in front of you"
                    obj.label == "dog" -> "I see a dog in front of you"
                    obj.label == "cat" -> "I see a cat in front of you"
                    else -> "There is a ${obj.label} in front of you"
                }
            }
            2 -> {
                val obj1 = inferredObjects[0]
                val obj2 = inferredObjects[1]
                when {
                    (obj1.label == "trees" || obj2.label == "trees") && 
                    (obj1.label == "road" || obj2.label == "road") -> 
                        "You are in front of trees and a road"
                    else -> "I see ${obj1.label} and ${obj2.label} in front of you"
                }
            }
            else -> {
                val firstTwo = inferredObjects.take(2).joinToString(" and ") { it.label }
                "I see $firstTwo in front of you, and ${inferredObjects.size - 2} more objects"
            }
        }
    }
    
    /**
     * Infer specific object from generic label (same logic as IntentRouterV2)
     */
    private fun inferObjectForPassiveMode(
        label: String, 
        areaPercent: Float, 
        score: Float, 
        otherObjects: List<String>
    ): String {
        val lower = label.lowercase()
        
        // If already a specific object, keep it
        val specificObjects = listOf(
            "person", "laptop", "computer", "backpack", "bag", "book", "phone", "bottle", 
            "cup", "chair", "table", "bed", "sofa", "couch", "clothes", "tree", "trees", "road", 
            "car", "bike", "scooter", "tv", "keyboard", "pen", "knife", "shoes", "door", 
            "window", "stairs", "wall", "building", "pothole", "mouse", "remote", "umbrella",
            "clock", "vase", "scissors", "microwave", "oven", "refrigerator", "sink", "toilet",
            "dog", "cat", "bird", "animal"
        )
        
        if (specificObjects.any { lower.contains(it) }) {
            return when {
                lower.contains("laptop") || lower.contains("computer") -> "laptop"
                lower.contains("backpack") -> "backpack"
                lower.contains("bag") || lower.contains("handbag") -> "bag"
                lower.contains("book") -> "book"
                lower.contains("phone") || lower.contains("mobile") -> "phone"
                lower.contains("bottle") -> "bottle"
                lower.contains("cup") || lower.contains("mug") -> "cup"
                lower.contains("chair") -> "chair"
                lower.contains("table") || lower.contains("desk") -> "table"
                lower.contains("bed") -> "bed"
                lower.contains("sofa") || lower.contains("couch") -> "sofa"
                lower.contains("clothes") || lower.contains("cloth") -> "clothes"
                lower.contains("shoes") || lower.contains("shoe") || lower.contains("sandal") || 
                lower.contains("flip") || lower.contains("sneaker") || lower.contains("boot") || 
                lower.contains("footwear") -> "shoes"
                lower.contains("person") || lower.contains("people") -> "person"
                lower.contains("bike") || lower.contains("bicycle") -> "bike"
                lower.contains("scooter") || lower.contains("motorcycle") -> "scooter"
                lower.contains("tv") || lower.contains("television") -> "tv"
                lower.contains("keyboard") -> "keyboard"
                lower.contains("pen") || lower.contains("pencil") -> "pen"
                lower.contains("knife") -> "knife"
                lower.contains("door") -> "door"
                lower.contains("window") -> "window"
                lower.contains("stairs") || lower.contains("stair") || lower.contains("step") || lower.contains("steps") -> "stairs"
                lower.contains("wall") -> "wall"
                lower.contains("building") -> "building"
                lower.contains("pothole") || lower.contains("hole") -> "pothole"
                lower.contains("tree") || lower.contains("trees") -> "trees"
                lower.contains("road") || lower.contains("street") || lower.contains("path") -> "road"
                lower.contains("car") || lower.contains("vehicle") -> "car"
                lower.contains("dog") -> "dog"
                lower.contains("cat") -> "cat"
                lower.contains("bird") -> "bird"
                lower.contains("animal") -> "animal"
                lower.contains("mouse") -> "mouse"
                lower.contains("remote") -> "remote"
                lower.contains("umbrella") -> "umbrella"
                lower.contains("clock") || lower.contains("watch") -> "clock"
                lower.contains("vase") -> "vase"
                lower.contains("scissors") -> "scissors"
                lower.contains("microwave") -> "microwave"
                lower.contains("oven") -> "oven"
                lower.contains("refrigerator") -> "refrigerator"
                lower.contains("sink") -> "sink"
                lower.contains("toilet") -> "toilet"
                else -> label // Keep original if already specific
            }
        }
        
        // Generic labels - infer from context (size, position, other objects)
        return when {
            lower.contains("home_item") || lower.contains("home good") -> {
                when {
                    areaPercent > 0.20f -> "chair" // Very large = furniture (chair, sofa, bed)
                    areaPercent > 0.12f -> "table" // Large = table or desk
                    areaPercent > 0.08f -> "laptop" // Medium-large = laptop or tablet
                    areaPercent > 0.04f && score > 0.4f -> "bottle" // Medium = container
                    areaPercent > 0.02f -> "book" // Small-medium = book or small item
                    areaPercent > 0.01f -> "pen" // Very small = pen, knife, small tool
                    otherObjects.any { it.contains("book") } -> "table" // Book nearby = table
                    otherObjects.any { it.contains("laptop") } -> "table" // Laptop nearby = table/desk
                    else -> "item"
                }
            }
            lower.contains("fashion_item") || lower.contains("fashion good") -> {
                when {
                    areaPercent > 0.10f -> "backpack" // Large = backpack
                    areaPercent > 0.05f -> "bag" // Medium-large = bag
                    areaPercent > 0.02f -> "shoes" // Medium = shoes or footwear
                    areaPercent > 0.01f -> "clothes" // Small = clothes
                    otherObjects.any { it.contains("person") } -> "clothes" // Person nearby = clothes
                    otherObjects.any { it.contains("floor") || it.contains("ground") } -> "shoes" // On ground = shoes
                    else -> "bag" // Default to bag
                }
            }
            lower.contains("electronic_device") -> {
                when {
                    areaPercent > 0.15f -> "tv" // Very large = TV
                    areaPercent > 0.06f -> "laptop" // Large = laptop
                    areaPercent > 0.02f -> "phone" // Medium = phone
                    areaPercent > 0.01f -> "remote" // Small = remote or mouse
                    else -> "phone" // Default to phone
                }
            }
            lower.contains("food") -> {
                when {
                    areaPercent > 0.04f -> "bottle" // Large = bottle
                    areaPercent > 0.02f -> "cup" // Medium = cup
                    areaPercent > 0.01f -> "container" // Small = container
                    else -> "bottle" // Default to bottle
                }
            }
            lower.contains("detected_item") || lower == "item" || lower == "object" -> {
                when {
                    areaPercent > 0.20f -> "chair" // Very large = furniture
                    areaPercent > 0.12f -> "table" // Large = table
                    areaPercent > 0.08f && otherObjects.any { it.contains("person") } -> "scooter" // Large + person = vehicle
                    areaPercent > 0.05f -> "bottle" // Medium-large = container
                    areaPercent > 0.03f -> "book" // Medium = book
                    areaPercent > 0.02f -> "shoes" // Medium-small = shoes or bag
                    areaPercent > 0.01f -> "pen" // Small = pen or small tool
                    otherObjects.any { it.contains("book") } -> "table"
                    otherObjects.any { it.contains("person") } -> "bag" // Person nearby = bag/clothes
                    otherObjects.any { it.contains("wall") || it.contains("door") } -> "door" // Near wall/door = door/window
                    else -> "item"
                }
            }
            else -> label // Keep original if not recognized
        }
    }
    
    
    private fun stopPassiveModeDetection() {
        passiveModeJob?.cancel()
        passiveModeJob = null
        lastSpokenObjects = emptySet()
        lastSpokenTimePassive = 0
    }
    
    private fun toggleVoiceRecognition() {
        if (isListening) {
            speechRecognizer.stopListening()
            isListening = false
            findViewById<android.widget.TextView>(R.id.detection_result).text = "Active Mode - Ask me anything!"
        } else {
            // Start listening with user's preferred language
            speechRecognizer.startListening(currentLanguage)
            isListening = true
            
            // Listen for results
            lifecycleScope.launch {
                speechRecognizer.getResults().collect { result ->
                    findViewById<android.widget.TextView>(R.id.detection_result).text = "Processing: $result"
                    handleVoiceCommand(result)
                    isListening = false
                }
            }
            
            // Listen for errors
            lifecycleScope.launch {
                speechRecognizer.getErrors().collect { error ->
                    ToastHelper.showToast(Toast.makeText(this@MainActivity, error, Toast.LENGTH_SHORT))
                    findViewById<android.widget.TextView>(R.id.detection_result).text = "Active Mode - Ask me anything!"
                    isListening = false
                }
            }
        }
    }
    
    private suspend fun handleVoiceCommand(command: String) {
        // Auto-detect language of user input
        userInputLanguage = languageDetector.detectLanguage(command)
        
        // Translate command to English for processing
        val englishCommand = if (userInputLanguage != TranslationHelper.ENGLISH) {
            translationHelper.translateText(command, TranslationHelper.ENGLISH)
        } else {
            command
        }
        
        if (isPassiveMode) {
            // Passive Mode: Only respond to vision-related commands
            handlePassiveModeCommand(englishCommand)
        } else {
            // Active Mode: Handle all types of questions using ChatGPT
            handleActiveModeCommand(englishCommand)
        }
    }
    
    private suspend fun handlePassiveModeCommand(englishCommand: String) {
        val lowerCommand = englishCommand.lowercase()
        
        when {
            // Scene and environment commands
            lowerCommand.contains("describe scene") || lowerCommand.contains("what do you see") || 
            lowerCommand.contains("what's around") || lowerCommand.contains("describe environment") -> {
                runDetection()
                val description = buildMinimalDescription()
                val translated = translationHelper.translateText(description, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            // Object detection commands
            lowerCommand.contains("detect objects") || lowerCommand.contains("what objects") || 
            lowerCommand.contains("what's in front") || lowerCommand.contains("identify objects") ||
            lowerCommand.contains("count objects") || lowerCommand.contains("what objects do you see") -> {
                runDetection()
                val objectDescription = buildMinimalObjectDescription()
                val translated = translationHelper.translateText(objectDescription, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            // Text reading commands
            lowerCommand.contains("read text") || lowerCommand.contains("read sign") || 
            lowerCommand.contains("read label") || lowerCommand.contains("what does the text say") ||
            lowerCommand.contains("read screen") || lowerCommand.contains("read signboard") -> {
                runDetection()
                val textDescription = buildMinimalTextDescription()
                val translated = translationHelper.translateText(textDescription, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            // Specific object detection
            lowerCommand.contains("detect person") || lowerCommand.contains("is there a person") -> {
                runDetection()
                val personDetected = lastDetectionResults.any { it.label.lowercase().contains("person") }
                val response = if (personDetected) "Person" else "No person"
                val translated = translationHelper.translateText(response, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            lowerCommand.contains("detect stairs") || lowerCommand.contains("are there stairs") -> {
                runDetection()
                val stairsDetected = lastDetectionResults.any { it.label.lowercase().contains("stairs") }
                val response = if (stairsDetected) "Stairs" else "No stairs"
                val translated = translationHelper.translateText(response, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            lowerCommand.contains("detect door") || lowerCommand.contains("is there a door") -> {
                runDetection()
                val doorDetected = lastDetectionResults.any { it.label.lowercase().contains("door") }
                val response = if (doorDetected) "Door" else "No door"
                val translated = translationHelper.translateText(response, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            lowerCommand.contains("detect chair") || lowerCommand.contains("is there a chair") -> {
                runDetection()
                val chairDetected = lastDetectionResults.any { it.label.lowercase().contains("chair") }
                val response = if (chairDetected) "Chair" else "No chair"
                val translated = translationHelper.translateText(response, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            // Obstacle detection
            lowerCommand.contains("obstacle") || lowerCommand.contains("is there an obstacle") -> {
                runDetection()
                val obstacles = lastDetectionResults.filter { it.checkIfObstacle() }
                val response = if (obstacles.isNotEmpty()) {
                    obstacles.joinToString(", ") { it.label }
                } else {
                    "No obstacles"
                }
                val translated = translationHelper.translateText(response, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            // Color detection (basic)
            lowerCommand.contains("what color") || lowerCommand.contains("color of") -> {
                runDetection()
                val response = if (lastDetectionResults.isNotEmpty()) {
                    lastDetectionResults.joinToString(", ") { it.label }
                } else {
                    "No objects"
                }
                val translated = translationHelper.translateText(response, currentLanguage)
                ttsHelper.speakText(translated, currentLanguage)
            }
            
            else -> {
                // In passive mode, only respond to vision-related queries
                val response = "I'm in passive mode. I can only help with vision-related questions. Please ask me to describe what I see, detect objects, read text, or identify specific items. Switch to active mode for general questions like time, weather, jokes, or navigation."
                val translated = translationHelper.translateText(response, userInputLanguage)
                ttsHelper.speakText(translated, userInputLanguage)
            }
        }
    }
    
    private suspend fun handleActiveModeCommand(englishCommand: String) {
        // Run detection to get current vision context for enhanced responses
        runDetection()
        
        // Check for navigation intent before calling ChatGPT
        val navigationQuery = extractNavigationQuery(englishCommand)
        if (navigationQuery != null) {
            startNavigation(navigationQuery)
            val navResponse = "Starting navigation to $navigationQuery"
            val translatedNav = translationHelper.translateText(navResponse, userInputLanguage)
            ttsHelper.speakText(translatedNav, userInputLanguage)
            lifecycleScope.launch {
                findViewById<android.widget.TextView>(R.id.detection_result).text = translatedNav
            }
            return
        }
        
        val visionContext = chatGPTHelper.buildVisionContext(
            lastDetectionResults, lastSceneResult, lastTextBlocks
        )
        
        // Use ChatGPT API for all questions in active mode
        val response = chatGPTHelper.getResponse(visionContext, englishCommand, openAIApiKey, true)
        
        // Update token usage
        tokenUsage += response.length / 4 // Rough estimate
        saveTokenUsage()
        
        // Translate AI response to user's input language
        val translated = translationHelper.translateText(response, userInputLanguage)
        ttsHelper.speakText(translated, userInputLanguage)
        
        // Show response in UI for user feedback
        lifecycleScope.launch {
            val detectionResult = findViewById<android.widget.TextView>(R.id.detection_result)
            detectionResult.text = "AI: ${response.take(100)}${if (response.length > 100) "..." else ""}"
        }
    }

    private var currentQueryJob: kotlinx.coroutines.Job? = null
    
    private suspend fun handleTapToSpeak() {
        try {
            android.util.Log.d("MainActivity", "═══════════════════════════════════════")
            android.util.Log.d("MainActivity", "🎤 TAP TO SPEAK - Starting...")
            android.util.Log.d("MainActivity", "═══════════════════════════════════════")
            
            // Interrupt logic: if TTS is speaking, stop it and cancel current job
            if (voiceService.getState() == com.geetha.geetha.services.VoiceService.VoiceState.SPEAKING) {
                android.util.Log.d("MainActivity", "⚠️ TTS is speaking - interrupting...")
                voiceService.stopSpeaking()
                currentQueryJob?.cancel()
                kotlinx.coroutines.delay(300) // Brief delay for TTS to stop
            }
            
            val detectionResultView = findViewById<android.widget.TextView>(R.id.detection_result)
            detectionResultView.text = "Listening..."
            
            // Check cloud opt-in for Whisper STT
            val cloudOptIn = setupService.isCloudOptedIn()
            android.util.Log.d("MainActivity", "Cloud opt-in: $cloudOptIn")
            
            android.util.Log.d("MainActivity", "Calling voiceService.listenOnce()...")
            
            // Create a cancellable job for this query
            currentQueryJob = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
            val rr = voiceService.listenOnce(
                preferredLang = null, // Auto-detect
                timeoutMs = 15000L,
                cloudOptIn = cloudOptIn
            )
            android.util.Log.d("MainActivity", "✅ Speech recognized: '${rr.text}' (lang: ${rr.langCode}, confidence: ${rr.confidence})")
            
            if (rr.text.isBlank() || rr.confidence < 0.1f) {
                android.util.Log.w("MainActivity", "❌ No speech detected or very low confidence (${rr.confidence})")
                detectionResultView.text = "I didn't hear anything clearly. Please speak again."
                voiceService.speak("I didn't hear anything clearly. Please speak again.", "en", interruptible = true)
                return
            }
            
            android.util.Log.d("MainActivity", "Routing query to IntentRouterV2: '${rr.text}'")
            detectionResultView.text = "Processing: ${rr.text}"
            
            // Capture vision context if available (for vision queries)
            val visionContext = captureVisionContext()
            
            // Get location context
            val locationContext = try {
                locationService.getLastKnownLocation()
            } catch (e: Exception) {
                android.util.Log.w("MainActivity", "Location unavailable: ${e.message}")
                null
            }
            
            // Route using enhanced IntentRouterV2
            val resp = intentRouterV2.route(rr, visionContext, locationContext)
            android.util.Log.d("MainActivity", "✅ Got response from IntentRouterV2 (length: ${resp.text.length})")
            android.util.Log.d("MainActivity", "Response preview: '${resp.text.take(100)}...'")
            
            if (resp.text.isNotBlank()) {
                android.util.Log.d("MainActivity", "Speaking response...")
                // Use suspend speak() method with langTag
                voiceService.speak(resp.text, resp.langCode, interruptible = true)
                detectionResultView.text = resp.text.take(100) + if (resp.text.length > 100) "..." else ""
                
                // Save to history
                historyService.saveSnapshot(
                    query = rr.text,
                    answer = resp.text,
                    imagePath = visionContext?.imagePath,
                    visionSummary = visionContext,
                    location = locationContext
                )
                
                android.util.Log.d("MainActivity", "✅ Complete! Response spoken to user")
            } else {
                android.util.Log.w("MainActivity", "❌ Empty response from router")
                val errorMsg = "I couldn't process that. Please try again."
                voiceService.speak(errorMsg, java.util.Locale.getDefault())
                detectionResultView.text = errorMsg
            }
            
            android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "═══════════════════════════════════════")
            android.util.Log.e("MainActivity", "❌ ERROR in handleTapToSpeak", e)
            android.util.Log.e("MainActivity", "Error message: ${e.message}")
            android.util.Log.e("MainActivity", "Error stack: ${e.stackTraceToString()}")
            android.util.Log.e("MainActivity", "═══════════════════════════════════════")
            
            val msg = when {
                e.message?.contains("permission", true) == true -> "Microphone permission needed. Please grant and try again."
                e.message?.contains("not available", true) == true -> "Speech recognition is not available on this device."
                e.message?.contains("401", true) == true -> "API key error. Please check your API keys in settings."
                else -> "I had trouble: ${e.message}. Please try again."
            }
            voiceService.speak(msg, "en", interruptible = true)
            findViewById<android.widget.TextView>(R.id.detection_result).text = msg
        }
    }
    
    /**
     * Capture vision context from camera (if available)
     */
    private suspend fun captureVisionContext(): com.geetha.geetha.models.VisionSummary? {
        return try {
            if (imageCapture != null && camera != null) {
                // Capture frame and analyze
                // This would integrate with CameraX to capture and analyze
                // For now, return null (can be enhanced)
                null
            } else {
                null
            }
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Vision capture failed: ${e.message}")
            null
        }
    }

    private fun extractNavigationQuery(command: String): String? {
        val lower = command.lowercase()
        val keywords = listOf(
            "navigate to ",
            "directions to ",
            "take me to ",
            "drive to ",
            "go to "
        )

        for (key in keywords) {
            val idx = lower.indexOf(key)
            if (idx >= 0) {
                val destination = command.substring(idx + key.length).trim()
                if (destination.isNotEmpty()) return destination
            }
        }
        return null
    }

    private fun startNavigation(destination: String) {
        try {
            val gmmIntentUri = Uri.parse("google.navigation:q=${Uri.encode(destination)}&mode=d")
            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val fallbackIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("geo:0,0?q=${Uri.encode(destination)}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

            when {
                mapIntent.resolveActivity(packageManager) != null -> startActivity(mapIntent)
                fallbackIntent.resolveActivity(packageManager) != null -> startActivity(fallbackIntent)
                else -> ToastHelper.showToast(Toast.makeText(
                    this,
                    "No maps application available for navigation.",
                    Toast.LENGTH_LONG
                ))
            }
        } catch (e: Exception) {
            ToastHelper.showToast(Toast.makeText(this, "Navigation failed: ${e.message}", Toast.LENGTH_LONG))
        }
    }
    
    private suspend fun runDetection() {
        val bitmap = captureImage() ?: return
        
        // Run all detections in parallel
        val detectionJob = lifecycleScope.async { yoloHelper.detectObjects(bitmap) }
        val sceneJob = lifecycleScope.async { sceneRecognizer.recognizeScene(bitmap) }
        
        // Try ML Kit OCR first, fallback to Tesseract if needed
        val ocrJob = lifecycleScope.async { 
            try {
                ocrHelper.detectText(bitmap)
            } catch (e: Exception) {
                // Fallback to Tesseract OCR
                if (tesseractOCRHelper.isAvailable()) {
                    tesseractOCRHelper.detectTextOffline(bitmap, currentLanguage)
        } else {
                    emptyList()
                }
            }
        }
        
        // Wait for all results
        lastDetectionResults = detectionJob.await()
        lastSceneResult = sceneJob.await()
        lastTextBlocks = ocrJob.await()
        
        // Update UI
        updateDetectionResult()
        updateOverlay()
        
        // Check for obstacles and vibrate
        checkObstacles()
        
        // Passive mode automatic detection and speech
        if (isPassiveMode) {
            handlePassiveModeAutomaticDetection()
        }
    }
    
    private suspend fun handlePassiveModeAutomaticDetection() {
        // NOTE: Passive mode continuous detection is now handled by startPassiveModeDetection()
        // which continuously monitors VisionStreamService. This function is kept for backward
        // compatibility but does nothing to avoid conflicts with the new continuous detection system.
        // The new system in startPassiveModeDetection() handles both object detection and OCR.
    }
    
    private fun updateDetectionResult() {
        val detectionResult = findViewById<android.widget.TextView>(R.id.detection_result)
        
        if (isPassiveMode) {
            // In passive mode, show minimal detection info
            val result = when {
                lastTextBlocks.isNotEmpty() && lastTextBlocks.any { it.getCleanText().trim().isNotEmpty() } -> {
                    val texts = lastTextBlocks.mapNotNull { 
                        val cleanText = it.getCleanText().trim()
                        if (cleanText.isNotEmpty() && cleanText.length > 1) cleanText else null 
                    }.joinToString(", ")
                    "Text detected: $texts"
                }
                lastDetectionResults.isNotEmpty() && lastDetectionResults.any { it.confidence > 0.3f } -> {
                    val objects = lastDetectionResults.filter { it.confidence > 0.3f }.joinToString(", ") { it.label }
                    "Objects: $objects"
                }
                lastSceneResult != null && lastSceneResult!!.confidence > 0.4f -> {
                    "Scene: ${lastSceneResult!!.getFormattedLabel()}"
                }
                else -> "Passive Mode Active"
            }
            detectionResult.text = result
        } else {
            // In active mode, keep the current behavior for AI responses
            // The detection result will be updated by handleActiveModeCommand
        }
    }
    
    private fun updateOverlay() {
        val overlayView = findViewById<OverlayView>(R.id.overlay_view)
        overlayView.updateDetections(lastDetectionResults)
        overlayView.updateScene(lastSceneResult)
        overlayView.updateTextBlocks(lastTextBlocks)
    }
    
    private fun checkObstacles() {
        if (!vibrationEnabled) return
        
        val obstacles = lastDetectionResults.filter { it.checkIfObstacle() }
        if (obstacles.isNotEmpty()) {
            vibrate()
            // Only speak obstacle warning if not in passive mode or if it's a critical obstacle
            if (!isPassiveMode) {
                val obstacleText = "Obstacle detected: ${obstacles.joinToString(", ") { it.label }}"
                if (obstacleText != lastSpokenText) {
                    lastSpokenText = obstacleText
                    lifecycleScope.launch {
                        val translated = translationHelper.translateText(obstacleText, currentLanguage)
                        ttsHelper.speakText(translated, currentLanguage)
                    }
                }
            }
        }
    }
    
    private fun vibrate() {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
            } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        
        vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    
    private fun buildDescription(): String {
        val objectDesc = buildObjectDescription()
        val sceneDesc = lastSceneResult?.let { "Scene: ${it.getFormattedLabel()}" } ?: "Scene: Unknown"
        val textDesc = buildTextDescription()
        
        return "$objectDesc. $sceneDesc. $textDesc"
    }
    
    private fun buildMinimalDescription(): String {
        val parts = mutableListOf<String>()
        
        if (lastDetectionResults.isNotEmpty()) {
            val objects = lastDetectionResults.joinToString(", ") { it.label }
            parts.add(objects)
        }
        
        if (lastSceneResult != null && lastSceneResult!!.confidence > 0.4f) {
            parts.add(lastSceneResult!!.getFormattedLabel())
        }
        
        if (lastTextBlocks.isNotEmpty()) {
            val texts = lastTextBlocks.joinToString(", ") { it.getCleanText() }
            parts.add(texts)
        }
        
        return if (parts.isNotEmpty()) parts.joinToString(", ") else "Nothing detected"
    }
    
    private fun buildObjectDescription(): String {
        return if (lastDetectionResults.isNotEmpty()) {
            val objects = lastDetectionResults.joinToString(", ") { formatLabelWithDistance(it) }
            "Objects detected: $objects"
        } else {
            "No objects detected"
        }
    }
    
    private fun buildMinimalObjectDescription(): String {
        return if (lastDetectionResults.isNotEmpty()) {
            lastDetectionResults.joinToString(", ") { formatLabelWithDistance(it) }
        } else {
            "No objects"
        }
    }
    
    private fun buildTextDescription(): String {
        return if (lastTextBlocks.isNotEmpty()) {
            val texts = lastTextBlocks.joinToString("; ") { it.getCleanText() }
            "Text detected: $texts"
        } else {
            "No text detected"
        }
    }
    
    private fun buildMinimalTextDescription(): String {
        return if (lastTextBlocks.isNotEmpty()) {
            lastTextBlocks.joinToString(", ") { it.getCleanText() }
        } else {
            "No text"
        }
    }
    
    private fun handleEmergency() {
        vibrate()
        ToastHelper.showToast(Toast.makeText(this@MainActivity, "Emergency mode activated", Toast.LENGTH_LONG))
        
        lifecycleScope.launch {
            try {
                // Get emergency contact number
                val emergencyNumber = getEmergencyNumber()
                if (emergencyNumber.isNotEmpty()) {
                    // Send live location via SMS
                    sendEmergencyLocationSMS(emergencyNumber)
                    
                    // Make emergency call
                    makeEmergencyCall(emergencyNumber)
                } else {
                    ToastHelper.showToast(Toast.makeText(this@MainActivity, "Emergency contact not set. Please add in settings.", Toast.LENGTH_LONG))
                }
            } catch (e: Exception) {
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "Emergency action failed: ${e.message}", Toast.LENGTH_LONG))
            }
        }
    }

    private fun formatLabelWithDistance(result: DetectionResult): String {
        val distance = result.distanceMeters
        return if (distance != null) {
            val rounded = String.format("%.1f", distance)
            "${result.label} (~${rounded}m)"
        } else {
            result.label
        }
    }
    
    private fun getEmergencyNumber(): String {
        val sharedPrefs = getSharedPreferences("GeethaSettings", MODE_PRIVATE)
        return sharedPrefs.getString("emergency_contact", "") ?: ""
    }
    
    private suspend fun sendEmergencyLocationSMS(phoneNumber: String) {
        try {
            // Get current location
            val location = getCurrentLocation()
            if (location != null) {
                val message = "EMERGENCY! I need help. My current location: " +
                    "https://maps.google.com/?q=${location.latitude},${location.longitude}"
                
                // Send SMS
                val smsIntent = Intent(Intent.ACTION_SENDTO)
                smsIntent.data = Uri.parse("smsto:$phoneNumber")
                smsIntent.putExtra("sms_body", message)
                smsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                
                if (smsIntent.resolveActivity(packageManager) != null) {
                    startActivity(smsIntent)
                    ToastHelper.showToast(Toast.makeText(this@MainActivity, "Emergency location sent via SMS", Toast.LENGTH_SHORT))
                } else {
                    ToastHelper.showToast(Toast.makeText(this@MainActivity, "SMS app not available", Toast.LENGTH_SHORT))
                }
            } else {
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "Could not get location", Toast.LENGTH_SHORT))
            }
        } catch (e: Exception) {
            ToastHelper.showToast(Toast.makeText(this@MainActivity, "Failed to send location: ${e.message}", Toast.LENGTH_SHORT))
        }
    }
    
    private suspend fun makeEmergencyCall(phoneNumber: String) {
        try {
            val callIntent = Intent(Intent.ACTION_CALL)
            callIntent.data = Uri.parse("tel:$phoneNumber")
            callIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            
            if (callIntent.resolveActivity(packageManager) != null) {
                startActivity(callIntent)
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "Emergency call initiated", Toast.LENGTH_SHORT))
            } else {
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "Phone app not available", Toast.LENGTH_SHORT))
            }
        } catch (e: Exception) {
            ToastHelper.showToast(Toast.makeText(this@MainActivity, "Failed to make emergency call: ${e.message}", Toast.LENGTH_SHORT))
        }
    }
    
    private suspend fun getCurrentLocation(): android.location.Location? {
        return withContext(Dispatchers.IO) {
            try {
                // Check if location permission is granted
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) 
                    != PackageManager.PERMISSION_GRANTED) {
                    return@withContext null
                }
                
                // Get location using LocationManager
                val locationManager = getSystemService(LOCATION_SERVICE) as android.location.LocationManager
                
                // Try to get last known location from GPS
                var location = locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                
                // If GPS location is not available, try network provider
                if (location == null) {
                    location = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                }
                
                // If still no location, try passive provider
                if (location == null) {
                    location = locationManager.getLastKnownLocation(android.location.LocationManager.PASSIVE_PROVIDER)
                }
                
                location
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
    
    private fun captureImage(): Bitmap? {
        return try {
            val cameraPreview = findViewById<androidx.camera.view.PreviewView>(R.id.camera_preview)
            val bitmap = cameraPreview.bitmap
            if (bitmap != null) {
                // Scale down if too large for processing
                if (bitmap.width > 640 || bitmap.height > 640) {
                    Bitmap.createScaledBitmap(bitmap, 640, 640, true)
                } else {
                    bitmap
                }
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Comprehensive permission request - requests ALL permissions and handles AppOps (sync version)
     */
    private fun requestAllPermissionsComprehensiveSync() {
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        android.util.Log.d("MainActivity", "🔐 Requesting ALL permissions (sync)")
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        
        // All required permissions
        val allPermissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        
        // Check which permissions are missing
        val missingPermissions = allPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        
        if (missingPermissions.isNotEmpty()) {
            android.util.Log.d("MainActivity", "Missing permissions: ${missingPermissions.joinToString()}")
            
            // Show dialog explaining why permissions are needed
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("🔐 Geetha Needs Permissions")
                .setMessage("To work properly, Geetha needs these permissions:\n\n" +
                    "• Microphone: For voice commands\n" +
                    "• Camera: For object detection\n" +
                    "• Location: For weather and navigation\n" +
                    "• Contacts: For calling by name\n" +
                    "• Phone: For making calls\n" +
                    "• SMS: For emergency messages\n" +
                    "• Storage: For saving data\n\n" +
                    "Tap 'Grant All' to allow all permissions at once.")
                .setPositiveButton("Grant All") { _, _ ->
                    requestPermissionLauncher.launch(missingPermissions)
                }
                .setNegativeButton("Later") { _, _ ->
                    android.util.Log.w("MainActivity", "User deferred permissions")
                }
                .setCancelable(false)
                .show()
        } else {
            android.util.Log.d("MainActivity", "✅ All runtime permissions granted")
            
            // REMOVED: Do not check AppOps automatically on startup
            // AppOps will be checked only when user actually taps microphone button (handled in TapController)
            // This prevents unwanted redirects to settings screen on app launch
        }
    }
    
    /**
     * Comprehensive permission request - requests ALL permissions and handles AppOps (async version)
     */
    private suspend fun requestAllPermissionsComprehensive() {
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        android.util.Log.d("MainActivity", "🔐 Requesting ALL permissions")
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        
        // All required permissions
        val allPermissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        
        // Check which permissions are missing
        val missingPermissions = allPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        
        if (missingPermissions.isNotEmpty()) {
            android.util.Log.d("MainActivity", "Missing permissions: ${missingPermissions.joinToString()}")
            
            // Show dialog explaining why permissions are needed
            runOnUiThread {
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Geetha Needs Permissions")
                    .setMessage("To work properly, Geetha needs these permissions:\n\n" +
                        "• Microphone: For voice commands\n" +
                        "• Camera: For object detection\n" +
                        "• Location: For weather and navigation\n" +
                        "• Contacts: For calling by name\n" +
                        "• Phone: For making calls\n" +
                        "• SMS: For emergency messages\n" +
                        "• Storage: For saving data\n\n" +
                        "Tap 'Grant All' to allow all permissions at once.")
                    .setPositiveButton("Grant All") { _, _ ->
                        requestPermissionLauncher.launch(missingPermissions)
                    }
                    .setNegativeButton("Later") { _, _ ->
                        android.util.Log.w("MainActivity", "User deferred permissions")
                    }
                    .setCancelable(false)
                    .show()
            }
        } else {
            android.util.Log.d("MainActivity", "✅ All runtime permissions granted")
            
            // REMOVED: Do not check AppOps automatically on startup
            // AppOps will be checked only when user actually taps microphone button (handled in TapController)
            // This prevents unwanted redirects to settings screen on app launch
        }
    }
    
    /**
     * Check AppOps and open settings if microphone is blocked
     */
    private fun checkAndFixAppOps() {
        val micPermissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        
        android.util.Log.d("MainActivity", "Checking AppOps: micPermissionGranted=$micPermissionGranted")
        
        if (micPermissionGranted) {
            val appOpsAllowed = com.geetha.geetha.utils.AppOpsUtils.isMicrophoneAllowed(this)
            android.util.Log.d("MainActivity", "Mic permission: granted=$micPermissionGranted, AppOps=$appOpsAllowed")
            
            if (!appOpsAllowed) {
                android.util.Log.w("MainActivity", "⚠️ AppOps blocking microphone - opening settings")
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("⚠️ Microphone Blocked by System")
                    .setMessage("Your device (MIUI/OP) is blocking microphone access even though permission is granted.\n\n" +
                        "To fix this:\n\n" +
                        "1. Tap 'Open Settings' below\n" +
                        "2. Go to 'Permissions' → 'Microphone' → Tap 'Allow'\n" +
                        "3. Also check: 'App permissions' → 'Permissions' → 'Microphone' → Enable\n" +
                        "4. Return to Geetha and tap the microphone button again\n\n" +
                        "This is a common issue on MIUI/OPPO devices.")
                    .setPositiveButton("Open Settings") { _, _ ->
                        com.geetha.geetha.utils.AppOpsUtils.openAppSettings(this)
                    }
                    .setNegativeButton("Cancel") { _, _ -> }
                    .setCancelable(false)
                    .show()
            } else {
                android.util.Log.d("MainActivity", "✅ Microphone permission and AppOps OK")
            }
        } else {
            android.util.Log.w("MainActivity", "Microphone permission not granted - will request in permission dialog")
        }
    }
    
    private fun checkPermissions() {
        // Request only runtime-grantable dangerous permissions here.
        val runtimePermissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        
        val permissionsToRequest = runtimePermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        
        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionLauncher.launch(permissionsToRequest)
        } else {
            onPermissionsReady()
            // REMOVED: Do not check AppOps automatically on startup
            // AppOps will be checked only when user actually taps microphone button (handled in TapController)
            // This prevents unwanted redirects to settings screen on app launch
        }

        // Request special permissions via their dedicated flows (cannot be granted via runtime prompt)
        requestSpecialPermissions()
    }

    private fun handlePermissionResult(permissions: Map<String, Boolean>) {
        val denied = permissions.filterValues { !it }.keys
        val granted = permissions.filterValues { it }.keys

        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        android.util.Log.d("MainActivity", "Permission results: granted=${granted.size}, denied=${denied.size}")
        android.util.Log.d("MainActivity", "Granted: ${granted.joinToString()}")
        android.util.Log.d("MainActivity", "Denied: ${denied.joinToString()}")
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        
        // Check microphone specifically
        if (permissions.containsKey(Manifest.permission.RECORD_AUDIO)) {
            val micGranted = permissions[Manifest.permission.RECORD_AUDIO] == true
            android.util.Log.d("MainActivity", "Microphone permission result: $micGranted")
            
            if (micGranted) {
                // Log AppOps status but don't show dialog automatically
                // AppOps will be checked when user actually taps microphone button (handled in TapController)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    val appOpsAllowed = com.geetha.geetha.utils.AppOpsUtils.isMicrophoneAllowed(this)
                    if (!appOpsAllowed) {
                        android.util.Log.w("MainActivity", "⚠️ AppOps blocking microphone - will be handled when user taps mic button")
                    } else {
                        android.util.Log.d("MainActivity", "✅ Microphone permission and AppOps OK")
                    }
                }, 500)
            } else {
                android.util.Log.w("MainActivity", "Microphone permission denied - opening settings")
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Microphone Permission Required")
                    .setMessage("Geetha needs microphone access to hear your voice commands.\n\n" +
                        "Please grant microphone permission. Tap 'Open Settings' to enable it.")
                    .setPositiveButton("Open Settings") { _, _ ->
                        com.geetha.geetha.utils.AppOpsUtils.openAppSettings(this)
                    }
                    .setNegativeButton("Cancel") { _, _ -> }
                    .setCancelable(false)
                    .show()
            }
        }

        if (denied.contains(Manifest.permission.CAMERA)) {
            ToastHelper.showToast(Toast.makeText(this@MainActivity, "Camera permission is required for preview. Please grant it in Settings.", Toast.LENGTH_LONG))
            requestPermissionsAgain()
            return
        }

        if (denied.isNotEmpty()) {
            val deniedList = denied.joinToString(", ")
            android.util.Log.w("MainActivity", "Some permissions denied: $deniedList")
            ToastHelper.showToast(Toast.makeText(
                this@MainActivity,
                "Some features may not work without: $deniedList",
                Toast.LENGTH_LONG
            ))
        }

        if (granted.isNotEmpty()) {
            android.util.Log.d("MainActivity", "✅ Permissions granted: ${granted.joinToString()}")
        }

        onPermissionsReady()
    }

    private fun onPermissionsReady() {
            startCamera()
            initializeAllFeatures()
        }

    private fun requestSpecialPermissions() {
        // REMOVED: Do not auto-request overlay permission on startup
        // requestOverlayPermission() // Only request when user explicitly needs it
        // Battery optimizations exemption - REMOVED: Do not auto-open battery screen on start
        // requestBatteryOptimizationExemption() // Only request when user explicitly needs it
    }
    
    private fun requestPermissionsAgain() {
        // Show dialog explaining why permissions are needed
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Permissions Required")
            .setMessage("Geetha needs these permissions to work properly:\n\n" +
                "• Camera: For object detection and scene recognition\n" +
                "• Microphone: For voice commands and speech recognition\n" +
                "• Location: For weather and navigation features\n" +
                "• Storage: For saving models and data\n" +
                "• Phone: For emergency calls and contacts\n" +
                "• System: For background operation and notifications")
            .setPositiveButton("Grant Permissions") { _, _ ->
                checkPermissions()
            }
            .setNegativeButton("Cancel") { _, _ ->
                ToastHelper.showToast(Toast.makeText(this, "Some features may not work without permissions", Toast.LENGTH_LONG))
            }
            .show()
    }
    
    private fun initializeAllFeatures() {
        lifecycleScope.launch {
            try {
                // Initialize all features with proper error handling
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "Initializing all features...", Toast.LENGTH_SHORT))
                
                // Check and download models if needed
                checkAndDownloadModels()
                
                // Test all features
                testAllFeatures()
                
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "All features initialized successfully!", Toast.LENGTH_SHORT))
                
            } catch (e: Exception) {
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "Error initializing features: ${e.message}", Toast.LENGTH_LONG))
            }
        }
    }
    
    private fun testAllFeatures() {
        // Test camera
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            ToastHelper.showToast(Toast.makeText(this, "✅ Camera: Ready", Toast.LENGTH_SHORT))
        }
        
        // Test microphone
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            ToastHelper.showToast(Toast.makeText(this, "✅ Microphone: Ready", Toast.LENGTH_SHORT))
        }
        
        // Test location
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            ToastHelper.showToast(Toast.makeText(this, "✅ Location: Ready", Toast.LENGTH_SHORT))
        }
        
        // Test storage
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            ToastHelper.showToast(Toast.makeText(this, "✅ Storage: Ready", Toast.LENGTH_SHORT))
        }
    }
    
    /**
     * Request battery optimization exemption - ONLY call when user explicitly requests it
     * (e.g., from settings menu), NOT automatically on app start.
     */
    fun requestBatteryOptimizationExemption() {
        try {
            val powerManager = getSystemService(POWER_SERVICE) as android.os.PowerManager
            val packageName = packageName
            
            if (!powerManager.isIgnoringBatteryOptimizations(packageName)) {
                // Show dialog first to get user consent
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Battery Optimization")
                    .setMessage("To ensure Geetha works reliably in the background, you can exclude it from battery optimization.\n\n" +
                        "This is optional. Tap 'Continue' to open battery settings, or 'Cancel' to skip.")
                    .setPositiveButton("Continue") { _, _ ->
                        val intent = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        intent.data = Uri.parse("package:$packageName")
                        startActivity(intent)
                    }
                    .setNegativeButton("Cancel") { _, _ -> }
                    .show()
            } else {
                android.util.Log.d("MainActivity", "Battery optimization already disabled")
            }
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Battery optimization request failed", e)
        }
    }
    
    private fun requestOverlayPermission() {
        try {
            if (!android.provider.Settings.canDrawOverlays(this)) {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            }
        } catch (e: Exception) {
            // Ignore if not supported
        }
    }
    
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            
            val preview = Preview.Builder().build()
            val cameraPreview = findViewById<androidx.camera.view.PreviewView>(R.id.camera_preview)
            preview.setSurfaceProvider(cameraPreview.surfaceProvider)
            
            imageCapture = ImageCapture.Builder().build()
            
            // Create ImageAnalysis for VisionStreamService
            imageAnalysis = ImageAnalysis.Builder()
                .setTargetResolution(android.util.Size(640, 480))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            
            try {
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                    imageAnalysis
                )
                
                // Start VisionStreamService if available
                visionStreamService?.let { stream ->
                    imageAnalysis?.let { analysis ->
                        stream.start(this, analysis)
                        android.util.Log.d("MainActivity", "VisionStreamService started")
                    }
                }
                
                // Set preview size for overlay
                cameraPreview.post {
                    val overlayView = findViewById<OverlayView>(R.id.overlay_view)
                    overlayView.setPreviewSize(
                        cameraPreview.width,
                        cameraPreview.height
                    )
                }
                
                } catch (e: Exception) {
                e.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(this))
    }
    
    private fun loadSettings() {
        val sharedPrefs = getSharedPreferences("GeethaSettings", MODE_PRIVATE)
        currentLanguage = sharedPrefs.getString("language", TranslationHelper.ENGLISH) ?: TranslationHelper.ENGLISH
        vibrationEnabled = sharedPrefs.getBoolean("vibration_enabled", true)
        autoReadText = sharedPrefs.getBoolean("auto_read_text", true)
        detectionInterval = sharedPrefs.getInt("detection_interval", 5)
        // Prefer user-saved key; fallback to BuildConfig
        val savedKey = sharedPrefs.getString("openai_api_key", "") ?: ""
        openAIApiKey = savedKey.ifBlank { BuildConfig.OPENAI_API_KEY }
        
        // Log API key status (don't spam toasts)
        android.util.Log.d("MainActivity", "API Key Status: ${if (openAIApiKey.isNotBlank() && openAIApiKey != "your_openai_api_key_here") "Present" else "Missing"}")
        
        // Check if API key is properly configured - only show toast once, use TextView for status
        if (openAIApiKey == "your_openai_api_key_here" || openAIApiKey.isEmpty()) {
            findViewById<android.widget.TextView>(R.id.detection_result).text = "⚠️ API Key Required - Set in Settings"
            android.util.Log.w("MainActivity", "OpenAI API key not configured")
        } else if (!openAIApiKey.startsWith("sk-")) {
            findViewById<android.widget.TextView>(R.id.detection_result).text = "⚠️ Invalid API Key Format"
            android.util.Log.w("MainActivity", "Invalid OpenAI API key format")
        } else {
            findViewById<android.widget.TextView>(R.id.detection_result).text = "✅ Ready - Tap to Speak"
            android.util.Log.d("MainActivity", "OpenAI API key configured")
        }
        tokenUsage = sharedPrefs.getInt("token_usage", 0)
    }
    
    private suspend fun validateApiKeys() {
        // Check BuildConfig keys (from local.properties)
        val openaiKey = BuildConfig.OPENAI_API_KEY
        val serperKey = BuildConfig.SERPER_API_KEY
        val openweatherKey = BuildConfig.OPENWEATHER_KEY
        val googleGeocodeKey = BuildConfig.GOOGLE_GEOCODE_KEY
        val youtubeKey = BuildConfig.YOUTUBE_API_KEY
        
        // Legacy keys (for backward compatibility)
        val googleKey = com.geetha.geetha.utils.ApiKeyHelper.getGoogleSearchKey(this)
        val googleCx = com.geetha.geetha.utils.ApiKeyHelper.getGoogleSearchEngineId(this)
        
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        android.util.Log.d("MainActivity", "🔑 API Key Validation")
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        android.util.Log.d("MainActivity", "OpenAI: ${if (openaiKey.isNotBlank()) "✅ Present" else "❌ Missing"}")
        android.util.Log.d("MainActivity", "Serper: ${if (serperKey.isNotBlank()) "✅ Present" else "❌ Missing"}")
        android.util.Log.d("MainActivity", "OpenWeather: ${if (openweatherKey.isNotBlank()) "✅ Present" else "❌ Missing"}")
        android.util.Log.d("MainActivity", "Google Geocode: ${if (googleGeocodeKey.isNotBlank()) "✅ Present" else "❌ Missing"}")
        android.util.Log.d("MainActivity", "YouTube: ${if (youtubeKey.isNotBlank()) "✅ Present" else "❌ Missing (optional)"}")
        android.util.Log.d("MainActivity", "═══════════════════════════════════════")
        
        val statusMessages = mutableListOf<String>()
        
        // Required keys
        if (openaiKey.isBlank()) {
            statusMessages.add("⚠️ OpenAI key missing (required for LLM)")
            android.util.Log.w("MainActivity", "OpenAI API key is missing")
        } else if (!openaiKey.startsWith("sk-")) {
            statusMessages.add("⚠️ Invalid OpenAI key format")
            android.util.Log.w("MainActivity", "OpenAI API key format invalid")
        } else {
            statusMessages.add("✅ OpenAI OK")
            android.util.Log.d("MainActivity", "✅ OpenAI API key configured")
        }
        
        if (serperKey.isBlank()) {
            statusMessages.add("⚠️ Serper key missing (required for web search)")
            android.util.Log.w("MainActivity", "Serper API key is missing - web search will use fallback")
        } else {
            statusMessages.add("✅ Serper OK")
            android.util.Log.d("MainActivity", "✅ Serper API key configured")
        }
        
        // Optional keys
        if (openweatherKey.isBlank()) {
            android.util.Log.d("MainActivity", "ℹ️ OpenWeather key missing (optional - weather features will be limited)")
        } else {
            statusMessages.add("✅ OpenWeather OK")
            android.util.Log.d("MainActivity", "✅ OpenWeather API key configured")
        }
        
        if (googleGeocodeKey.isBlank()) {
            android.util.Log.d("MainActivity", "ℹ️ Google Geocode key missing (optional - will use Android Geocoder)")
        } else {
            statusMessages.add("✅ Google Geocode OK")
            android.util.Log.d("MainActivity", "✅ Google Geocode API key configured")
        }
        
        if (youtubeKey.isBlank()) {
            android.util.Log.d("MainActivity", "ℹ️ YouTube key missing (optional - will use intent-based search)")
        } else {
            statusMessages.add("✅ YouTube OK")
            android.util.Log.d("MainActivity", "✅ YouTube API key configured")
        }
        
        // Legacy Google Search (backward compatibility)
        if (googleKey.isBlank() || googleCx.isBlank()) {
            android.util.Log.d("MainActivity", "ℹ️ Google Search (legacy) missing - using Serper instead")
            android.util.Log.w("MainActivity", "Google Search API keys missing")
        } else {
            statusMessages.add("✅ Google Search OK")
        }
        
        val statusText = statusMessages.joinToString(" | ")
        withContext(Dispatchers.Main) {
            findViewById<android.widget.TextView>(R.id.detection_result).text = statusText
            if (statusMessages.any { it.contains("⚠️") }) {
                android.util.Log.w("MainActivity", "Some API keys are missing - check Settings")
            }
        }
    }
    
    private fun saveTokenUsage() {
        val sharedPrefs = getSharedPreferences("GeethaSettings", MODE_PRIVATE)
        sharedPrefs.edit().putInt("token_usage", tokenUsage).apply()
    }
    
    private suspend fun checkAndDownloadModels() {
        try {
            // Models are bundled in assets; skip downloads and mark as ready
            if (modelDownloader.getDownloadProgress().values.all { it }) {
                return
            }
            // Soft attempt download; do not block the app
                val success = modelDownloader.downloadModels()
            if (!success) {
                ToastHelper.showToast(Toast.makeText(this@MainActivity, "Using built-in models (download skipped)", Toast.LENGTH_SHORT))
            }
        } catch (e: Exception) {
            ToastHelper.showToast(Toast.makeText(this@MainActivity, "Model check skipped (offline)", Toast.LENGTH_SHORT))
        }
    }
    
    override fun onPause() {
        super.onPause()
        try {
            // Stop vision stream to prevent leaks
            visionStreamService?.stop()
            // Stop TTS if speaking
            voiceService.stopSpeaking()
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "onPause cleanup error", e)
        }
    }
    
    override fun onResume() {
        super.onResume()
        try {
            loadSettings()
            // Vision stream will be restarted when camera is available
            // Ensure microphone permission is still valid
            if (com.geetha.geetha.utils.PermissionHelperV2.isMicrophonePermissionGranted(this) &&
                com.geetha.geetha.utils.AppOpsUtils.isMicrophoneAllowed(this)) {
                // STT is ready
                android.util.Log.d("MainActivity", "onResume: Microphone permission and AppOps OK")
            } else {
                android.util.Log.w("MainActivity", "onResume: Microphone permission or AppOps blocked")
            }
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "onResume restore error", e)
        }
    }
    
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // Forward to PermissionHelperV2
        permissionHelperV2?.handlePermissionResult(requestCode, permissions, grantResults)
    }
    
    /**
     * Show diagnostics dialog
     */
    private fun showDiagnostics() {
        try {
            val diagnosticsHelper = com.geetha.geetha.debug.DiagnosticsHelper(this)
            val permissionManager = com.geetha.geetha.permission.PermissionManager(this)
            val diagnostics = diagnosticsHelper.generateDiagnostics(
                speechController = null, // SpeechController not yet integrated
                permissionManager = permissionManager
            )
            
            // Save to file
            val file = diagnosticsHelper.saveDiagnosticsToFile(permissionManager = permissionManager)
            
            // Show in dialog (truncate if too long)
            val displayText = if (diagnostics.length > 2000) {
                diagnostics.take(2000) + "\n\n... (truncated, see file for full report)"
            } else {
                diagnostics
            }
            
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("🔍 Geetha Diagnostics")
                .setMessage(displayText)
                .setPositiveButton("OK") { _, _ -> }
                .setNeutralButton("Save to File") { _, _ ->
                    if (file != null) {
                        ToastHelper.show(this, "Saved to: ${file.name}")
                        android.util.Log.d("MainActivity", "Diagnostics saved: ${file.absolutePath}")
                    } else {
                        ToastHelper.show(this, "Failed to save")
                    }
                }
                .setCancelable(true)
                .show()
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Error showing diagnostics", e)
            ToastHelper.show(this, "Error: ${e.message}")
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // Stop vision stream
        visionStreamService?.stop()
        // Shutdown TtsManager
        TtsManager.shutdown()
        // Shutdown TapController (which destroys SpeechHelper)
        tapController?.shutdown()
        cameraExecutor.shutdown()
        yoloHelper.close()
        sceneRecognizer.close()
        ocrHelper.close()
        tesseractOCRHelper.close()
        translationHelper.close()
        ttsHelper.close()
        speechRecognizer.close()
        languageDetector.close()
        appScope.cancel()
    }
}

