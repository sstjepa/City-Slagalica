package com.example.cityslagalica.worker

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.cityslagalica.data.Repository
import com.example.cityslagalica.notification.NotificationHelper
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.distanceMeters
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

class LocationTrackingWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val TAG = "LocationTrackingWorker"
        private const val PROXIMITY_THRESHOLD_METERS = 100.0
        private const val NOTIFIED_POIS_KEY = "notified_pois"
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

            val location = try {
                fusedLocationClient.lastLocation.await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get location", e)
                null
            }

            if (location == null) {
                Log.d(TAG, "Location not available")
                return Result.success()
            }

            Log.d(TAG, "Current location: ${location.latitude}, ${location.longitude}")

            sendLocationToFirebase(currentUser.uid, location)

            checkPoiProximityAndNotify(location)

            Log.d(TAG, "Worker completed successfully")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Worker failed", e)
            Result.failure()
        }
    }

    private suspend fun sendLocationToFirebase(userId: String, location: Location) {
        try {
            val locationData = hashMapOf(
                "userId" to userId,
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "timestamp" to System.currentTimeMillis(),
                "accuracy" to location.accuracy
            )

            firestore.collection("user_locations")
                .document(userId)
                .set(locationData)
                .await()

            Log.d(TAG, "Location sent to Firebase: ${location.latitude}, ${location.longitude}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send location to Firebase", e)
        }
    }

    private suspend fun checkPoiProximityAndNotify(location: Location) {
        try {
            val allPois = repository.observePois().first()
            val userLocation = GeoPoint(location.latitude, location.longitude)

            val prefs = applicationContext.getSharedPreferences("location_prefs", Context.MODE_PRIVATE)
            val notifiedPois = prefs.getStringSet(NOTIFIED_POIS_KEY, emptySet()) ?: emptySet()

            val newlyNotifiedPois = mutableSetOf<String>()
            newlyNotifiedPois.addAll(notifiedPois)

            allPois.forEach { poi ->
                val poiLocation = GeoPoint(poi.lat, poi.lng)
                val distance = distanceMeters(userLocation, poiLocation)

                Log.d(TAG, "POI '${poi.title}' is ${distance.toInt()}m away")

                if (distance <= PROXIMITY_THRESHOLD_METERS && !notifiedPois.contains(poi.firestoreId)) {
                    Log.d(TAG, "POI '${poi.title}' is nearby! Sending notification...")

                    NotificationHelper.showPoiProximityNotification(
                        applicationContext,
                        poi.title,
                        distance.toInt(),
                        poi.firestoreId.hashCode()
                    )

                    newlyNotifiedPois.add(poi.firestoreId)
                }

                if (distance > PROXIMITY_THRESHOLD_METERS + 50) {
                    newlyNotifiedPois.remove(poi.firestoreId)
                }
            }

            prefs.edit().putStringSet(NOTIFIED_POIS_KEY, newlyNotifiedPois).apply()

        } catch (e: Exception) {
            Log.e(TAG, "Failed to check POI proximity", e)
        }
    }
}
