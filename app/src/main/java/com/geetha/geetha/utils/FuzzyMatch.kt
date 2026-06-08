package com.geetha.geetha.utils

/**
 * Fuzzy matching utilities using Levenshtein distance and metaphone
 */
object FuzzyMatch {
    
    /**
     * Calculate Levenshtein distance between two strings
     */
    fun levenshteinDistance(s1: String, s2: String): Int {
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
     * Calculate similarity score (0.0 to 1.0)
     */
    fun similarity(s1: String, s2: String): Float {
        val distance = levenshteinDistance(s1.lowercase(), s2.lowercase())
        val maxLen = maxOf(s1.length, s2.length)
        if (maxLen == 0) return 1.0f
        return 1.0f - (distance.toFloat() / maxLen)
    }
    
    /**
     * Simple metaphone-like phonetic matching
     */
    fun phoneticSimilarity(s1: String, s2: String): Float {
        val p1 = simpleMetaphone(s1)
        val p2 = simpleMetaphone(s2)
        return if (p1 == p2) 0.8f else 0.0f
    }
    
    /**
     * Simple metaphone implementation
     */
    private fun simpleMetaphone(word: String): String {
        var result = word.lowercase()
        
        // Remove vowels except first letter
        if (result.length > 1) {
            result = result[0] + result.substring(1).replace(Regex("[aeiou]"), "")
        }
        
        // Common phonetic substitutions
        result = result.replace("ph", "f")
        result = result.replace("ck", "k")
        result = result.replace("ch", "c")
        result = result.replace("sh", "s")
        result = result.replace("th", "t")
        
        return result.take(4) // Limit length
    }
    
    /**
     * Find best match from list
     */
    fun findBestMatch(query: String, candidates: List<String>, threshold: Float = 0.5f): String? {
        val scores = candidates.map { candidate ->
            val sim = similarity(query, candidate)
            val phSim = phoneticSimilarity(query, candidate)
            candidate to maxOf(sim, phSim * 0.8f) // Weight phonetic less
        }
        
        val best = scores.maxByOrNull { it.second }
        return if (best != null && best.second >= threshold) best.first else null
    }
}

