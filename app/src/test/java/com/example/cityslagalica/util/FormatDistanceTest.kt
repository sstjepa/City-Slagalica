// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatDistanceTest {
    /** The version before the speed-up. */
    private fun slow(meters: Double) =
        if (meters < 1000) "${meters.toInt()}\u00A0m"
        else String.format(Locale.forLanguageTag("sr-Latn"), if (meters < 100_000) "%.1f\u00A0km" else "%.0f\u00A0km", meters / 1000)

    @Test
    fun `gives the same text as String format`() {
        for (step in 0..400_000) (step * 0.37).let { assertEquals("$it m", slow(it), formatDistance(it)) }
        for (km in 90..20_000) (km * 1000 + 499.9).let { assertEquals("$it m", slow(it), formatDistance(it)) }
    }

    @Test
    fun `rounds halves up`() {
        for (tenth in 10..999) (tenth * 100 + 50.0).let { assertEquals("$it m", slow(it), formatDistance(it)) }
    }
}
