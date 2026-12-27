// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

import com.example.cityslagalica.data.PoiEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PoiFilterTest {
    private val here = GeoPoint(44.8125, 20.4612)
    private val pois = listOf(
        PoiEntity(title = "Fontana", description = "u parku", category = "park", author = "pera", lat = 44.8126, lng = 20.4613),
        PoiEntity(title = "Garaža", description = "javna", category = "parking", author = "pera", lat = 44.8300, lng = 20.4700),
        PoiEntity(title = "Muzej", description = "istorija", category = "muzej", author = "mika", lat = 44.9000, lng = 20.5000)
    )

    private fun titles(filter: PoiFilter, center: GeoPoint? = here) = filter.apply(pois, center).map { it.title }

    @Test
    fun `empty filter shows every place`() = assertEquals(listOf("Fontana", "Garaža", "Muzej"), titles(PoiFilter()))

    @Test
    fun `search matches a part of the title or description in any case`() {
        assertEquals(listOf("Garaža"), titles(PoiFilter(query = " GARAŽ ")))
        assertEquals(listOf("Fontana"), titles(PoiFilter(query = "park")))
    }

    @Test
    fun `category and author must match completely`() {
        assertEquals("park is not parking", listOf("Fontana"), titles(PoiFilter(category = "park")))
        assertEquals(listOf("Fontana", "Garaža"), titles(PoiFilter(author = "pera")))
        assertEquals(emptyList<String>(), titles(PoiFilter(author = "per")))
    }

    @Test
    fun `radius applies up to 1 km and needs a known location`() {
        assertEquals(listOf("Fontana"), titles(PoiFilter(radiusMeters = 1000.0)))
        assertEquals(3, titles(PoiFilter(radiusMeters = 1000.0), center = null).size)
    }

    @Test
    fun `all conditions apply together`() =
        assertEquals(emptyList<String>(), titles(PoiFilter(category = "park", author = "mika")))
}
