package com.geetha.geetha.services

import android.content.Context
import android.provider.ContactsContract
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Contact Service with fuzzy matching
 */
data class ContactMatch(
    val name: String,
    val phoneNumber: String,
    val confidence: Float
)

class ContactService(private val context: Context) {
    companion object {
        private const val TAG = "ContactService"
    }
    
    private var contactsCache: List<ContactMatch>? = null
    
    /**
     * Read all contacts
     */
    suspend fun readContacts(): List<ContactMatch> = withContext(Dispatchers.IO) {
        if (contactsCache != null) {
            return@withContext contactsCache!!
        }
        
        val contacts = mutableListOf<ContactMatch>()
        
        try {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )
            
            cursor?.use {
                val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                
                while (it.moveToNext()) {
                    val name = it.getString(nameIndex) ?: continue
                    val number = it.getString(numberIndex) ?: continue
                    contacts.add(ContactMatch(name, number, 1.0f))
                }
            }
            
            Log.d(TAG, "Loaded ${contacts.size} contacts")
            contactsCache = contacts
            contacts
        } catch (e: Exception) {
            Log.e(TAG, "Error reading contacts: ${e.message}", e)
            emptyList()
        }
    }
    
    /**
     * Fuzzy match contact name using Levenshtein distance
     */
    suspend fun fuzzyMatchName(spokenName: String): List<ContactMatch> = withContext(Dispatchers.Default) {
        val contacts = readContacts()
        if (contacts.isEmpty()) {
            return@withContext emptyList()
        }
        
        val spokenLower = spokenName.lowercase().trim()
        
        // Calculate similarity scores
        val matches = contacts.map { contact ->
            val nameLower = contact.name.lowercase()
            val similarity = calculateSimilarity(spokenLower, nameLower)
            contact.copy(confidence = similarity)
        }.filter { it.confidence > 0.3f } // Minimum 30% similarity
         .sortedByDescending { it.confidence }
         .take(5) // Top 5 matches
        
        Log.d(TAG, "Fuzzy match '$spokenName': ${matches.size} matches")
        matches
    }
    
    /**
     * Calculate similarity using Levenshtein distance
     */
    private fun calculateSimilarity(s1: String, s2: String): Float {
        val distance = levenshteinDistance(s1, s2)
        val maxLen = maxOf(s1.length, s2.length)
        if (maxLen == 0) return 1.0f
        return 1.0f - (distance.toFloat() / maxLen)
    }
    
    /**
     * Levenshtein distance algorithm
     */
    private fun levenshteinDistance(s1: String, s2: String): Int {
        val m = s1.length
        val n = s2.length
        val dp = Array(m + 1) { IntArray(n + 1) }
        
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        
        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,      // deletion
                    dp[i][j - 1] + 1,      // insertion
                    dp[i - 1][j - 1] + cost // substitution
                )
            }
        }
        
        return dp[m][n]
    }
    
    /**
     * Clear cache (call when contacts change)
     */
    fun clearCache() {
        contactsCache = null
    }
}

