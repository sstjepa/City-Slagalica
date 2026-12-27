// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

import com.example.cityslagalica.data.PoiEntity

/** [query] looks in the title and the description. Blank text means "any". A radius above 1 km means "all places". */
data class PoiFilter(
    val query: String = "",
    val category: String = "",
    val author: String = "",
    val radiusMeters: Double = 10_000.0
) {
    val isActive get() = this != PoiFilter()

    fun apply(pois: List<PoiEntity>, center: GeoPoint?): List<PoiEntity> = pois.filter { poi ->
        (poi.title.contains(query.trim(), ignoreCase = true) || poi.description.contains(query.trim(), ignoreCase = true)) &&
            (category.isBlank() || poi.category == category) &&
            (author.isBlank() || poi.author == author) &&
            (radiusMeters > 1000 || center == null || withinRadius(center, GeoPoint(poi.lat, poi.lng), radiusMeters))
    }
}
