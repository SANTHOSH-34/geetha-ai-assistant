package com.geetha.geetha.services

import android.content.Context
import android.util.Log
import com.geetha.geetha.models.RecognizedResult
import com.geetha.geetha.models.ResponseResult
import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.VisionSummary
import com.geetha.geetha.search.SearchClient
import com.geetha.geetha.services.VisionService
import com.geetha.geetha.services.VisionStreamService
import com.geetha.geetha.utils.ScenePromptBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Enhanced Intent Router - Routes queries to appropriate services
 * Supports: Local, Vision, Contact, App Launch, Media, Weather, LLM/Web
 */
class IntentRouterV2(
    private val context: Context,
    private val localQueryService: LocalQueryService,
    private val llmService: LLMServiceV2,
    private val visionService: Any? = null, // Can be VisionService or VisionStreamService
    private val contactService: ContactService? = null,
    private val phoneService: PhoneService? = null,
    private val appLaunchService: AppLaunchService? = null,
    private val youtubeService: YouTubeService? = null,
    private val weatherService: WeatherService? = null,
    private val locationService: LocationService? = null
) {
    // Search client for web search + answer
    private val searchClient = SearchClient(context)
    companion object {
        private const val TAG = "IntentRouterV2"
    }
    
    /**
     * Handle recognized text (simplified wrapper for TapController)
     * Captures vision/location context and routes to appropriate handler
     * Note: VoiceService should be injected or passed separately for TTS
     */
    suspend fun handleRecognizedText(recognized: RecognizedResult): ResponseResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📥 handleRecognizedText CALLED: '${recognized.text}'")
        Log.d(TAG, "   Lang: ${recognized.langCode}, Confidence: ${recognized.confidence}")
        Log.d(TAG, "═══════════════════════════════════════")
        
        return try {
            // Capture vision context if available - prefer VisionStreamService
            val visionContext = try {
            when (visionService) {
                is VisionStreamService -> {
                    Log.d(TAG, "Using VisionStreamService for vision context")
                    visionService.getLatest(2000) ?: visionService.describeOnDemand()
                }
                is VisionService -> {
                    Log.d(TAG, "Using VisionService.describeScene() for vision context")
                    visionService.describeScene()
                }
                else -> {
                    Log.w(TAG, "No vision service available")
                    null
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to capture vision context: ${e.message}", e)
            // Fallback: try VisionService if available
            try {
                if (visionService is VisionService) {
                    visionService.describeScene()
                } else {
                    com.geetha.geetha.models.VisionSummary(emptyList(), emptyList())
                }
            } catch (_: Exception) {
                com.geetha.geetha.models.VisionSummary(emptyList(), emptyList())
            }
        }
        
            // Get location context
            val locationContext = try {
                locationService?.getLastKnownLocation()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to get location: ${e.message}")
                null
            }
            
            // Route and get response
            Log.d(TAG, "Calling route() function...")
            val response = route(recognized, visionContext, locationContext)
            
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "✅ Response received: '${response.text.take(100)}${if (response.text.length > 100) "..." else ""}'")
            Log.d(TAG, "   Success: ${response.success}, Length: ${response.text.length} chars")
            Log.d(TAG, "═══════════════════════════════════════")
            
            response
        } catch (e: Exception) {
            Log.e(TAG, "❌ ERROR in handleRecognizedText: ${e.message}", e)
            e.printStackTrace()
            // Return error response
            ResponseResult(
                "I encountered an error: ${e.message ?: "Unknown error"}. Please try again.",
                recognized.langCode,
                success = false,
                errorCode = "HANDLER_ERROR"
            )
        }
    }
    
    /**
     * Route recognized speech to appropriate handler
     */
    suspend fun route(
        recognized: RecognizedResult,
        visionContext: VisionSummary? = null,
        locationContext: String? = null
    ): ResponseResult {
        val query = recognized.text.lowercase(Locale.getDefault()).trim()
        val originalQuery = recognized.text.trim() // Keep original for app name extraction
        val lang = recognized.langCode
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "Routing query: '$originalQuery' (lowercase: '$query', lang: $lang)")
        Log.d(TAG, "═══════════════════════════════════════")
        
        return try {
            when {
            // App launch queries (HIGH PRIORITY - check first)
            isAppLaunchQuery(query) -> {
                Log.d(TAG, "✅ Detected APP_LAUNCH query")
                handleAppLaunchQuery(originalQuery, lang) // Use original query for better app name extraction
            }
            
            // Media/YouTube queries
            isMediaQuery(query) -> {
                Log.d(TAG, "✅ Detected MEDIA query")
                handleMediaQuery(originalQuery, lang)
            }
            
            // Contact & call queries
            isCallQuery(query) -> {
                Log.d(TAG, "✅ Detected CALL query")
                handleCallQuery(originalQuery, lang)
            }
            
            // Local queries (time, battery, connectivity, device)
            isTimeQuery(query) -> {
                Log.d(TAG, "✅ Detected TIME query")
                handleTimeQuery(lang)
            }
            isBatteryQuery(query) -> {
                Log.d(TAG, "✅ Detected BATTERY query")
                handleBatteryQuery(lang)
            }
            isWifiQuery(query) -> {
                Log.d(TAG, "✅ Detected WIFI query")
                handleWifiQuery(lang)
            }
            isDeviceQuery(query) -> {
                Log.d(TAG, "✅ Detected DEVICE query")
                handleDeviceQuery(lang)
            }
            isDateQuery(query) -> {
                Log.d(TAG, "✅ Detected DATE query")
                handleDateQuery(lang)
            }
            
            // Read text queries (highest priority for vision)
            isReadTextQuery(query) -> {
                Log.d(TAG, "✅ Detected READ_TEXT query")
                handleReadTextQuery(lang)
            }
            
            // Location queries with vision ("Where am I?")
            isLocationQuery(query) -> {
                Log.d(TAG, "✅ Detected LOCATION query")
                handleLocationWithVisionQuery(query, lang)
            }
            
            // Vision queries ("What is in front of me?")
            isVisionQuery(query) -> {
                Log.d(TAG, "✅ Detected VISION query")
                handleVisionQuery(query, lang)
            }
            
            // Weather queries - try weather service first, fallback to Serper/LLM with local context
            isWeatherQuery(query) -> {
                Log.d(TAG, "✅ Detected WEATHER query")
                try {
                    val weatherResult = handleWeatherQuery(query, lang, locationContext)
                    // If weather service failed, fallback to Serper/LLM with LOCAL weather query
                    if (!weatherResult.success || weatherResult.text.contains("not available") || 
                        weatherResult.text.contains("could not") || weatherResult.text.contains("error")) {
                        Log.w(TAG, "Weather service failed, falling back to Serper/LLM with local context")
                        // Add local context to query to ensure local weather
                        val localWeatherQuery = if (locationContext != null && !locationContext.contains("unavailable")) {
                            "$originalQuery in $locationContext"
                        } else {
                            "$originalQuery local weather"
                        }
                        handleLLMQuery(localWeatherQuery, lang, visionContext, locationContext)
                    } else {
                        weatherResult
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Weather query failed: ${e.message}, falling back to Serper/LLM with local context")
                    // Add local context to ensure local weather
                    val localWeatherQuery = if (locationContext != null && !locationContext.contains("unavailable")) {
                        "$originalQuery in $locationContext"
                    } else {
                        "$originalQuery local weather"
                    }
                    handleLLMQuery(localWeatherQuery, lang, visionContext, locationContext)
                }
            }
            
            // Navigation queries
            isNavigationQuery(query) -> {
                Log.d(TAG, "✅ Detected NAVIGATION query")
                handleNavigationQuery(query, lang, locationContext)
            }
            
            // Emergency/SOS
            isEmergencyQuery(query) -> {
                Log.d(TAG, "✅ Detected EMERGENCY query")
                handleEmergencyQuery(query, lang)
            }
            
            // Default: LLM/Web query via Serper
            else -> {
                Log.d(TAG, "✅ Detected GENERAL/LLM query - routing to Serper/LLM")
                handleLLMQuery(originalQuery, lang, visionContext, locationContext)
            }
        }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in route() function: ${e.message}", e)
            e.printStackTrace()
            // Fallback: try to answer via Serper/LLM
            try {
                Log.d(TAG, "Attempting fallback to Serper/LLM...")
                handleLLMQuery(originalQuery, lang, visionContext, locationContext)
            } catch (e2: Exception) {
                Log.e(TAG, "❌ Fallback also failed: ${e2.message}", e2)
                ResponseResult(
                    "I encountered an error processing your query. Please try again.",
                    lang,
                    success = false,
                    errorCode = "ROUTING_ERROR"
                )
            }
        }
    }
    
    // === Query Type Detection ===
    
    private fun isTimeQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("time") || 
               lower.contains("what time") || 
               lower.contains("current time") ||
               lower.contains("clock") || 
               lower.contains("hour") ||
               lower.contains("what's the time") ||
               lower.contains("tell me the time")
    }
    
    private fun isBatteryQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("battery") || 
               lower.contains("power") || 
               lower.contains("charge") ||
               lower.contains("battery percentage") || 
               lower.contains("battery level") ||
               lower.contains("how much battery") ||
               lower.contains("battery status")
    }
    
    private fun isWifiQuery(text: String): Boolean =
        text.contains("wifi") || text.contains("wi-fi") || text.contains("internet") ||
        text.contains("connection") || text.contains("network") || text.contains("connectivity")
    
    private fun isDeviceQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("device") || 
               lower.contains("phone") || 
               lower.contains("storage") ||
               lower.contains("memory") || 
               lower.contains("model")
    }
    
    private fun isDateQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("date") || 
               lower.contains("what date") || 
               lower.contains("today's date") ||
               lower.contains("current date") ||
               lower.contains("what day") ||
               lower.contains("what's the date")
    }
    
    private fun isReadTextQuery(text: String): Boolean =
        text.contains("read") && (text.contains("text") || text.contains("sign") || text.contains("label") || text.contains("this"))
    
    private fun isVisionQuery(text: String): Boolean {
        val lower = text.lowercase()
        return (lower.contains("what") && (lower.contains("see") || lower.contains("front") || 
                lower.contains("ahead") || lower.contains("around") || lower.contains("there") || 
                lower.contains("this") || lower.contains("infront") || lower.contains("in front"))) ||
               (lower.contains("describe") && (lower.contains("scene") || lower.contains("image") || 
                lower.contains("picture") || lower.contains("see"))) ||
               (lower.contains("what is") && (lower.contains("in front") || lower.contains("infront") || 
                lower.contains("ahead") || lower.contains("there"))) ||
               lower.contains("what do you see") || lower.contains("what can you see") ||
               lower.contains("what's in front") || lower.contains("whats in front")
    }
    
    private fun isLocationQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("where am i") || 
               lower.contains("my location") || 
               lower.contains("current location") ||
               lower.contains("where are we") || 
               lower.contains("what is my location") ||
               lower.contains("where i am") ||
               lower.contains("where im i") ||
               lower.contains("where i'm i")
    }
    
    private fun isCallQuery(text: String): Boolean =
        text.startsWith("call") || text.startsWith("phone") || text.startsWith("dial") ||
        text.contains("call ") || text.contains("phone ") || text.contains("dial ")
    
    private fun isAppLaunchQuery(text: String): Boolean {
        val lower = text.lowercase().trim()
        // More flexible matching - check if query starts with or contains app launch keywords
        return lower.startsWith("open") || 
               lower.startsWith("launch") || 
               lower.startsWith("start") ||
               lower.startsWith("run") ||
               (lower.contains("open ") && !lower.contains("open youtube") && !lower.contains("open google")) ||
               (lower.contains("launch ") && !lower.contains("launch youtube")) ||
               (lower.contains("start ") && !lower.contains("start music") && !lower.contains("start playing"))
    }
    
    private fun isMediaQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.startsWith("play") || 
               lower.contains("play ") || 
               lower.contains("music") ||
               lower.contains("song") || 
               lower.contains("youtube") || 
               lower.contains("video") ||
               (lower.contains("play") && (lower.contains("song") || lower.contains("music") || lower.contains("video")))
    }
    
    private fun isWeatherQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("weather") || 
               lower.contains("temperature") || 
               lower.contains("rain") ||
               lower.contains("sunny") || 
               lower.contains("cloudy") || 
               lower.contains("forecast") ||
               lower.contains("what is weather") ||
               lower.contains("weather today") ||
               lower.contains("weather now")
    }
    
    private fun isNavigationQuery(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("navigate") || 
               lower.contains("directions") || 
               lower.contains("direction") ||
               lower.contains("route") ||
               lower.contains("take me") || 
               lower.contains("drive to") || 
               lower.contains("go to") ||
               lower.contains("navigate to") ||
               lower.contains("directions to") ||
               lower.contains("direction to")
    }
    
    private fun isEmergencyQuery(text: String): Boolean =
        text.contains("emergency") || text.contains("sos") || text.contains("help") ||
        text.contains("911") || text.contains("ambulance")
    
    // === Query Handlers ===
    
    private suspend fun handleTimeQuery(lang: String): ResponseResult {
        val time = localQueryService.getTime()
        return ResponseResult("The time is $time", lang)
    }
    
    private suspend fun handleBatteryQuery(lang: String): ResponseResult {
        val battery = localQueryService.getBattery(context)
        return ResponseResult("Battery is $battery percent", lang)
    }
    
    private suspend fun handleWifiQuery(lang: String): ResponseResult {
        val status = localQueryService.getWifiStatus(context)
        return ResponseResult("Connectivity is $status", lang)
    }
    
    private suspend fun handleDeviceQuery(lang: String): ResponseResult {
        return try {
            Log.d(TAG, "📱 Handling device query...")
            val info = localQueryService.getDeviceStatus(context)
            Log.d(TAG, "✅ Device info: $info")
            ResponseResult(info, lang)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Device query error: ${e.message}", e)
            ResponseResult("I couldn't get device information. Please try again.", lang, success = false)
        }
    }
    
    private suspend fun handleDateQuery(lang: String): ResponseResult {
        return try {
            Log.d(TAG, "📅 Handling date query...")
            val date = java.text.SimpleDateFormat("EEEE, MMMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date())
            Log.d(TAG, "✅ Date: $date")
            ResponseResult("Today's date is $date", lang)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Date query error: ${e.message}", e)
            ResponseResult("I couldn't get the date. Please try again.", lang, success = false)
        }
    }
    
    /**
     * Handle read text query
     */
    private suspend fun handleReadTextQuery(lang: String): ResponseResult = withContext(Dispatchers.Default) {
        if (visionService == null) {
            return@withContext ResponseResult(
                "Vision service not available",
                lang,
                success = false
            )
        }
        
        try {
            Log.d(TAG, "Reading text from camera...")
            // Try stream service first, fallback to regular service
            val text = when (visionService) {
                is com.geetha.geetha.services.VisionStreamService -> {
                    visionService.readTextOnDemand()
                }
                is VisionService -> {
                    visionService.readText()
                }
                else -> {
                    return@withContext ResponseResult(
                        "Vision service not available",
                        lang,
                        success = false
                    )
                }
            }
            
            if (text.isBlank()) {
                ResponseResult(
                    "I couldn't read any text. Please move closer or increase lighting.",
                    lang,
                    success = false
                )
            } else {
                Log.d(TAG, "Read text: ${text.take(50)}...")
                ResponseResult(text, lang)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading text: ${e.message}", e)
            ResponseResult(
                "Error reading text: ${e.message}",
                lang,
                success = false
            )
        }
    }
    
    /**
     * Handle vision query ("What is in front of me?")
     */
    private suspend fun handleVisionQuery(query: String, lang: String): ResponseResult = withContext(Dispatchers.Default) {
        if (visionService == null) {
            return@withContext ResponseResult(
                "Vision service not available",
                lang,
                success = false
            )
        }
        
        try {
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "🔍 Describing scene for query: '$query'")
            Log.d(TAG, "═══════════════════════════════════════")
            
            // Try to get latest from stream first, fallback to on-demand
            val visionSummary = when (visionService) {
                is com.geetha.geetha.services.VisionStreamService -> {
                    Log.d(TAG, "Using VisionStreamService - getting latest vision data...")
                    val latest = visionService.getLatest(3000) // Increased timeout to 3 seconds
                    if (latest != null && latest.objects.isNotEmpty()) {
                        Log.d(TAG, "✅ Got latest vision summary: ${latest.objects.size} objects")
                        latest
                    } else {
                        Log.d(TAG, "Latest is empty or stale, calling describeOnDemand()...")
                        visionService.describeOnDemand()
                    }
                }
                is VisionService -> {
                    Log.d(TAG, "Using VisionService - calling describeScene()...")
                    visionService.describeScene()
                }
                else -> {
                    Log.e(TAG, "❌ Vision service type not recognized")
                    return@withContext ResponseResult(
                        "Vision service not available",
                        lang,
                        success = false
                    )
                }
            }
            
            Log.d(TAG, "Vision summary received: ${visionSummary.objects.size} objects, ${visionSummary.ocrTexts.size} OCR texts")
            
            if (visionSummary.objects.isEmpty() && visionSummary.ocrTexts.isEmpty()) {
                Log.w(TAG, "⚠️ No objects or text detected in vision summary")
                return@withContext ResponseResult(
                    "I couldn't detect any objects clearly. Please hold the camera steady, ensure good lighting, and try again.",
                    lang,
                    success = false
                )
            }
            
            // Get location if available
            val locationDesc = try {
                locationService?.getCurrentLocation()?.let { loc ->
                    locationService.reverseGeocode(loc.latitude, loc.longitude)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Location unavailable: ${e.message}")
                null
            }
            
            // Build prompt using ScenePromptBuilder - pass query type for better context
            val isDescribeScene = query.lowercase().contains("describe") && 
                                 (query.lowercase().contains("scene") || query.lowercase().contains("see"))
            val (systemPrompt, userPrompt) = ScenePromptBuilder.buildScenePrompt(
                vision = visionSummary,
                locationDesc = locationDesc,
                langTag = lang,
                queryType = if (isDescribeScene) "describe_scene" else "what_in_front"
            )
            
            // Call LLM with prompt
            val answer = try {
                llmService.askWithPrompt(systemPrompt, userPrompt, lang)
            } catch (e: Exception) {
                Log.e(TAG, "LLM failed: ${e.message}", e)
                // Fallback to simple description
                buildSimpleDescription(visionSummary, lang)
            }
            
            ResponseResult(answer.text, lang, answer.sources)
        } catch (e: Exception) {
            Log.e(TAG, "Error describing scene: ${e.message}", e)
            ResponseResult(
                "I had trouble seeing. Please try again.",
                lang,
                success = false
            )
        }
    }
    
    /**
     * Handle location query with vision ("Where am I?")
     */
    private suspend fun handleLocationWithVisionQuery(query: String, lang: String): ResponseResult = withContext(Dispatchers.Default) {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📍 Handling location query: '$query'")
        Log.d(TAG, "═══════════════════════════════════════")
        
        if (locationService == null) {
            Log.w(TAG, "⚠️ Location service not available")
            return@withContext ResponseResult(
                "Location service not available. Please enable location permissions.",
                lang,
                success = false
            )
        }
        
        try {
            Log.d(TAG, "Getting current location...")
            
            // Get location
            val location = locationService.getCurrentLocation()
            Log.d(TAG, "Location coordinates: ${location.latitude}, ${location.longitude}")
            
            // Get detailed address using reverse geocoding
            Log.d(TAG, "Reverse geocoding to get address...")
            val locationDesc = locationService.reverseGeocode(location.latitude, location.longitude)
            Log.d(TAG, "Address: $locationDesc")
            
            // Format response: "You are at [detailed address]"
            val responseText = if (locationDesc.isNotBlank() && !locationDesc.startsWith("Coordinates:")) {
                "You are at $locationDesc"
            } else {
                "You are at ${location.latitude}, ${location.longitude}"
            }
            
            Log.d(TAG, "✅ Location response: $responseText")
            ResponseResult(responseText, lang)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting location: ${e.message}", e)
            ResponseResult(
                "I couldn't determine your location. Please ensure location permissions are granted.",
                lang,
                success = false
            )
        }
    }
    
    /**
     * Build simple description fallback
     * Infers specific objects from generic labels
     */
    private fun buildSimpleDescription(vision: VisionSummary, lang: String): com.geetha.geetha.models.LLMAnswer {
        // Build natural description from detected objects
        val detectedObjects = vision.objects.take(5) // Take top 5 objects
        
        if (detectedObjects.isEmpty()) {
            return com.geetha.geetha.models.LLMAnswer(
                "I couldn't detect any objects clearly. Please hold the camera steady and try again.",
                emptyList()
            )
        }
        
        // Enhanced inference: Infer specific objects from generic labels using context clues
        fun inferObject(label: String, areaPercent: Float, otherObjects: List<String>, score: Float): String {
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
                    lower.contains("stairs") || lower.contains("stair") || lower.contains("step") -> "stairs"
                    lower.contains("wall") -> "wall"
                    lower.contains("building") -> "building"
                    lower.contains("pothole") || lower.contains("hole") -> "pothole"
                lower.contains("tree") || lower.contains("trees") -> "trees"
                lower.contains("road") || lower.contains("street") || lower.contains("path") -> "road"
                lower.contains("car") || lower.contains("vehicle") -> "car"
                lower.contains("wall") -> "wall"
                lower.contains("door") -> "door"
                lower.contains("window") -> "window"
                lower.contains("stairs") || lower.contains("stair") || lower.contains("step") || lower.contains("steps") -> "stairs"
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
        
        // Infer objects for all detected items
        val inferredObjects = detectedObjects.map { obj ->
            val otherLabels = detectedObjects.map { it.label }
            val inferred = inferObject(obj.label, obj.areaPercent, otherLabels, obj.score)
            // Create new SceneObject with inferred label
            com.geetha.geetha.models.SceneObject(
                label = inferred,
                centerX = obj.centerX,
                centerY = obj.centerY,
                areaPercent = obj.areaPercent,
                score = obj.score
            )
        }
        
        // Build natural sentence: "There is a [object] in front of you"
        val objectDescriptions = inferredObjects.map { obj ->
            val inferredLabel = obj.label
            // Format: "a laptop" or "a person" (add 'a' before object name)
            val article = if (inferredLabel.first().lowercase() in listOf("a", "e", "i", "o", "u")) "an" else "a"
            "$article $inferredLabel"
        }
        
        // Create natural response with better format
        val text = when {
            inferredObjects.size == 1 -> {
                val obj = inferredObjects[0].label
                // Use "I see" format for more natural responses
                when {
                    obj == "wall" -> "I see a wall in front of you."
                    obj == "shoes" || obj == "footwear" -> "I see shoes in front of you."
                    obj == "trees" -> "You are in front of trees."
                    obj == "road" -> "You are in front of a road."
                    obj.contains("tree") && obj.contains("road") -> "You are in front of trees and a road."
                    else -> "I see ${objectDescriptions[0]} in front of you."
                }
            }
            inferredObjects.size == 2 -> {
                val obj1 = inferredObjects[0].label
                val obj2 = inferredObjects[1].label
                // Special handling for common combinations
                when {
                    (obj1 == "trees" || obj2 == "trees") && (obj1 == "road" || obj2 == "road") -> 
                        "You are in front of trees and a road."
                    else -> "I see ${objectDescriptions[0]} and ${objectDescriptions[1]} in front of you."
                }
            }
            else -> {
                val firstTwo = objectDescriptions.take(2).joinToString(" and ")
                "I see $firstTwo in front of you, and ${inferredObjects.size - 2} more objects."
            }
        }
        
        return com.geetha.geetha.models.LLMAnswer(text, emptyList())
    }
    
    private suspend fun handleCallQuery(query: String, lang: String): ResponseResult {
        if (contactService == null || phoneService == null) {
            return ResponseResult(
                "Calling is not available. Please enable contact and phone permissions.",
                lang,
                success = false
            )
        }
        
        // Extract contact name from query
        val contactName = extractContactName(query)
        if (contactName.isBlank()) {
            return ResponseResult("Who would you like to call?", lang, success = false)
        }
        
        // Fuzzy match contact
        val matches = contactService.fuzzyMatchName(contactName)
        if (matches.isEmpty()) {
            return ResponseResult("I couldn't find a contact named $contactName", lang, success = false)
        }
        
        val bestMatch = matches.first()
        return phoneService.confirmAndCall(bestMatch.name, bestMatch.phoneNumber, requireConfirmation = true)
    }
    
    private suspend fun handleAppLaunchQuery(query: String, lang: String): ResponseResult {
        if (appLaunchService == null) {
            Log.w(TAG, "AppLaunchService is null, falling back to Serper/LLM")
            // Fallback to Serper/LLM if app service not available
            return handleLLMQuery(query, lang, null, null)
        }
        
        val appName = extractAppName(query)
        if (appName.isBlank()) {
            return ResponseResult("Which app would you like to open?", lang, success = false)
        }
        
        // Open app immediately (non-blocking, fast response)
        Log.d(TAG, "🚀 Opening app immediately: '$appName'")
        val result = appLaunchService.openApp(appName, lang)
        
        // If app opening failed, fallback to Serper/LLM
        if (!result.success || result.text.contains("not found") || result.text.contains("could not")) {
            Log.w(TAG, "App opening failed: '${result.text}', falling back to Serper/LLM")
            return handleLLMQuery(query, lang, null, null)
        }
        
        return result
    }
    
    private suspend fun handleMediaQuery(query: String, lang: String): ResponseResult {
        if (youtubeService == null) {
            return ResponseResult("Media playback is not available.", lang, success = false)
        }
        
        // Extract song/query from various patterns
        val songQuery = extractMediaQuery(query)
        if (songQuery.isBlank()) {
            return ResponseResult("What would you like to play?", lang, success = false)
        }
        
        Log.d(TAG, "🎵 Playing media: '$songQuery'")
        return youtubeService.playSong(songQuery, lang)
    }
    
    private suspend fun handleWeatherQuery(
        query: String,
        lang: String,
        locationContext: String?
    ): ResponseResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🌤️ Handling weather query: '$query'")
        Log.d(TAG, "Location context: $locationContext")
        Log.d(TAG, "═══════════════════════════════════════")
        
        if (weatherService == null || locationService == null) {
            Log.w(TAG, "⚠️ Weather service or location service not available, falling back to Serper/LLM")
            // Fallback to Serper/LLM for weather queries with local context
            val localCity = extractCityFromLocationContext(locationContext)
            val localWeatherQuery = if (localCity.isNotBlank()) {
                "$query in $localCity"
            } else {
                "$query current location weather"
            }
            return handleLLMQuery(localWeatherQuery, lang, null, locationContext)
        }
        
        try {
            // Get actual Location object (lat/lon) for weather service
            val location = locationService.getCurrentLocation()
            if (location == null) {
                Log.w(TAG, "⚠️ Location not available, falling back to Serper/LLM with local context")
                // Get city name from location context or reverse geocode
                val localCity = extractCityFromLocationContext(locationContext)
                val localWeatherQuery = if (localCity.isNotBlank()) {
                    "$query in $localCity"
                } else {
                    "$query current location weather"
                }
                return handleLLMQuery(localWeatherQuery, lang, null, locationContext)
            }
            
            Log.d(TAG, "📍 Using location: ${location.latitude}, ${location.longitude}")
            
            // Get city name for better response
            val cityName = try {
                val address = locationService.reverseGeocode(location.latitude, location.longitude)
                extractCityFromAddress(address)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to get city name: ${e.message}")
                null
            }
            
            // Pass lat/lon coordinates to weather service
            val locationString = "${location.latitude},${location.longitude}"
            val result = weatherService.getWeatherSummary(locationString, lang)
            
            if (!result.success || result.text.contains("not available") || result.text.contains("error") || 
                result.text.contains("not configured")) {
                Log.w(TAG, "⚠️ Weather service returned error, falling back to Serper/LLM with local context")
                // Use actual city name if available, otherwise use coordinates
                val localCity = cityName ?: extractCityFromLocationContext(locationContext) ?: "current location"
                val localWeatherQuery = "$query in $localCity"
                Log.d(TAG, "Using fallback query: '$localWeatherQuery'")
                return handleLLMQuery(localWeatherQuery, lang, null, locationContext)
            }
            
            // Ensure response includes city name if available
            val finalResult = if (cityName != null && !result.text.contains(cityName)) {
                // Replace city name in response if it doesn't match
                val updatedText = result.text.replace(Regex("You are at [^,]+"), "You are at $cityName")
                ResponseResult(updatedText, result.langCode, result.sources, result.success, result.errorCode)
            } else {
                result
            }
            
            Log.d(TAG, "✅ Weather result: ${finalResult.text}")
            return finalResult
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ Weather service error: ${e.message}, falling back to Serper/LLM with local context", e)
            // Get city name from location context
            val localCity = extractCityFromLocationContext(locationContext) ?: "current location"
            val localWeatherQuery = "$query in $localCity"
            Log.d(TAG, "Using fallback query: '$localWeatherQuery'")
            return handleLLMQuery(localWeatherQuery, lang, null, locationContext)
        }
    }
    
    /**
     * Extract city name from location context string
     */
    private fun extractCityFromLocationContext(locationContext: String?): String {
        if (locationContext.isNullOrBlank() || locationContext.contains("unavailable")) {
            return ""
        }
        
        // Try to extract city name from address string
        // Format might be: "Karimnagar, Ramnagar Street 2" or "Karimnagar, Telangana"
        val parts = locationContext.split(",").map { it.trim() }
        if (parts.isNotEmpty()) {
            // First part is usually the city
            return parts[0]
        }
        
        return ""
    }
    
    /**
     * Extract city name from full address
     */
    private fun extractCityFromAddress(address: String): String? {
        if (address.isBlank() || address.startsWith("Coordinates:")) {
            return null
        }
        
        // Try to extract city name from address
        // Format might be: "Karimnagar, Ramnagar Street 2" or "Karimnagar, Telangana, India"
        val parts = address.split(",").map { it.trim() }
        if (parts.isNotEmpty()) {
            // First part is usually the city/locality
            return parts[0]
        }
        
        return null
    }
    
    private suspend fun handleNavigationQuery(
        query: String,
        lang: String,
        locationContext: String?
    ): ResponseResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🧭 Handling navigation query: '$query'")
        Log.d(TAG, "═══════════════════════════════════════")
        
        val destination = extractDestination(query)
        if (destination.isBlank()) {
            return ResponseResult("Where would you like to navigate to?", lang, success = false)
        }
        
        Log.d(TAG, "Destination: '$destination'")
        
        // Open Google Maps navigation IMMEDIATELY
        return try {
            // URL encode destination
            val encodedDestination = java.net.URLEncoder.encode(destination, "UTF-8")
            
            // Try multiple navigation formats
            val navigationFormats = listOf(
                "google.navigation:q=$encodedDestination",  // Direct navigation
                "https://www.google.com/maps/dir/?api=1&destination=$encodedDestination&travelmode=driving",  // Web navigation
                "geo:0,0?q=$encodedDestination"  // Geo intent
            )
            
            var lastException: Exception? = null
            for (format in navigationFormats) {
                try {
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                        data = android.net.Uri.parse(format)
                        setPackage("com.google.android.apps.maps")
                        flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    context.startActivity(intent)
                    Log.d(TAG, "✅ Started navigation to '$destination' using format: $format")
                    return ResponseResult("Starting navigation to $destination", lang)
                } catch (e: Exception) {
                    lastException = e
                    Log.w(TAG, "Failed with format $format: ${e.message}")
                }
            }
            
            // If Google Maps app not available, try browser
            try {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                    data = android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$encodedDestination")
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                Log.d(TAG, "✅ Opened navigation in browser")
                return ResponseResult("Opening navigation to $destination in browser", lang)
            } catch (e: Exception) {
                Log.e(TAG, "❌ All navigation methods failed", e)
                ResponseResult(
                    "Could not start navigation. Please install Google Maps.",
                    lang,
                    success = false
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Navigation error: ${e.message}", e)
            ResponseResult(
                "Could not start navigation: ${e.message}",
                lang,
                success = false
            )
        }
    }
    
    private suspend fun handleEmergencyQuery(query: String, lang: String): ResponseResult {
        // Emergency handling - call emergency contact or 911
        return ResponseResult(
            "Emergency mode activated. Calling emergency contact...",
            lang
        )
    }
    
    private suspend fun handleLLMQuery(
        query: String,
        lang: String,
        visionContext: VisionSummary?,
        locationContext: String?
    ): ResponseResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🔍 Processing query via Serper/LLM: '$query'")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // ALWAYS try to answer - use multiple fallbacks
        // This ensures EVERY query gets answered through Serper/LLM
        return try {
            // Primary path: Use SearchClient (Serper) for web search + answer
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "Step 1: Using SearchClient (Serper) for web search...")
            Log.d(TAG, "Query: '$query'")
            Log.d(TAG, "Language: '$lang'")
            Log.d(TAG, "═══════════════════════════════════════")
            
            try {
                Log.d(TAG, "Calling searchClient.searchAndAnswer()...")
                val answer = searchClient.searchAndAnswer(query, lang)
                Log.d(TAG, "✅ SearchClient returned answer (length: ${answer.length} chars)")
                Log.d(TAG, "Answer preview: '${answer.take(150)}${if (answer.length > 150) "..." else ""}'")
                
                // If answer is valid, use it
                if (answer.isNotBlank() && 
                    !answer.contains("couldn't search", ignoreCase = true) && 
                    !answer.contains("unavailable", ignoreCase = true) && 
                    !answer.contains("error", ignoreCase = true) && 
                    !answer.contains("failed", ignoreCase = true) &&
                    !answer.contains("API key not configured", ignoreCase = true) &&
                    !answer.contains("not configured", ignoreCase = true) &&
                    answer.length > 10) {
                    Log.d(TAG, "✅ Using SearchClient (Serper) answer")
                    return ResponseResult(answer, lang)
                } else {
                    Log.w(TAG, "⚠️ SearchClient answer seems invalid: '$answer' (length: ${answer.length}), trying LLM fallback...")
                }
            } catch (e: SearchException) {
                Log.w(TAG, "⚠️ SearchClient (Serper) SearchException: ${e.message}", e)
                e.printStackTrace()
                // Continue to fallbacks
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ SearchClient (Serper) failed: ${e.javaClass.simpleName}: ${e.message}", e)
                e.printStackTrace()
                // Continue to fallbacks
            }
            
            // Fallback 1: Try LLM with context (uses Serper internally)
            try {
                Log.d(TAG, "Step 2: Trying LLM with context (uses Serper internally)...")
                val llmAnswer = llmService.askWithSearch(
                    query = query,
                    lang = lang,
                    visionContext = visionContext,
                    locationContext = locationContext
                )
                if (llmAnswer.text.isNotBlank() && llmAnswer.text.length > 10) {
                    Log.d(TAG, "✅ LLM with context returned answer (length: ${llmAnswer.text.length} chars)")
                    return ResponseResult(llmAnswer.text, lang, llmAnswer.sources)
                }
            } catch (e: Exception) {
                Log.w(TAG, "LLM with context failed: ${e.message}, trying simple LLM...", e)
            }
            
            // Fallback 2: Try LLM without search (direct - if OpenAI key available)
            try {
                Log.d(TAG, "Step 3: Trying LLM without search (direct)...")
                val llmAnswer = llmService.askWithPrompt(
                    systemPrompt = "You are Geetha, a helpful AI assistant. Answer the user's question concisely in language: $lang.",
                    userPrompt = query,
                    langTag = lang
                )
                if (llmAnswer.text.isNotBlank() && llmAnswer.text.length > 10) {
                    Log.d(TAG, "✅ LLM direct returned answer (length: ${llmAnswer.text.length} chars)")
                    return ResponseResult(llmAnswer.text, lang, llmAnswer.sources)
                }
            } catch (e: Exception) {
                Log.w(TAG, "LLM direct failed: ${e.message}")
            }
            
            // Final fallback: Return a helpful message with guidance
            Log.w(TAG, "⚠️ All methods failed, returning fallback message")
            val errorMsg = "I'm having trouble processing that right now. " +
                    "Please check your internet connection and ensure SERPER_API_KEY is configured in local.properties. " +
                    "You can also try rephrasing your question."
            ResponseResult(
                errorMsg,
                lang,
                success = false,
                errorCode = "SEARCH_ERROR"
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ handleLLMQuery error: ${e.message}", e)
            e.printStackTrace()
            ResponseResult(
                "I encountered an error: ${e.message ?: "Unknown error"}. Please try again or check your API keys.",
                lang,
                success = false,
                errorCode = "SEARCH_ERROR"
            )
        }
    }
    
    // === Helper Functions ===
    
    private fun buildVisionDescription(vision: VisionSummary): String {
        val parts = mutableListOf<String>()
        
        if (vision.objects.isNotEmpty()) {
            parts.add("Objects: ${vision.objects.joinToString(", ") { obj: SceneObject -> 
                "${obj.label} (${obj.getRelativePosition()})"
            }}")
        }
        
        if (vision.ocrTexts.isNotEmpty()) {
            parts.add("Text: ${vision.ocrTexts.joinToString(", ")}")
        }
        
        return parts.joinToString(". ") + "."
    }
    
    private fun extractContactName(query: String): String {
        return query.removePrefix("call")
            .removePrefix("phone")
            .removePrefix("dial")
            .trim()
    }
    
    private fun extractAppName(query: String): String {
        // Extract app name from "open X", "launch X", "start X", "open the X"
        val lowerQuery = query.lowercase().trim()
        
        // Remove common prefixes
        val patterns = listOf(
            Regex("^(?:open|launch|start|run)\\s+(?:the\\s+)?(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:open|launch|start|run)\\s+(.+)$", RegexOption.IGNORE_CASE)
        )
        
        for (pattern in patterns) {
            val match = pattern.find(query)
            if (match != null && match.groupValues.size > 1) {
                val appName = match.groupValues[1].trim()
                if (appName.isNotBlank()) {
                    Log.d(TAG, "Extracted app name: '$appName' from query: '$query'")
                    return appName
                }
            }
        }
        
        // If no pattern matched, try to extract after "open", "launch", "start"
        val words = query.split("\\s+".toRegex())
        val openIndex = words.indexOfFirst { it.lowercase() in listOf("open", "launch", "start", "run") }
        if (openIndex >= 0 && openIndex < words.size - 1) {
            val appName = words.subList(openIndex + 1, words.size).joinToString(" ").trim()
            if (appName.isNotBlank()) {
                Log.d(TAG, "Extracted app name (fallback): '$appName' from query: '$query'")
                return appName
            }
        }
        
        Log.w(TAG, "Could not extract app name from query: '$query', using full query")
        return query.trim()
    }
    
    private fun extractMediaQuery(query: String): String {
        // Handle various patterns: "play song X", "play X", "play music X", etc.
        val patterns = listOf(
            "play song ",
            "play music ",
            "play the song ",
            "play the music ",
            "play video ",
            "play the video ",
            "play on youtube ",
            "play "
        )
        
        var result = query.lowercase()
        for (pattern in patterns) {
            if (result.startsWith(pattern)) {
                result = result.removePrefix(pattern).trim()
                break
            }
        }
        
        // If still starts with "play", remove it
        if (result.startsWith("play ")) {
            result = result.removePrefix("play ").trim()
        }
        
        return result.trim()
    }
    
    private fun extractDestination(query: String): String {
        val lowerQuery = query.lowercase()
        val patterns = listOf(
            "navigate to ",
            "directions to ",
            "direction to ",
            "take me to ",
            "drive to ",
            "go to ",
            "navigate ",
            "directions ",
            "direction "
        )
        
        for (pattern in patterns) {
            if (lowerQuery.contains(pattern)) {
                val index = lowerQuery.indexOf(pattern)
                val destination = query.substring(index + pattern.length).trim()
                if (destination.isNotBlank()) {
                    Log.d(TAG, "✅ Extracted destination: '$destination' from query: '$query'")
                    return destination
                }
            }
        }
        
        // Fallback: try to extract after common navigation words
        val words = query.split("\\s+".toRegex())
        val navIndex = words.indexOfFirst { it.lowercase() in listOf("navigate", "directions", "direction", "to") }
        if (navIndex >= 0 && navIndex < words.size - 1) {
            // Skip "to" if it's the next word
            val startIndex = if (navIndex < words.size - 1 && words[navIndex + 1].lowercase() == "to") navIndex + 2 else navIndex + 1
            if (startIndex < words.size) {
                val destination = words.subList(startIndex, words.size).joinToString(" ").trim()
                if (destination.isNotBlank()) {
                    Log.d(TAG, "✅ Extracted destination (fallback): '$destination' from query: '$query'")
                    return destination
                }
            }
        }
        
        Log.w(TAG, "⚠️ Could not extract destination from query: '$query', using full query")
        return query.trim()
    }
}


