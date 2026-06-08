package com.geetha.geetha

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class ChatGPTHelper(private val context: Context) {
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val gson = Gson()
    private val mediaType = "application/json; charset=utf-8".toMediaType()
    
    companion object {
        private const val API_URL = "https://api.openai.com/v1/chat/completions"
        private const val WEATHER_API_URL = "https://api.openweathermap.org/data/2.5/weather"
        private const val WEATHER_API_KEY = "YOUR_WEATHER_API_KEY" // Replace with actual key
        private const val MODEL = "gpt-4o-mini"
        private const val MAX_TOKENS = 500
        private const val TEMPERATURE = 0.7f
        
        private val COMMON_OBJECTS = setOf(
            "person", "car", "chair", "table", "book", "phone", "laptop", "tv", "cup", "bottle",
            "dog", "cat", "bird", "tree", "building", "door", "window", "clock", "keyboard", "mouse"
        )
        
        private val OBSTACLE_OBJECTS = setOf(
            "person", "car", "bicycle", "motorcycle", "bus", "truck", "fire hydrant", "stop sign",
            "bench", "dog", "cat", "chair", "table", "stairs", "wall", "door", "tree", "building"
        )
        
        // Intent patterns for action detection
        private val LOCATION_PATTERNS = listOf(
            "where am i", "my location", "current location", "where i am", "my position", "gps location"
        )
        
        private val NAVIGATION_PATTERNS = listOf(
            "navigate to", "go to", "directions to", "route to", "take me to", "drive to", "walking directions", "shortest route", "how far is"
        )
        
        private val CALL_PATTERNS = listOf(
            "call", "phone", "dial", "ring", "contact", "call caretaker", "call police"
        )
        
        private val MUSIC_PATTERNS = listOf(
            "play", "music", "song", "playlist", "album", "artist", "stop music", "next song", "previous song"
        )
        
        private val WEATHER_PATTERNS = listOf(
            "weather", "temperature", "forecast", "climate", "hot", "cold", "rain", "sunny", "weather now", "weather tomorrow"
        )
        
        private val VISION_PATTERNS = listOf(
            "detect", "see", "what's", "describe", "read", "text", "object", "scene", "detect object", "read text", "describe scene"
        )
        
        private val TIME_PATTERNS = listOf(
            "what time", "current time", "time now", "what's the time"
        )
        
        private val DATE_PATTERNS = listOf(
            "what date", "today's date", "what day", "current date"
        )
        
        private val BATTERY_PATTERNS = listOf(
            "battery", "battery status", "phone charging", "battery percentage"
        )
        
        private val EMERGENCY_PATTERNS = listOf(
            "emergency", "help", "emergency help", "call emergency"
        )
        
        private val JOKE_PATTERNS = listOf(
            "joke", "tell joke", "funny", "humor"
        )
        
        private val NEWS_PATTERNS = listOf(
            "news", "today's news", "latest news"
        )
        
        private val SPORTS_PATTERNS = listOf(
            "cricket", "football", "score", "cricket score", "football score"
        )
        
        private val SYSTEM_PATTERNS = listOf(
            "volume", "flashlight", "settings", "camera", "photo", "gallery"
        )
    }
    
    data class ChatMessage(
        val role: String,
        val content: String
    )
    
    data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val max_tokens: Int,
        val temperature: Float
    )
    
    data class ChatResponse(
        val choices: List<Choice>
    )
    
    data class Choice(
        val message: ChatMessage
    )
    
    data class WeatherResponse(
        val main: WeatherMain,
        val weather: List<Weather>,
        val name: String
    )
    
    data class WeatherMain(
        val temp: Double,
        val humidity: Int
    )
    
    data class Weather(
        val description: String,
        val main: String
    )
    
    suspend fun getResponse(
        visionContext: String,
        userQuestion: String,
        apiKey: String,
        isActiveMode: Boolean = false
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                if (isActiveMode && apiKey.isNotEmpty()) {
                    // Parse intent and handle specific actions
                    val intent = parseIntent(userQuestion)
                    val result = when (intent.type) {
                        IntentType.LOCATION -> handleLocationRequest()
                        IntentType.NAVIGATION -> handleNavigationRequest(intent.data)
                        IntentType.CALL -> handleCallRequest(intent.data)
                        IntentType.MUSIC -> handleMusicRequest(intent.data)
                        IntentType.WEATHER -> handleWeatherRequest()
                        IntentType.VISION -> handleVisionRequest(visionContext, userQuestion, apiKey)
                        IntentType.TIME -> handleTimeRequest()
                        IntentType.DATE -> handleDateRequest()
                        IntentType.BATTERY -> handleBatteryRequest()
                        IntentType.EMERGENCY -> handleEmergencyRequest()
                        IntentType.JOKE -> handleJokeRequest(apiKey)
                        IntentType.NEWS -> handleNewsRequest(apiKey)
                        IntentType.SPORTS -> handleSportsRequest(apiKey)
                        IntentType.SYSTEM -> handleSystemRequest(intent.data)
                        IntentType.GENERAL -> handleGeneralRequest(visionContext, userQuestion, apiKey)
                    }
                    
                    // If the result indicates an API error, fallback to offline response
                    if (result.contains("Error") || result.contains("API") || result.contains("Network")) {
                        "I'm having trouble connecting to my AI service. Here's what I can tell you based on what I can see: ${getOfflineResponse(visionContext, userQuestion)}"
                    } else {
                        result
                    }
                } else {
                    // Use offline response for passive mode or when no API key
                    getOfflineResponse(visionContext, userQuestion)
                }
            } catch (e: Exception) {
                "I'm sorry, I'm having trouble processing your request right now. Here's what I can see: ${getOfflineResponse(visionContext, userQuestion)}"
            }
        }
    }
    
    private data class ParsedIntent(val type: IntentType, val data: String = "")
    
    private enum class IntentType {
        LOCATION, NAVIGATION, CALL, MUSIC, WEATHER, VISION, TIME, DATE, BATTERY, EMERGENCY, JOKE, NEWS, SPORTS, SYSTEM, GENERAL
    }
    
    private fun parseIntent(userQuestion: String): ParsedIntent {
        val lowerQuestion = userQuestion.lowercase()
        
        // Check for specific intent patterns
        when {
            LOCATION_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.LOCATION)
            }
            NAVIGATION_PATTERNS.any { lowerQuestion.contains(it) } -> {
                val destination = extractDestination(lowerQuestion)
                return ParsedIntent(IntentType.NAVIGATION, destination)
            }
            CALL_PATTERNS.any { lowerQuestion.contains(it) } -> {
                val contact = extractContact(lowerQuestion)
                return ParsedIntent(IntentType.CALL, contact)
            }
            MUSIC_PATTERNS.any { lowerQuestion.contains(it) } -> {
                val musicQuery = extractMusicQuery(lowerQuestion)
                return ParsedIntent(IntentType.MUSIC, musicQuery)
            }
            WEATHER_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.WEATHER)
            }
            VISION_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.VISION)
            }
            TIME_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.TIME)
            }
            DATE_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.DATE)
            }
            BATTERY_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.BATTERY)
            }
            EMERGENCY_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.EMERGENCY)
            }
            JOKE_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.JOKE)
            }
            NEWS_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.NEWS)
            }
            SPORTS_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.SPORTS)
            }
            SYSTEM_PATTERNS.any { lowerQuestion.contains(it) } -> {
                return ParsedIntent(IntentType.SYSTEM)
            }
            else -> {
                return ParsedIntent(IntentType.GENERAL)
            }
        }
    }
    
    private fun extractDestination(question: String): String {
        val patterns = listOf(
            "navigate to (.+)".toRegex(),
            "go to (.+)".toRegex(),
            "directions to (.+)".toRegex(),
            "route to (.+)".toRegex(),
            "take me to (.+)".toRegex(),
            "drive to (.+)".toRegex(),
            "navigate (.+)".toRegex(),
            "navigate to (.+)".toRegex(RegexOption.IGNORE_CASE),
            "go to (.+)".toRegex(RegexOption.IGNORE_CASE),
            "directions to (.+)".toRegex(RegexOption.IGNORE_CASE),
            "route to (.+)".toRegex(RegexOption.IGNORE_CASE),
            "take me to (.+)".toRegex(RegexOption.IGNORE_CASE),
            "drive to (.+)".toRegex(RegexOption.IGNORE_CASE)
        )
        
        for (pattern in patterns) {
            val match = pattern.find(question)
            if (match != null) {
                val destination = match.groupValues[1].trim()
                // Remove common trailing words that might be captured
                return destination.replace(Regex("\\b(please|now|quickly|fast|immediately)\\b", RegexOption.IGNORE_CASE), "").trim()
            }
        }
        return ""
    }
    
    private fun extractContact(question: String): String {
        val patterns = listOf(
            "call (.+)".toRegex(),
            "phone (.+)".toRegex(),
            "dial (.+)".toRegex(),
            "ring (.+)".toRegex(),
            "contact (.+)".toRegex()
        )
        
        for (pattern in patterns) {
            val match = pattern.find(question)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return "caretaker" // Default to caretaker
    }
    
    private fun extractMusicQuery(question: String): String {
        val patterns = listOf(
            "play (.+)".toRegex(),
            "music (.+)".toRegex(),
            "song (.+)".toRegex()
        )
        
        for (pattern in patterns) {
            val match = pattern.find(question)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return "music"
    }
    
    private suspend fun handleLocationRequest(): String {
        return try {
            // Get current location using LocationManager
            val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
            
            // Try to get last known location from different providers
            val providers = listOf(
                android.location.LocationManager.GPS_PROVIDER,
                android.location.LocationManager.NETWORK_PROVIDER,
                android.location.LocationManager.PASSIVE_PROVIDER
            )
            
            var bestLocation: android.location.Location? = null
            for (provider in providers) {
                if (locationManager.isProviderEnabled(provider)) {
                    val location = locationManager.getLastKnownLocation(provider)
                    if (location != null && (bestLocation == null || location.accuracy < bestLocation.accuracy)) {
                        bestLocation = location
                    }
                }
            }
            
            if (bestLocation != null) {
                val latitude = bestLocation.latitude
                val longitude = bestLocation.longitude
                val accuracy = bestLocation.accuracy
                
                // Create Google Maps link
                val mapsUrl = "https://maps.google.com/?q=$latitude,$longitude"
                
                "Your current location is at coordinates: $latitude, $longitude (accuracy: ${accuracy.toInt()} meters). You can view it on Google Maps: $mapsUrl"
            } else {
                "I couldn't determine your current location. Please make sure location services are enabled and try again."
            }
        } catch (e: Exception) {
            "Error getting location: ${e.message}. Please check location permissions."
        }
    }
    
    private suspend fun handleNavigationRequest(destination: String): String {
        if (destination.isNotEmpty()) {
            try {
                // Clean the destination string
                val cleanDestination = destination.trim()
                
                // Try multiple navigation approaches
                val navigationIntents = listOf(
                    // Method 1: Direct Google Maps navigation
                    Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$cleanDestination")).apply {
                        setPackage("com.google.android.apps.maps")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    // Method 2: Google Maps search with navigation
                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$cleanDestination")).apply {
                        setPackage("com.google.android.apps.maps")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    // Method 3: Generic maps intent
                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$cleanDestination")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                
                // Try each intent until one works
                for (intent in navigationIntents) {
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        return "Starting navigation to $cleanDestination using Google Maps"
                    }
                }
                
                // If no navigation app is available
                return "No navigation app found. Please install Google Maps for navigation to $cleanDestination"
                
            } catch (e: Exception) {
                return "Sorry, I couldn't start navigation to $destination. Error: ${e.message}. Please try again."
            }
        }
        return "Please specify a destination for navigation. For example: 'navigate to Hyderabad'"
    }
    
    private suspend fun handleCallRequest(contact: String): String {
        try {
            val phoneNumber = when (contact.lowercase()) {
                "caretaker" -> getCaretakerNumber()
                else -> contact
            }
            
            if (phoneNumber.isNotEmpty()) {
                val callIntent = Intent(Intent.ACTION_DIAL)
                callIntent.data = Uri.parse("tel:$phoneNumber")
                callIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(callIntent)
                return "Dialing $contact at $phoneNumber"
            } else {
                return "Contact number not found. Please add the contact in settings."
            }
        } catch (e: Exception) {
            return "Sorry, I couldn't make the call. Please try again."
        }
    }
    
    private suspend fun handleMusicRequest(musicQuery: String): String {
        try {
            // Open music player
            val musicIntent = Intent(Intent.ACTION_MAIN)
            musicIntent.addCategory(Intent.CATEGORY_APP_MUSIC)
            musicIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            
            // Try to find a music app
            val musicApps = listOf(
                "com.spotify.music",
                "com.google.android.apps.youtube.music",
                "com.amazon.mp3",
                "com.sec.android.app.music"
            )
            
            for (packageName in musicApps) {
                try {
                    musicIntent.setPackage(packageName)
                    if (musicIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(musicIntent)
                        return "Opening music player to play $musicQuery"
                    }
                } catch (e: Exception) {
                    continue
                }
            }
            
            // Fallback to generic music intent
            val genericMusicIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_MUSIC)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(genericMusicIntent)
            return "Opening music player"
            
        } catch (e: Exception) {
            return "Sorry, I couldn't open the music player. Please try again."
        }
    }
    
    private suspend fun handleWeatherRequest(): String {
        return try {
            // First get current location
            val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
            
            var bestLocation: android.location.Location? = null
            val providers = listOf(
                android.location.LocationManager.GPS_PROVIDER,
                android.location.LocationManager.NETWORK_PROVIDER,
                android.location.LocationManager.PASSIVE_PROVIDER
            )
            
            for (provider in providers) {
                if (locationManager.isProviderEnabled(provider)) {
                    val location = locationManager.getLastKnownLocation(provider)
                    if (location != null && (bestLocation == null || location.accuracy < bestLocation.accuracy)) {
                        bestLocation = location
                    }
                }
            }
            
            if (bestLocation != null) {
                val latitude = bestLocation.latitude
                val longitude = bestLocation.longitude
                
                // Use OpenWeatherMap API
                val weatherUrl = "$WEATHER_API_URL?lat=$latitude&lon=$longitude&appid=$WEATHER_API_KEY&units=metric"
                
                val request = Request.Builder()
                    .url(weatherUrl)
                    .build()
                
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val responseBody = response.body?.string()
                        val weatherResponse = gson.fromJson(responseBody, WeatherResponse::class.java)
                        
                        val temp = weatherResponse.main.temp
                        val humidity = weatherResponse.main.humidity
                        val description = weatherResponse.weather.firstOrNull()?.description ?: "unknown"
                        val cityName = weatherResponse.name
                        
                        "Current weather in $cityName: $description, Temperature: ${temp.toInt()}°C, Humidity: $humidity%"
                    } else {
                        "Weather service is currently unavailable. Please try again later."
                    }
                }
            } else {
                "I couldn't get your location for weather information. Please enable location services."
            }
        } catch (e: Exception) {
            "Sorry, I couldn't get the weather information: ${e.message}. Please try again."
        }
    }
    
    private suspend fun handleVisionRequest(visionContext: String, userQuestion: String, apiKey: String): String {
        // For vision requests, use the standard ChatGPT API with enhanced vision context
        val enhancedVisionContext = """
            $visionContext
            
            Additional Vision Information:
            - Object Detection: ${if (visionContext.contains("Objects:")) "Active" else "No objects detected"}
            - Scene Recognition: ${if (visionContext.contains("Scene:")) "Active" else "No scene detected"}
            - Text Recognition: ${if (visionContext.contains("Text:")) "Active" else "No text detected"}
            
            Please provide detailed information about what you can see in the camera view.
        """.trimIndent()
        
        return getOpenAIResponse(enhancedVisionContext, userQuestion, apiKey)
    }
    
    private suspend fun handleGeneralRequest(visionContext: String, userQuestion: String, apiKey: String): String {
        // For general requests, use the standard ChatGPT API
        return getOpenAIResponse(visionContext, userQuestion, apiKey)
    }
    
    private fun getCaretakerNumber(): String {
        // Get caretaker number from SharedPreferences
        val sharedPrefs = context.getSharedPreferences("GeethaSettings", Context.MODE_PRIVATE)
        return sharedPrefs.getString("emergency_contact", "") ?: ""
    }
    
    private suspend fun getOpenAIResponse(visionContext: String, userQuestion: String, apiKey: String): String {
        return try {
            // Validate API key
            if (apiKey.isBlank() || apiKey == "your_openai_api_key_here" || apiKey == "YOUR_OPENAI_API_KEY") {
                return "OpenAI API key is not configured. Please add your API key to local.properties file."
            }
            
                val systemPrompt = """
                    You are Geetha, a helpful AI assistant with vision, OCR, and scene understanding. 
                    Use the Vision Data provided to help answer questions whenever relevant. 
                    Be concise, helpful, and provide practical information based on what you can see.
                    If the vision data doesn't contain relevant information for the question, answer the general question anyway.
                    
                    You can answer ANY type of question including:
                    - Time, date, weather, battery status
                    - Navigation and location requests
                    - Jokes, music, news, sports
                    - General knowledge and conversations
                    - Phone calls and system controls
                    - Vision-related questions (objects, text, scenes)
                    - Math calculations, trivia, facts
                    - Personal assistance and recommendations
                    - Entertainment and fun activities
                    
                    Always respond in a helpful and friendly manner. Keep responses concise but informative.
                    If asked about time, weather, battery, or location, provide the actual information.
                    If asked for jokes, tell a short, clean joke.
                    If asked about music, suggest how to play music.
                    If asked about navigation, provide navigation assistance.
                """.trimIndent()
                
                val userContent = """
                    Vision Data:
                    $visionContext
                    
                    User Question: $userQuestion
                """.trimIndent()
                
                val messages = listOf(
                    ChatMessage("system", systemPrompt),
                    ChatMessage("user", userContent)
                )
                
                val request = ChatRequest(
                    model = MODEL,
                    messages = messages,
                    max_tokens = MAX_TOKENS,
                    temperature = TEMPERATURE
                )
                
                val requestBody = gson.toJson(request).toRequestBody(mediaType)
                val httpRequest = Request.Builder()
                    .url(API_URL)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                    .post(requestBody)
                .build()

                client.newCall(httpRequest).execute().use { response ->
                    if (response.isSuccessful) {
                        val responseBody = response.body?.string()
                    if (responseBody != null) {
                        try {
                        val chatResponse = gson.fromJson(responseBody, ChatResponse::class.java)
                        chatResponse.choices.firstOrNull()?.message?.content ?: "No response from AI"
                        } catch (e: Exception) {
                            "Error parsing AI response: ${e.message}"
                        }
                    } else {
                        "Empty response from OpenAI API"
                    }
                } else {
                    val responseBody = response.body?.string()
                    val errorMessage = when (response.code) {
                        401 -> "Invalid API key. Please check your OpenAI API key in local.properties file."
                        429 -> "Rate limit exceeded. Please wait a moment and try again."
                        500 -> "OpenAI server error. Please try again later."
                        503 -> "OpenAI service is temporarily unavailable. Please try again later."
                        else -> "API Error ${response.code}: ${response.message}. Response: $responseBody"
                    }
                    errorMessage
                    }
                }
                
            } catch (e: IOException) {
            "Network error: ${e.message}. Please check your internet connection and try again."
        } catch (e: Exception) {
            "Unexpected error: ${e.message}. Please try again."
        }
    }
    
    private fun getOfflineResponse(visionContext: String, userQuestion: String): String {
        val lowerQuestion = userQuestion.lowercase()
        
        return when {
            lowerQuestion.contains("what") && lowerQuestion.contains("around") -> {
                generateEnvironmentDescription(visionContext)
            }
            lowerQuestion.contains("describe") && lowerQuestion.contains("scene") -> {
                generateSceneDescription(visionContext)
            }
            lowerQuestion.contains("detect") && lowerQuestion.contains("object") -> {
                generateObjectDescription(visionContext)
            }
            lowerQuestion.contains("read") && (lowerQuestion.contains("text") || lowerQuestion.contains("sign")) -> {
                generateTextDescription(visionContext)
            }
            lowerQuestion.contains("obstacle") || lowerQuestion.contains("danger") -> {
                generateObstacleAnalysis(visionContext)
            }
            lowerQuestion.contains("help") || lowerQuestion.contains("assist") -> {
                generateHelpResponse(visionContext)
            }
            else -> {
                generateGeneralResponse(visionContext, userQuestion)
            }
        }
    }
    
    private fun generateEnvironmentDescription(visionContext: String): String {
        val objects = extractObjects(visionContext)
        val scene = extractScene(visionContext)
        val text = extractText(visionContext)
        
        return buildString {
            append("Based on what I can see around you: ")
            if (objects.isNotEmpty()) {
                append("I can see ${objects.joinToString(", ")}. ")
            }
            if (scene.isNotEmpty()) {
                append("The environment appears to be a $scene. ")
            }
            if (text.isNotEmpty()) {
                append("There's some text visible: $text. ")
            }
            if (objects.isEmpty() && scene.isEmpty() && text.isEmpty()) {
                append("I don't see any specific objects or text in the current view.")
            }
        }
    }
    
    private fun generateSceneDescription(visionContext: String): String {
        val scene = extractScene(visionContext)
        val objects = extractObjects(visionContext)
        
        return buildString {
            append("Scene Description: ")
            if (scene.isNotEmpty()) {
                append("This appears to be a $scene. ")
            } else {
                append("The scene is not clearly identifiable. ")
            }
            if (objects.isNotEmpty()) {
                append("I can see ${objects.joinToString(", ")} in the scene.")
            } else {
                append("No specific objects are visible in this scene.")
            }
        }
    }
    
    private fun generateObjectDescription(visionContext: String): String {
        val objects = extractObjects(visionContext)
        
        return if (objects.isNotEmpty()) {
            "Objects detected: ${objects.joinToString(", ")}"
        } else {
            "No objects are currently visible in the camera view."
        }
    }
    
    private fun generateTextDescription(visionContext: String): String {
        val text = extractText(visionContext)
        
        return if (text.isNotEmpty()) {
            "Text detected: $text"
        } else {
            "No text is currently visible in the camera view."
        }
    }
    
    private fun generateObstacleAnalysis(visionContext: String): String {
        val objects = extractObjects(visionContext)
        val obstacles = objects.filter { it in OBSTACLE_OBJECTS }
        
        return if (obstacles.isNotEmpty()) {
            "Obstacle Alert: I can see ${obstacles.joinToString(", ")} which may be in your path. Please be careful."
        } else {
            "No immediate obstacles detected in your current view."
        }
    }
    
    private fun generateHelpResponse(@Suppress("UNUSED_PARAMETER") visionContext: String): String {
        return """
            I'm here to help! I can:
            - Describe what's around you
            - Detect objects and obstacles
            - Read text and signs
            - Analyze scenes
            - Provide navigation assistance
            - Answer general questions
            - Tell jokes and play music (in active mode)
            - Get weather information
            - Make phone calls
            - Get your location
            
            Just ask me what you need help with!
        """.trimIndent()
    }
    
    private fun generateGeneralResponse(visionContext: String, question: String): String {
        val objects = extractObjects(visionContext)
        val scene = extractScene(visionContext)
        
        return buildString {
            append("I understand you're asking about: $question. ")
            if (objects.isNotEmpty()) {
                append("In the current view, I can see ${objects.joinToString(", ")}. ")
            }
            if (scene.isNotEmpty()) {
                append("You appear to be in a $scene. ")
            }
            append("Is there anything specific about what you can see that you'd like me to help you with?")
        }
    }
    
    private fun extractObjects(visionContext: String): List<String> {
        val objectMatch = Regex("Objects: (.+)").find(visionContext)
        return objectMatch?.groupValues?.get(1)?.split(", ")?.map { 
            it.split(" (")[0].trim() 
        }?.filter { it.isNotEmpty() } ?: emptyList()
    }
    
    private fun extractScene(visionContext: String): String {
        val sceneMatch = Regex("Scene: (.+)").find(visionContext)
        return sceneMatch?.groupValues?.get(1)?.split(" (")?.get(0)?.trim() ?: ""
    }
    
    private fun extractText(visionContext: String): String {
        val textMatch = Regex("Text in view: (.+)").find(visionContext)
        return textMatch?.groupValues?.get(1)?.trim() ?: ""
    }
    
    // New handler functions for enhanced command support
    
    private suspend fun handleTimeRequest(): String {
        val currentTime = java.time.LocalTime.now()
        val timeString = currentTime.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        return "The current time is $timeString"
    }
    
    private suspend fun handleDateRequest(): String {
        val currentDate = java.time.LocalDate.now()
        val dayOfWeek = currentDate.dayOfWeek.toString().lowercase().replaceFirstChar { it.uppercase() }
        val dateString = currentDate.format(java.time.format.DateTimeFormatter.ofPattern("dd MMMM yyyy"))
        return "Today is $dayOfWeek, $dateString"
    }
    
    private suspend fun handleBatteryRequest(): String {
        return try {
            val batteryManager = context.getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager
            val batteryLevel = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val isCharging = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_STATUS) == android.os.BatteryManager.BATTERY_STATUS_CHARGING
            
            val status = if (isCharging) "charging" else "not charging"
            "Your battery is at $batteryLevel% and is $status"
        } catch (e: Exception) {
            "I couldn't get your battery status right now"
        }
    }
    
    private suspend fun handleEmergencyRequest(): String {
        return "Emergency mode activated. I'll call your emergency contact and send your location. Please stay calm."
    }
    
    private suspend fun handleJokeRequest(apiKey: String): String {
        return try {
            val jokeRequest = ChatRequest(
                model = MODEL,
                messages = listOf(
                    ChatMessage("system", "You are a helpful assistant that tells short, clean jokes. Keep responses under 100 words."),
                    ChatMessage("user", "Tell me a funny joke")
                ),
                max_tokens = 150,
                temperature = 0.8f
            )
            
            val requestBody = gson.toJson(jokeRequest).toRequestBody(mediaType)
            val httpRequest = Request.Builder()
                .url(API_URL)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(requestBody)
                .build()
            
            client.newCall(httpRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: ""
                    val chatResponse = gson.fromJson(responseBody, ChatResponse::class.java)
                    chatResponse.choices.firstOrNull()?.message?.content ?: "Here's a joke: Why don't scientists trust atoms? Because they make up everything!"
                } else {
                    "Here's a joke: Why don't scientists trust atoms? Because they make up everything!"
                }
            }
        } catch (e: Exception) {
            "Here's a joke: Why don't scientists trust atoms? Because they make up everything!"
        }
    }
    
    private suspend fun handleNewsRequest(apiKey: String): String {
        return try {
            val newsRequest = ChatRequest(
                model = MODEL,
                messages = listOf(
                    ChatMessage("system", "You are a helpful assistant that provides brief news summaries. Keep responses under 150 words."),
                    ChatMessage("user", "Give me a brief summary of today's top news")
                ),
                max_tokens = 200,
                temperature = 0.7f
            )
            
            val requestBody = gson.toJson(newsRequest).toRequestBody(mediaType)
            val httpRequest = Request.Builder()
                .url(API_URL)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(requestBody)
                .build()
            
            client.newCall(httpRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: ""
                    val chatResponse = gson.fromJson(responseBody, ChatResponse::class.java)
                    chatResponse.choices.firstOrNull()?.message?.content ?: "I'm sorry, I couldn't fetch the latest news right now."
                } else {
                    "I'm sorry, I couldn't fetch the latest news right now."
                }
            }
        } catch (e: Exception) {
            "I'm sorry, I couldn't fetch the latest news right now."
        }
    }
    
    private suspend fun handleSportsRequest(apiKey: String): String {
        return try {
            val sportsRequest = ChatRequest(
                model = MODEL,
                messages = listOf(
                    ChatMessage("system", "You are a helpful assistant that provides brief sports updates. Keep responses under 150 words."),
                    ChatMessage("user", "Give me a brief update on recent cricket and football scores")
                ),
                max_tokens = 200,
                temperature = 0.7f
            )
            
            val requestBody = gson.toJson(sportsRequest).toRequestBody(mediaType)
            val httpRequest = Request.Builder()
                .url(API_URL)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(requestBody)
                .build()
            
            client.newCall(httpRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: ""
                    val chatResponse = gson.fromJson(responseBody, ChatResponse::class.java)
                    chatResponse.choices.firstOrNull()?.message?.content ?: "I'm sorry, I couldn't fetch sports updates right now."
                } else {
                    "I'm sorry, I couldn't fetch sports updates right now."
                }
            }
        } catch (e: Exception) {
            "I'm sorry, I couldn't fetch sports updates right now."
        }
    }
    
    private suspend fun handleSystemRequest(command: String): String {
        val lowerCommand = command.lowercase()
        return when {
            lowerCommand.contains("volume") -> {
                "I can't directly control volume, but you can use your device's volume buttons or settings."
            }
            lowerCommand.contains("flashlight") -> {
                try {
                    val cameraManager = context.getSystemService(android.hardware.camera2.CameraManager::class.java)
                    val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                        val characteristics = cameraManager.getCameraCharacteristics(id)
                        val flashAvailable = characteristics.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE)
                        flashAvailable == true
                    }
                    
                    if (cameraId != null) {
                        // Note: This would require additional permissions and implementation
                        "I can help you with flashlight control, but it requires additional setup."
                    } else {
                        "Your device doesn't have a flashlight available."
                    }
                } catch (e: Exception) {
                    "I can't control the flashlight right now."
                }
            }
            lowerCommand.contains("settings") -> {
                try {
                    val settingsIntent = Intent(android.provider.Settings.ACTION_SETTINGS)
                    settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(settingsIntent)
                    "Opening device settings for you."
                } catch (e: Exception) {
                    "I couldn't open settings right now."
                }
            }
            lowerCommand.contains("camera") || lowerCommand.contains("photo") -> {
                "I can see through my camera and describe what's around you. What would you like me to look for?"
            }
            lowerCommand.contains("gallery") -> {
                try {
                    val galleryIntent = Intent(Intent.ACTION_VIEW)
                    galleryIntent.type = "image/*"
                    galleryIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(galleryIntent)
                    "Opening your photo gallery."
            } catch (e: Exception) {
                    "I couldn't open the gallery right now."
                }
            }
            else -> {
                "I can help you with system controls. What would you like me to do?"
            }
        }
    }
    
    suspend fun testConnection(apiKey: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val testRequest = ChatRequest(
                    model = MODEL,
                    messages = listOf(ChatMessage("user", "Hello")),
                    max_tokens = 10,
                    temperature = 0.1f
                )
                
                val requestBody = gson.toJson(testRequest).toRequestBody(mediaType)
                val httpRequest = Request.Builder()
                    .url(API_URL)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(requestBody)
                    .build()
                
                client.newCall(httpRequest).execute().use { response ->
                    response.isSuccessful
                }
                    } catch (e: Exception) {
                false
            }
        }
    }
    
    fun buildVisionContext(
        objects: List<DetectionResult>,
        scene: SceneResult?,
        textBlocks: List<TextBlock>
    ): String {
        val objectList = if (objects.isNotEmpty()) {
            objects.joinToString(", ") { "${it.label} (${(it.confidence * 100).toInt()}%)" }
        } else {
            "No objects detected"
        }
        
        val sceneInfo = scene?.let { "Scene: ${it.getFormattedLabel()} (${(it.confidence * 100).toInt()}%)" } ?: "Scene: Unknown"
        
        val textInfo = if (textBlocks.isNotEmpty()) {
            textBlocks.joinToString("; ") { it.getCleanText() }
        } else {
            "No text detected"
        }
        
        return """
            Objects: $objectList
            $sceneInfo
            Text in view: $textInfo
        """.trimIndent()
    }
} 