// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

import android.location.Location
import com.example.cityslagalica.data.PoiEntity
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val lat: Double, val lng: Double)

val PoiEntity.point get() = GeoPoint(lat, lng)
val Location.point get() = GeoPoint(latitude, longitude)

fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
    fun halfSineSquared(degrees: Double) = sin(Math.toRadians(degrees) / 2).pow(2)
    val h = halfSineSquared(b.lat - a.lat) +
        cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * halfSineSquared(b.lng - a.lng)
    return 2 * 6_371_000 * asin(sqrt(h))
}

/**
 * "34 m" ili "1,3 km". Razmak je neprelomiv, da jedinica ne ostane sama u novom redu.
 * Bez String.format, jer se poziva za svako mesto pri svakom pomeranju, a on je mnogo sporiji.
 */
fun formatDistance(meters: Double): String = when {
    meters < 1000 -> "${meters.toInt()}\u00A0m"
    meters < 100_000 -> (meters / 100).roundToLong().let { "${it / 10},${it % 10}\u00A0km" }
    else -> "${(meters / 1000).roundToLong()}\u00A0km"
}

const val QUIZ_UNLOCK_METERS = 50.0
private const val NOTIFY_METERS = 100.0
private const val FORGET_METERS = 150.0

/**
 * IDs of the places the user has been told about, after a move. A new ID means a notification is due.
 * A place is forgotten only beyond 150 m, so walking along the 100 m edge doesn't repeat the notification.
 */
fun updateNotified(notified: Set<String>, distances: Map<String, Double>): Set<String> =
    distances.filter { (id, meters) -> meters <= NOTIFY_METERS || (meters <= FORGET_METERS && id in notified) }.keys
