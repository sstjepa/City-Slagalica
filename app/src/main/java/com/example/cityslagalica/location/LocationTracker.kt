// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.LocationListener
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Prvo poslednja poznata lokacija, da se odmah nešto vidi, a zatim nova na svakih 5 sekundi. */
@SuppressLint("MissingPermission")
fun observeLocation(context: Context): Flow<Location> = callbackFlow {
    val client = LocationServices.getFusedLocationProviderClient(context)
    runCatching { client.lastLocation.await() }.getOrNull()?.let { trySend(it) }

    // GPS: štedljivi režim greši i 100 m, a kviz se otključava na 50 m
    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
        .setMinUpdateIntervalMillis(3_000L)
        .setWaitForAccurateLocation(false)
        .build()
    val listener = LocationListener { trySend(it) }
    client.requestLocationUpdates(request, listener, Looper.getMainLooper())
    awaitClose { client.removeLocationUpdates(listener) }
}
