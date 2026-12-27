// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

import java.util.Locale
import kotlin.math.*

data class GeoPoint(val lat: Double, val lng: Double)

fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
    val R = 6371000.0
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lng - a.lng)
    val lat1 = Math.toRadians(a.lat)
    val lat2 = Math.toRadians(b.lat)
    val sinDlat = sin(dLat/2)
    val sinDlon = sin(dLon/2)
    val h = sinDlat * sinDlat + cos(lat1) * cos(lat2) * sinDlon * sinDlon
    val c = 2 * atan2(sqrt(h), sqrt(1-h))
    return R * c
}

fun withinRadius(center: GeoPoint, point: GeoPoint, radiusMeters: Double): Boolean =
    distanceMeters(center, point) <= radiusMeters

/** "34 m" ili "1,3 km". Razmak je neprelomiv, da jedinica ne ostane sama u novom redu. */
fun formatDistance(meters: Double): String =
    if (meters < 1000) "${meters.toInt()}\u00A0m"
    else String.format(Locale.forLanguageTag("sr-Latn"), if (meters < 100_000) "%.1f\u00A0km" else "%.0f\u00A0km", meters / 1000)

const val QUIZ_UNLOCK_METERS = 50.0
private const val NOTIFY_METERS = 100.0
private const val FORGET_METERS = 150.0

/**
 * IDs of the places the user has been told about, after a move. A new ID means a notification is due.
 * A place is forgotten only beyond 150 m, so walking along the 100 m edge doesn't repeat the notification.
 */
fun updateNotified(notified: Set<String>, distances: Map<String, Double>): Set<String> =
    distances.filter { (id, meters) -> meters <= NOTIFY_METERS || (meters <= FORGET_METERS && id in notified) }.keys
