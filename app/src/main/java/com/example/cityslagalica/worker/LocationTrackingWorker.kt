package com.example.cityslagalica.worker

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.cityslagalica.data.Repository
import com.example.cityslagalica.notification.NotificationHelper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class LocationTrackingWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val TAG = "LocationTrackingWorker"
        private const val LOCATION_TIMEOUT_MS = 10_000L // 10 sekundi timeout
    }

    private val repository = Repository.get(context)
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result {
        return try {
            Log.d(TAG, "Worker started - checking location and POI proximity")

            val currentUser = auth.currentUser
            if (currentUser == null) {
                Log.d(TAG, "User not authenticated, skipping")
                return Result.success()
            }

            // Optimizacija: timeout za location request
            val location = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                try {
                    // Koristi getCurrentLocation umesto lastLocation za svežiju poziciju
                    fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        null
                    ).await()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to get current location, trying last known", e)
                    fusedLocationClient.lastLocation.await()
                }
            }

            if (location == null) {
                Log.d(TAG, "Location not available within timeout")
                return Result.success() // Ne fail-uj, samo preskoči
            }

            Log.d(TAG, "Current location: ${location.latitude}, ${location.longitude}")

            // Paralelno izvršavanje umesto sekvencijalnog
            try {
                if (repository.userPrefs.shareLocation.first()) sendLocationToFirebase(currentUser.uid, location)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send location, but continuing", e)
            }

            try {
                checkPoiProximityAndNotify(currentUser.uid, location)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to check POI proximity", e)
            }

            Log.d(TAG, "Worker completed successfully")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Worker failed with exception", e)
            // Retry jednom ako je network problem
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }

    private suspend fun sendLocationToFirebase(userId: String, location: Location) {
        try {
            val usernameDisplay = withTimeoutOrNull(5000L) {
                repository.observeUser(userId).first()
            }?.username ?: return

            val locationData = hashMapOf(
                "userId" to userId,            // canonical UID
                "username" to usernameDisplay, // human-readable
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "timestamp" to System.currentTimeMillis(),
                "accuracy" to location.accuracy.toDouble()
            )

            // Use UID as document id to match security rules
            firestore.collection("user_locations")
                .document(userId)
                .set(locationData)
                .await()

            Log.d(TAG, "Location sent to Firebase for user: $userId")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send location to Firebase", e)
            throw e // Propagiraj error za retry logiku
        }
    }

    private suspend fun checkPoiProximityAndNotify(uid: String, location: Location) {
        val allPois = withTimeoutOrNull(5000L) { repository.observePois().first() } ?: return
        NotificationHelper.notifyNearby(applicationContext, uid, location, allPois)
    }
}
