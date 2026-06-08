package com.geetha.geetha.weather

import android.content.Context
import android.util.Log
import com.geetha.geetha.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Weather client using OpenWeatherMap API
 */
class WeatherClient(private val context: Context) {
    companion object {
        private const val TAG = "WeatherClient"
        private const val BASE_URL = "https://api.openweathermap.org/data/2.5/weather"
    }
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    
    data class WeatherSummary(
        val temperature: Double,
        val description: String,
        val humidity: Int,
        val windSpeed: Double,
        val location: String
    )
    
    /**
     * Get current weather for given coordinates
     */
    suspend fun getCurrentWeather(lat: Double, lon: Double): WeatherSummary? {
        return withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.OPENWEATHER_KEY
            
            if (apiKey.isBlank()) {
                Log.w(TAG, "OpenWeatherMap API key not configured")
                return@withContext null
            }
            
            try {
                val url = "$BASE_URL?lat=$lat&lon=$lon&appid=$apiKey&units=metric"
                val request = Request.Builder().url(url).build()
                val response = client.newCall(request).execute()
                
                if (!response.isSuccessful) {
                    Log.e(TAG, "Weather API error: ${response.code}")
                    return@withContext null
                }
                
                val json = JSONObject(response.body?.string() ?: "")
                val main = json.getJSONObject("main")
                val weather = json.getJSONArray("weather").getJSONObject(0)
                val wind = json.optJSONObject("wind")
                val name = json.optString("name", "Unknown")
                
                WeatherSummary(
                    temperature = main.getDouble("temp"),
                    description = weather.getString("description"),
                    humidity = main.getInt("humidity"),
                    windSpeed = wind?.optDouble("speed") ?: 0.0,
                    location = name
                )
            } catch (e: Exception) {
                Log.e(TAG, "Weather fetch error", e)
                null
            }
        }
    }
    
    /**
     * Format weather summary for speech
     */
    fun formatForSpeak(summary: WeatherSummary, lang: String = "en"): String {
        val temp = summary.temperature.toInt()
        val desc = summary.description.capitalize()
        val location = summary.location
        
        return when (lang.lowercase()) {
            "te", "hi", "kn", "ta", "ml" -> {
                "$location లో ఉష్ణోగ్రత $temp డిగ్రీల సెల్సియస్. $desc. తేమ $summary.humidity శాతం."
            }
            else -> {
                "In $location, it's $temp degrees Celsius. $desc. Humidity is ${summary.humidity} percent."
            }
        }
    }
}

