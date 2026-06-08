package com.geetha.geetha

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import com.google.gson.Gson
import java.io.IOException
import java.util.concurrent.TimeUnit

class EnhancedChatGPTHelper(private val context: Context) {
    
    companion object {
        private const val API_URL = "https://api.openai.com/v1/chat/completions"
        // gpt-4o-mini supports vision-style reasoning over textual scene context
        private const val MODEL = "gpt-4o-mini"
        private const val MAX_TOKENS = 500
        private const val TEMPERATURE = 0.7
        private const val MAX_RETRIES = 3
        private const val RETRY_DELAY_MS = 1000L
        private const val TIMEOUT_SECONDS = 30L
    }
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    
    private val gson = Gson()
    private val mediaType = "application/json; charset=utf-8".toMediaType()
    
    data class ChatMessage(
        val role: String,
        val content: String
    )
    
    data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val max_tokens: Int,
        val temperature: Double
    )
    
    data class ChatResponse(
        val choices: List<Choice>
    )
    
    data class Choice(
        val message: ChatMessage
    )
    
    suspend fun getResponse(
        visionContext: String, 
        userQuestion: String, 
        apiKey: String, 
        useOnline: Boolean
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                // Check internet connectivity first
                if (!isInternetAvailable()) {
                    return@withContext getOfflineResponse(visionContext, userQuestion)
                }
                
                // Validate API key
                if (apiKey.isBlank() || apiKey == "your_openai_api_key_here" || apiKey == "YOUR_OPENAI_API_KEY") {
                    return@withContext "OpenAI API key is not configured. Please add your API key in Settings or local.properties. Get a key from https://platform.openai.com/api-keys"
                }
                
                // Try online response with retries
                if (useOnline) {
                    getOnlineResponseWithRetry(visionContext, userQuestion, apiKey)
                } else {
                    getOfflineResponse(visionContext, userQuestion)
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                // Fallback to offline response
                getOfflineResponse(visionContext, userQuestion)
            }
        }
    }
    
    private suspend fun getOnlineResponseWithRetry(
        visionContext: String, 
        userQuestion: String, 
        apiKey: String
    ): String {
        var lastException: Exception? = null
        
        for (attempt in 1..MAX_RETRIES) {
            try {
                return getOpenAIResponse(visionContext, userQuestion, apiKey)
            } catch (e: Exception) {
                lastException = e
                if (attempt < MAX_RETRIES) {
                    delay(RETRY_DELAY_MS * attempt) // Exponential backoff
                }
            }
        }
        
        // If all retries failed, return offline response
        return getOfflineResponse(visionContext, userQuestion)
    }
    
    private suspend fun getOpenAIResponse(visionContext: String, userQuestion: String, apiKey: String): String {
        val systemPrompt = """
            You are Geetha, a helpful AI assistant with vision, OCR, distance cues, and scene understanding.
            Use the Vision Data provided to answer questions, including any distances.
            If vision data lacks what is needed, still answer the general question.
            Support navigation, location, objects, text, people, obstacles, and concise safety guidance.
            Always respond in the user's preferred language when indicated.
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

        return client.newCall(httpRequest).execute().use { response ->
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
                throw IOException(errorMessage)
            }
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
            lowerQuestion.contains("time") -> {
                "The current time is ${java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))}"
            }
            lowerQuestion.contains("date") -> {
                "Today's date is ${java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy"))}"
            }
            lowerQuestion.contains("weather") -> {
                "I cannot provide weather information without internet connection. Please check your weather app or enable internet for real-time weather data."
            }
            lowerQuestion.contains("joke") -> {
                "Here's a joke: Why don't scientists trust atoms? Because they make up everything!"
            }
            lowerQuestion.contains("battery") -> {
                "I cannot check battery status without system permissions. Please check your device's battery settings."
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
        val obstacles = objects.filter { 
            it.lowercase() in listOf("chair", "table", "wall", "door", "stairs", "hole", "step")
        }
        
        return if (obstacles.isNotEmpty()) {
            "Potential obstacles detected: ${obstacles.joinToString(", ")}. Please be careful."
        } else {
            "No obvious obstacles detected in the current view."
        }
    }
    
    private fun generateHelpResponse(visionContext: String): String {
        return "I'm here to help! I can detect objects, read text, describe scenes, and answer questions. " +
               "In passive mode, I'll automatically tell you what I see. " +
               "In active mode, you can ask me anything. " +
               "Try asking me to describe what's around you, detect objects, or read text."
    }
    
    private fun generateGeneralResponse(visionContext: String, userQuestion: String): String {
        return "I understand you're asking about '$userQuestion'. " +
               "I can see: ${extractObjects(visionContext).joinToString(", ")}. " +
               "For more detailed responses, please enable internet connection to use the full AI service."
    }
    
    private fun extractObjects(visionContext: String): List<String> {
        val objectMatch = Regex("Objects: (.+)").find(visionContext)
        return objectMatch?.groupValues?.get(1)?.split(", ") ?: emptyList()
    }
    
    private fun extractScene(visionContext: String): String {
        val sceneMatch = Regex("Scene: (.+)").find(visionContext)
        return sceneMatch?.groupValues?.get(1) ?: ""
    }
    
    private fun extractText(visionContext: String): String {
        val textMatch = Regex("Text: (.+)").find(visionContext)
        return textMatch?.groupValues?.get(1) ?: ""
    }
    
    private fun isInternetAvailable(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
        
        return activeNetwork.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
               activeNetwork.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    
    fun buildVisionContext(
        detectionResults: List<DetectionResult>,
        sceneResult: SceneResult?,
        textBlocks: List<TextBlock>
    ): String {
        return buildString {
            if (detectionResults.isNotEmpty()) {
                val objects = detectionResults.joinToString(", ") { result ->
                    val distance = result.distanceMeters?.let { d -> " (~${"%.1f".format(d)}m)" } ?: ""
                    "${result.label}$distance"
                }
                append("Objects: $objects\n")
            }
            if (sceneResult != null) {
                append("Scene: ${sceneResult.getFormattedLabel()}\n")
            }
            if (textBlocks.isNotEmpty()) {
                val texts = textBlocks.joinToString("; ") { it.getCleanText() }
                append("Text: $texts\n")
            }
        }
    }
}
