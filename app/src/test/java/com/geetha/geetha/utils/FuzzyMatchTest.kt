package com.geetha.geetha.utils

import org.junit.Assert.*
import org.junit.Test

class FuzzyMatchTest {

    @Test
    fun `test exact match`() {
        val distance = FuzzyMatch.calculateLevenshteinDistance("hello", "hello")
        assertEquals(0, distance)
    }

    @Test
    fun `test single character difference`() {
        val distance = FuzzyMatch.calculateLevenshteinDistance("hello", "hallo")
        assertEquals(1, distance)
    }

    @Test
    fun `test multiple character difference`() {
        val distance = FuzzyMatch.calculateLevenshteinDistance("kitten", "sitting")
        assertEquals(3, distance)
    }

    @Test
    fun `test fuzzy match finds best candidate`() {
        val candidates = listOf("John Smith", "Jane Doe", "Johnny Appleseed", "Bob Johnson")
        val matches = FuzzyMatch.fuzzyMatch("John", candidates)
        
        assertTrue(matches.isNotEmpty())
        // "John Smith" should be the best match
        assertTrue(matches[0].first.contains("John"))
        assertTrue(matches[0].second > 0.5) // Good confidence
    }

    @Test
    fun `test fuzzy match with empty query`() {
        val candidates = listOf("John", "Jane")
        val matches = FuzzyMatch.fuzzyMatch("", candidates)
        
        // Should handle empty query gracefully
        assertNotNull(matches)
    }

    @Test
    fun `test fuzzy match with no candidates`() {
        val matches = FuzzyMatch.fuzzyMatch("John", emptyList())
        assertTrue(matches.isEmpty())
    }
}

