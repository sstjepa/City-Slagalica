// © 2026 sstjepa. Sva prava zadržana.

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
    fun `accepts passwords that follow the Firebase policy`() {
        for (password in listOf("Slagalica1!", "aB3-aB3-", "Moja Šifra 1_")) {
            assertEquals(password, emptyList<String>(), missingPasswordRules(password))
        }
    }

    @Test
    fun `says exactly what a password is missing`() {
        assertEquals(5, missingPasswordRules("").size)
        assertEquals(listOf("najmanje 8 znakova"), missingPasswordRules("Slag1!"))
        assertEquals(listOf("veliko slovo (A-Z)"), missingPasswordRules("slagalica1!"))
        assertEquals(listOf("veliko slovo (A-Z)"), missingPasswordRules("Šifra123!"))
        assertEquals(listOf("malo slovo (a-z)"), missingPasswordRules("SLAGALICA1!"))
        assertEquals(listOf("broj"), missingPasswordRules("Slagalica!"))
        for (password in listOf("Slagalica1", "Slagalica1+", "Slagalica1=", "Slagalica 1")) {
            assertEquals(password, listOf("specijalni znak (npr. ! ? @ #)"), missingPasswordRules(password))
        }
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

    @Test
    fun `a place is announced once per visit`() {
        val near = updateNotified(emptySet(), mapOf("a" to 90.0, "b" to 120.0))
        assertEquals(setOf("a"), near)
        assertEquals("still around, no second notification", near, updateNotified(near, mapOf("a" to 140.0, "b" to 120.0)))
        val left = updateNotified(near, mapOf("a" to 160.0, "b" to 200.0))
        assertEquals(emptySet<String>(), left)
        assertEquals("a new visit counts again", setOf("a"), updateNotified(left, mapOf("a" to 99.0)))
    }

    @Test
    fun `distance is shown in meters up to a kilometer`() {
        assertEquals("34\u00A0m", formatDistance(34.9))
        assertEquals("1,3\u00A0km", formatDistance(1290.0))
        assertEquals("250\u00A0km", formatDistance(250_200.0))
    }
}
