package com.geetha.geetha.geo

import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.util.Log
import com.geetha.geetha.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Geocoding and Navigation manager
 * Uses Google Geocoding API if key available, else Android Geocoder
 */
class GeoNavManager(private val context: Context) {
    companion object {
        private const val TAG = "GeoNavManager"
        private const val GOOGLE_GEOCODE_URL = "https://maps.googleapis.com/maps/api/geocode/json"
    }
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    
    data class LatLng(val lat: Double, val lng: Double, val address: String)
    
    /**
     * Geocode address to coordinates
     * @return LatLng or null if geocoding failed
     */
    suspend fun geocodeAddress(address: String): LatLng? {
        return withContext(Dispatchers.IO) {
            // Try Google Geocoding API first if key available
            val apiKey = BuildConfig.GOOGLE_GEOCODE_KEY
            if (apiKey.isNotBlank()) {
                try {
                    val result = geocodeWithGoogleAPI(address, apiKey)
                    if (result != null) return@withContext result
                } catch (e: Exception) {
                    Log.w(TAG, "Google Geocoding failed, trying Android Geocoder: ${e.message}")
                }
            }
            
            // Fallback to Android Geocoder
            try {
                geocodeWithAndroidGeocoder(address)
            } catch (e: Exception) {
                Log.e(TAG, "Geocoding failed", e)
                null
            }
        }
    }
    
    /**
     * Geocode using Google Geocoding API
     */
    private suspend fun geocodeWithGoogleAPI(address: String, apiKey: String): LatLng? {
        val url = "$GOOGLE_GEOCODE_URL?address=${Uri.encode(address)}&key=$apiKey"
        val request = Request.Builder().url(url).build()
        val response = client.newCall(request).execute()
        
        if (!response.isSuccessful) {
            Log.e(TAG, "Google Geocoding API error: ${response.code}")
            return null
        }
        
        val json = JSONObject(response.body?.string() ?: "")
        val results = json.getJSONArray("results")
        
        if (results.length() == 0) {
            return null
        }
        
        val firstResult = results.getJSONObject(0)
        val location = firstResult.getJSONObject("geometry").getJSONObject("location")
        val formattedAddress = firstResult.getString("formatted_address")
        
        return LatLng(
            lat = location.getDouble("lat"),
            lng = location.getDouble("lng"),
            address = formattedAddress
        )
    }
    
    /**
     * Geocode using Android Geocoder (blocking, on-device)
     */
    private fun geocodeWithAndroidGeocoder(address: String): LatLng? {
        if (!Geocoder.isPresent()) {
            Log.w(TAG, "Geocoder not available on this device")
            return null
        }
        
        val geocoder = Geocoder(context, Locale.getDefault())
        val addresses = geocoder.getFromLocationName(address, 1)
        
        if (addresses.isNullOrEmpty()) {
            return null
        }
        
        val addr = addresses[0]
        return LatLng(
            lat = addr.latitude,
            lng = addr.longitude,
            address = addr.getAddressLine(0) ?: address
        )
    }
    
    /**
     * Open Google Maps navigation to coordinates
     */
    fun navigateTo(lat: Double, lon: Double, label: String = "") {
        try {
            // Try Google Maps navigation first
            val navUri = if (label.isNotBlank()) {
                Uri.parse("google.navigation:q=$lat,$lon&q=$label")
            } else {
                Uri.parse("google.navigation:q=$lat,$lon")
            }
            
            val intent = Intent(Intent.ACTION_VIEW, navUri)
            intent.setPackage("com.google.android.apps.maps")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.d(TAG, "Opened Google Maps navigation to $lat,$lon")
            } else {
                // Fallback: generic geo URI
                val geoUri = if (label.isNotBlank()) {
                    Uri.parse("geo:$lat,$lon?q=$label")
                } else {
                    Uri.parse("geo:$lat,$lon")
                }
                val fallbackIntent = Intent(Intent.ACTION_VIEW, geoUri)
                fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallbackIntent)
                Log.d(TAG, "Opened generic navigation to $lat,$lon")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error opening navigation", e)
        }
    }
    
    /**
     * Navigate to address (geocodes first, then navigates)
     */
    suspend fun navigateToAddress(address: String) {
        val latLng = geocodeAddress(address)
        if (latLng != null) {
            navigateTo(latLng.lat, latLng.lng, latLng.address)
        } else {
            Log.w(TAG, "Could not geocode address: $address")
        }
    }
}

