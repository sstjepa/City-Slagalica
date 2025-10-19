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

class LocationTracker(context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    companion object {
        private const val TAG = "LocationTracker"
    }

    @SuppressLint("MissingPermission")
    fun observe(): Flow<Location?> = callbackFlow {
        // Optimizovano: PRIORITY_BALANCED_POWER_ACCURACY umesto HIGH_ACCURACY
        // Interval od 5 sekundi je dovoljan za tracking, ne treba 1s
        val request = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY, // Manja potrošnja baterije
            5_000L // Update na svakih 5 sekundi
        )
            .setMinUpdateIntervalMillis(3_000L) // Minimum 3 sekunde između update-ova
            .setMaxUpdateDelayMillis(10_000L) // Batch update-ovi za uštedu
            .setWaitForAccurateLocation(false) // Ne čekaj best accuracy
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    Log.d(TAG, "Location update: ${location.latitude}, ${location.longitude} (accuracy: ${location.accuracy}m)")
                    trySend(location)
                }
            }

            override fun onLocationAvailability(availability: LocationAvailability) {
                super.onLocationAvailability(availability)
                if (!availability.isLocationAvailable) {
                    Log.w(TAG, "Location is not available")
                }
            }
        }

        Log.d(TAG, "Starting location updates with balanced power mode")
        client.requestLocationUpdates(request, cb, Looper.getMainLooper())

        awaitClose {
            Log.d(TAG, "Stopping location updates")
            client.removeLocationUpdates(cb)
        }
    }
}
