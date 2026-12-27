package com.example.cityslagalica.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    @Test
    fun `accepts normal usernames`() {
        for (name in listOf("pera", "nikolaa234", "Đorđe_1", "ana-m", "a".repeat(20))) {
            assertTrue(name, isValidUsername(name))
        }
    }

    @Test
    fun `rejects usernames that break Firestore paths or look alike`() {
        for (name in listOf("", "ab", "a/b/c", "..", "...", "__x__", " pera ", "pera p", "a".repeat(21))) {
            assertFalse("'$name'", isValidUsername(name))
        }
    }

    @Test
    fun `answer ignores case and surrounding spaces`() {
        assertTrue(isCorrectAnswer("Knez Mihailo", "  knez mihailo "))
        assertFalse(isCorrectAnswer("1892", "1893"))
    }

    @Test
    fun `distance matches a known value`() {
        // Trg Republike to Kalemegdan (Pobednik) is about 1.2 km
        val meters = distanceMeters(GeoPoint(44.8163, 20.4602), GeoPoint(44.8230, 20.4476))
        assertEquals(1240.0, meters, 30.0)
        assertEquals(0.0, distanceMeters(GeoPoint(44.8, 20.4), GeoPoint(44.8, 20.4)), 0.001)
    }

    @Test
    fun `radius includes near and excludes far points`() {
        val center = GeoPoint(44.8125, 20.4612)
        assertTrue(withinRadius(center, GeoPoint(44.8128, 20.4612), 50.0)) // ~33 m
        assertFalse(withinRadius(center, GeoPoint(44.8135, 20.4612), 50.0)) // ~111 m
    }
}
