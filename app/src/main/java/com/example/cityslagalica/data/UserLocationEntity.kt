// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

data class UserLocationEntity(
    val userId: String = "",
    val username: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timestamp: Long = 0L,
    val accuracy: Float = 0f
)

/** Starija lokacija se ne prikazuje drugima. */
const val LOCATION_LIFETIME_MS = 5 * 60 * 1000
