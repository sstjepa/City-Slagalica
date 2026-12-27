// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class LocationTracker(context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    companion object {
        private const val TAG = "LocationTracker"
    }

    @SuppressLint("MissingPermission")
    fun observe(): Flow<Location?> = callbackFlow {
        // Prvo pošalji last known location odmah za brzo učitavanje
        try {
            val lastLocation = client.lastLocation.await()
            if (lastLocation != null) {
                trySend(lastLocation)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get last location", e)
        }

        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, // GPS: štedljivi režim greši i 100 m, a kviz se otključava na 50 m
            5_000L // Update na svakih 5 sekundi
        )
            .setMinUpdateIntervalMillis(3_000L)
            .setWaitForAccurateLocation(false)
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    trySend(location)
                }
            }
        }

        client.requestLocationUpdates(request, cb, Looper.getMainLooper())

        awaitClose {
            client.removeLocationUpdates(cb)
        }
    }
}
