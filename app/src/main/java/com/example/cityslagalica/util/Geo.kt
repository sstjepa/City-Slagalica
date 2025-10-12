package com.example.cityslagalica.util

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

