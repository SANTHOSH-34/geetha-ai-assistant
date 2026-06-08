package com.geetha.geetha.services

import android.util.Log
import com.geetha.geetha.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Weather Service - OpenWeather API integration
 */
class WeatherService {
    companion object {
        private const val TAG = "WeatherService"
        private const val OPENWEATHER_URL = "https://api.openweathermap.org/data/2.5/weather"
    }
    
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
    
    /**
     * Get weather summary for location
     */
    suspend fun getWeatherSummary(location: String, lang: String): com.geetha.geetha.models.ResponseResult {
        return withContext(Dispatchers.IO) {
            try {
                val apiKey = BuildConfig.OPENWEATHER_KEY
                if (apiKey.isBlank() || apiKey == "your_openweather_key_here") {
                    return@withContext com.geetha.geetha.models.ResponseResult(
                        "Weather service not configured. Please add OPENWEATHER_KEY to local.properties",
                        lang,
                        success = false
                    )
                }
                
                // Parse location (could be lat,lon or address)
                val (lat, lon) = parseLocation(location)
                
                val url = "$OPENWEATHER_URL?lat=$lat&lon=$lon&appid=$apiKey&units=metric&lang=$lang"
                val request = Request.Builder().url(url).get().build()
                
                val response = withTimeout(10000) {
                    httpClient.newCall(request).execute()
                }
                
                if (!response.isSuccessful) {
                    throw Exception("Weather API error: ${response.code}")
                }
                
                val body = response.body?.string() ?: throw Exception("Empty weather response")
                val json = org.json.JSONObject(body)
                
                val main = json.getJSONObject("main")
                val temp = main.getDouble("temp")
                val weatherArray = json.getJSONArray("weather")
                val description = weatherArray.getJSONObject(0).getString("description")
                val city = json.getString("name")
                
                // Format: "You are at [city], weather [description] [temp] degrees Celsius"
                // Example: "You are at Karimnagar, weather sunny 30 degrees Celsius"
                val summary = "You are at $city, weather $description ${temp.toInt()} degrees Celsius"
                
                Log.d(TAG, "✅ Weather summary: $summary")
                com.geetha.geetha.models.ResponseResult(summary, lang)
            } catch (e: Exception) {
                Log.e(TAG, "Weather error: ${e.message}", e)
                com.geetha.geetha.models.ResponseResult(
                    "Could not get weather: ${e.message}",
                    lang,
                    success = false
                )
            }
        }
    }
    
    /**
     * Parse location string to lat/lon
     * Expects format: "lat,lon" or "lat, lon"
     * Throws exception if cannot parse (no default fallback to avoid wrong location)
     */
    private fun parseLocation(location: String): Pair<Double, Double> {
        // Try parsing as "lat, lon" or "lat,lon"
        if (location.contains(",")) {
            val parts = location.split(",").map { it.trim().toDoubleOrNull() }
            if (parts.size == 2 && parts[0] != null && parts[1] != null) {
                return Pair(parts[0]!!, parts[1]!!)
            }
        }
        
        // If cannot parse, throw exception - don't default to wrong location
        throw IllegalArgumentException("Cannot parse location string: '$location'. Expected format: 'lat,lon'")
    }
}

