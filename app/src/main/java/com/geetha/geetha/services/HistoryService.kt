package com.geetha.geetha.services

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import com.geetha.geetha.models.VisionSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * History Service - Store and playback snapshots
 */
data class HistorySnapshot(
    val id: String,
    val timestamp: Long,
    val query: String,
    val answer: String,
    val imagePath: String?,
    val visionSummary: VisionSummary?,
    val location: String?
)

class HistoryService(
    private val context: Context,
    private val tts: TextToSpeech
) {
    companion object {
        private const val TAG = "HistoryService"
        private const val HISTORY_FILE = "geetha_history.json"
        private const val MAX_HISTORY_ITEMS = 100
    }
    
    private val historyDir = File(context.getExternalFilesDir(null), "geetha_history")
    private val historyFile = File(historyDir, HISTORY_FILE)
    
    init {
        if (!historyDir.exists()) {
            historyDir.mkdirs()
        }
    }
    
    /**
     * Save snapshot to history
     */
    suspend fun saveSnapshot(
        query: String,
        answer: String,
        imagePath: String?,
        visionSummary: VisionSummary?,
        location: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            val snapshot = HistorySnapshot(
                id = generateId(),
                timestamp = System.currentTimeMillis(),
                query = query,
                answer = answer,
                imagePath = imagePath,
                visionSummary = visionSummary,
                location = location
            )
            
            val history = loadHistory().toMutableList()
            history.add(0, snapshot) // Add to beginning
            
            // Keep only last MAX_HISTORY_ITEMS
            if (history.size > MAX_HISTORY_ITEMS) {
                history.subList(MAX_HISTORY_ITEMS, history.size).forEach { old ->
                    old.imagePath?.let { File(it).delete() }
                }
                history.removeAll(history.subList(MAX_HISTORY_ITEMS, history.size))
            }
            
            saveHistory(history)
            Log.d(TAG, "Snapshot saved: ${snapshot.id}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving snapshot: ${e.message}", e)
        }
    }
    
    /**
     * Playback history item by index
     */
    suspend fun playback(index: Int) = withContext(Dispatchers.Main) {
        try {
            val history = loadHistory()
            if (index < 0 || index >= history.size) {
                tts.speak("History item not found", TextToSpeech.QUEUE_FLUSH, null)
                return@withContext
            }
            
            val snapshot = history[index]
            val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
            val dateStr = dateFormat.format(Date(snapshot.timestamp))
            
            val playbackText = "On $dateStr, you asked: ${snapshot.query}. I answered: ${snapshot.answer}"
            tts.speak(playbackText, TextToSpeech.QUEUE_FLUSH, null)
        } catch (e: Exception) {
            Log.e(TAG, "Error playing back: ${e.message}", e)
            tts.speak("Could not play history", TextToSpeech.QUEUE_FLUSH, null)
        }
    }
    
    /**
     * Get all history
     */
    suspend fun getAllHistory(): List<HistorySnapshot> = withContext(Dispatchers.IO) {
        loadHistory()
    }
    
    /**
     * Clear all history
     */
    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        try {
            val history = loadHistory()
            history.forEach { snapshot ->
                snapshot.imagePath?.let { File(it).delete() }
            }
            historyFile.delete()
            Log.d(TAG, "History cleared")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing history: ${e.message}", e)
        }
    }
    
    /**
     * Load history from file
     */
    private fun loadHistory(): List<HistorySnapshot> {
        if (!historyFile.exists()) {
            return emptyList()
        }
        
        return try {
            val json = historyFile.readText()
            val jsonArray = JSONArray(json)
            (0 until jsonArray.length()).map { i ->
                val obj = jsonArray.getJSONObject(i)
                HistorySnapshot(
                    id = obj.getString("id"),
                    timestamp = obj.getLong("timestamp"),
                    query = obj.getString("query"),
                    answer = obj.getString("answer"),
                    imagePath = obj.optString("imagePath").takeIf { it.isNotBlank() },
                    visionSummary = null, // Would need to serialize/deserialize VisionSummary
                    location = obj.optString("location").takeIf { it.isNotBlank() }
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading history: ${e.message}", e)
            emptyList()
        }
    }
    
    /**
     * Save history to file
     */
    private fun saveHistory(history: List<HistorySnapshot>) {
        try {
            val jsonArray = JSONArray()
            history.forEach { snapshot ->
                val obj = JSONObject().apply {
                    put("id", snapshot.id)
                    put("timestamp", snapshot.timestamp)
                    put("query", snapshot.query)
                    put("answer", snapshot.answer)
                    put("imagePath", snapshot.imagePath ?: "")
                    put("location", snapshot.location ?: "")
                }
                jsonArray.put(obj)
            }
            historyFile.writeText(jsonArray.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Error saving history: ${e.message}", e)
        }
    }
    
    private fun generateId(): String {
        return "${System.currentTimeMillis()}-${(0..999).random()}"
    }
}

