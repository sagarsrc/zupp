package com.zupp.gestures

import com.zupp.gestures.data.fuzzyMatchScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyMatchTest {
    @Test
    fun emptyQueryMatchesEverythingWithBestScore() {
        assertEquals(0, fuzzyMatchScore("", "WhatsApp"))
        assertEquals(0, fuzzyMatchScore("   ", "WhatsApp"))
    }

    @Test
    fun exactPrefixBeatsSubstring() {
        val prefix = fuzzyMatchScore("what", "WhatsApp")
        val substring = fuzzyMatchScore("sap", "WhatsApp")
        assertNotNull(prefix)
        assertNotNull(substring)
        assertEquals(0, prefix)
        assertTrue(prefix!! < substring!!)
    }

    @Test
    fun subsequenceMatchesWithGaps() {
        assertNotNull(fuzzyMatchScore("whtsp", "WhatsApp"))
        assertNotNull(fuzzyMatchScore("ggl", "Google"))
        assertNotNull(fuzzyMatchScore("gw", "Gateway"))
    }

    @Test
    fun nonMatchingCharactersReturnNull() {
        assertNull(fuzzyMatchScore("zzz", "WhatsApp"))
        assertNull(fuzzyMatchScore("pash", "WhatsApp")) // wrong order for subsequence
    }

    @Test
    fun caseInsensitive() {
        assertNotNull(fuzzyMatchScore("WHATS", "whatsapp"))
        assertNotNull(fuzzyMatchScore("whats", "WHATSAPP"))
    }

    @Test
    fun tighterSubsequenceScoresBetterThanSpreadOut() {
        val tight = fuzzyMatchScore("cal", "Calculator")
        val spread = fuzzyMatchScore("cal", "Catalogue List")
        assertNotNull(tight)
        assertNotNull(spread)
        assertTrue(tight!! <= spread!!)
    }
}
