package com.geetha.geetha.services

import android.content.Context
import android.location.Location
import android.util.Log
import com.geetha.geetha.BuildConfig
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Location Service - Fused location provider + reverse geocoding
 */
class LocationService(private val context: Context) {
    companion object {
        private const val TAG = "LocationService"
    }
    
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
    
    /**
     * Get last known location or current location
     */
    suspend fun getLastKnownLocation(): String {
        return withContext(Dispatchers.IO) {
            try {
                val location = withTimeout(5000) {
                    getCurrentLocation()
                }
                
                // Try reverse geocoding
                try {
                    val address = reverseGeocode(location.latitude, location.longitude)
                    if (address.isNotBlank() && !address.startsWith("Coordinates:")) {
                        return@withContext address
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Reverse geocoding failed: ${e.message}")
                }
                
                // Fallback to lat/lon
                "${location.latitude}, ${location.longitude}"
            } catch (e: Exception) {
                Log.e(TAG, "Location error: ${e.message}", e)
                "Location unavailable"
            }
        }
    }
    
    /**
     * Reverse geocode coordinates to human-readable address
     * Tries Android Geocoder first, then Nominatim fallback
     */
    suspend fun reverseGeocode(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        // Cache for 60 seconds
        val cacheKey = "${lat.toInt()},${lon.toInt()}"
        val cached = addressCache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.second < 60000) {
            Log.d(TAG, "Using cached address")
            return@withContext cached.first
        }
        
        // Try Android Geocoder first (preferred - works offline)
        try {
            val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
            if (android.location.Geocoder.isPresent()) {
                val addresses = geocoder.getFromLocation(lat, lon, 1)
                if (addresses != null && addresses.isNotEmpty()) {
                    val address = addresses[0]
                    // Build detailed address: "City, Street, Area"
                    val addressParts = mutableListOf<String>()
                    
                    // Add street address if available
                    address.getAddressLine(0)?.let { addressParts.add(it) }
                    
                    // Add locality (city) if not already in address line
                    address.locality?.let { 
                        if (!addressParts.any { part -> part.contains(it, ignoreCase = true) }) {
                            addressParts.add(it)
                        }
                    }
                    
                    // Add sub-locality (area/neighborhood) if available
                    address.subLocality?.let { 
                        if (!addressParts.any { part -> part.contains(it, ignoreCase = true) }) {
                            addressParts.add(it)
                        }
                    }
                    
                    // Add admin area (state) if available
                    address.adminArea?.let { 
                        if (!addressParts.any { part -> part.contains(it, ignoreCase = true) }) {
                            addressParts.add(it)
                        }
                    }
                    
                    // Build final address string
                    val addressLine = if (addressParts.isNotEmpty()) {
                        addressParts.joinToString(", ")
                    } else {
                        address.getAddressLine(0) ?: "${address.locality ?: ""}, ${address.countryName ?: ""}".trim(',', ' ')
                    }
                    
                    addressCache[cacheKey] = Pair(addressLine, System.currentTimeMillis())
                    Log.d(TAG, "✅ Geocoder success: $addressLine")
                    return@withContext addressLine
                }
            } else {
                Log.w(TAG, "Android Geocoder not available on this device")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Android Geocoder failed: ${e.message}", e)
        }
        
        // Fallback to Nominatim
        try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon"
            val request = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "GeethaApp/1.0 (geetha@example.com)")
                .get()
                .build()
            
            val response = httpClient.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string() ?: throw Exception("Empty Nominatim response")
                val json = org.json.JSONObject(body)
                val displayName = json.optString("display_name", "")
                if (displayName.isNotBlank()) {
                    addressCache[cacheKey] = Pair(displayName, System.currentTimeMillis())
                    Log.d(TAG, "Nominatim success: $displayName")
                    return@withContext displayName
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Nominatim failed: ${e.message}")
        }
        
        // Final fallback
        val fallback = "Coordinates: $lat, $lon"
        addressCache[cacheKey] = Pair(fallback, System.currentTimeMillis())
        fallback
    }
    
    private val addressCache = mutableMapOf<String, Pair<String, Long>>()
    
    /**
     * Get current location (public API)
     */
    suspend fun getCurrentLocation(): Location = suspendCancellableCoroutine { cont ->
        try {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                CancellationTokenSource().token
            ).addOnSuccessListener { location ->
                if (location != null) {
                    cont.resume(location)
                } else {
                    // Fallback to last known location
                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLocation ->
                        if (lastLocation != null) {
                            cont.resume(lastLocation)
                        } else {
                            cont.resumeWithException(Exception("No location available"))
                        }
                    }
                }
            }.addOnFailureListener { e ->
                cont.resumeWithException(e)
            }
        } catch (e: Exception) {
            cont.resumeWithException(e)
        }
    }
    
    /**
     * Reverse geocode with Google API (legacy, kept for backward compatibility)
     */
    private suspend fun reverseGeocodeGoogle(lat: Double, lon: Double, apiKey: String): String {
        val url = "https://maps.googleapis.com/maps/api/geocode/json?latlng=$lat,$lon&key=$apiKey"
        val request = Request.Builder().url(url).get().build()
        
        val response = httpClient.newCall(request).execute()
        if (!response.isSuccessful) {
            throw Exception("Geocoding failed: ${response.code}")
        }
        
        val body = response.body?.string() ?: throw Exception("Empty geocoding response")
        val json = org.json.JSONObject(body)
        val results = json.getJSONArray("results")
        
        if (results.length() > 0) {
            val firstResult = results.getJSONObject(0)
            return firstResult.getString("formatted_address")
        }
        
        throw Exception("No address found")
    }
}

