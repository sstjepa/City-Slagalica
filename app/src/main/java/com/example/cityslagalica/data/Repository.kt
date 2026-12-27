package com.example.cityslagalica.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

class Repository private constructor(context: Context) {
    private val firestore = FirestoreRepository()
    val userPrefs = UserPrefs(context)

    companion object {
        private const val TAG = "Repository"
        @Volatile private var INSTANCE: Repository? = null
        fun get(context: Context): Repository = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Repository(context.applicationContext).also { INSTANCE = it }
        }
    }

    fun observePois(): Flow<List<PoiEntity>> = firestore.observePois()
        .catch { e ->
            Log.e(TAG, "Error observing POIs", e)
            emit(emptyList())
        }

    fun observeLeaderboard(): Flow<List<UserScoreEntity>> = firestore.observeLeaderboard()
        .catch { e ->
            Log.e(TAG, "Error observing leaderboard", e)
            emit(emptyList())
        }

    suspend fun addPoi(poi: PoiEntity) = firestore.addPoi(poi, points = 5)

    suspend fun answerQuiz(firestoreId: String, username: String, answer: String): QuizResult {
        return try {
            firestore.answerQuiz(firestoreId, username, answer)
        } catch (e: Exception) {
            Log.e(TAG, "Error answering quiz", e)
            QuizResult.ERROR
        }
    }

    private suspend fun ensureUser(username: String) {
        try {
            firestore.createUserIfMissing(username)
        } catch (e: Exception) {
            Log.e(TAG, "Error ensuring user exists", e)
        }
    }

    fun observeUsername() = userPrefs.username

    fun observeUserLocations(): Flow<List<UserLocationEntity>> = firestore.observeUserLocations()

    // Nova funkcija - direktno prati korisnika iz Firestore-a
    fun observeUser(username: String): Flow<UserScoreEntity?> = firestore.observeUser(username)

    suspend fun createUserIfMissing(username: String) = ensureUser(username)

    suspend fun createUser(
        username: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        photoUri: android.net.Uri?
    ): Boolean = firestore.createUser(username, firstName, lastName, phoneNumber, photoUri)

    suspend fun getUserData(username: String): UserScoreEntity? {
        return try {
            firestore.getUserByUsername(username)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting user data", e)
            null
        }
    }

    suspend fun updateUserProfile(
        username: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        photoUri: android.net.Uri?
    ): Boolean {
        return try {
            firestore.updateUserProfile(username, firstName, lastName, phoneNumber, photoUri)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating user profile", e)
            false
        }
    }

    suspend fun currentUsername(): String? = try {
        userPrefs.username.first()
    } catch (e: Exception) {
        Log.e(TAG, "Error getting current username", e)
        null
    }

    suspend fun clearUsername() {
        try {
            userPrefs.clearUsername()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing username", e)
        }
    }

    suspend fun setUsername(name: String) {
        try {
            userPrefs.setUsername(name)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting username", e)
        }
    }

    suspend fun uploadPoiImage(imageUri: android.net.Uri, poiId: String): String? {
        return try {
            firestore.uploadImageToStorage(imageUri, "poi_photos/$poiId.jpg")
        } catch (e: Exception) {
            Log.e(TAG, "Error uploading POI image", e)
            null
        }
    }

    // Funkcije za čuvanje i dobijanje poslednje lokacije
    suspend fun saveLastLocation(latitude: Double, longitude: Double) {
        try {
            userPrefs.saveLastLocation(latitude, longitude)
            Log.d(TAG, "Last location saved: $latitude, $longitude")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving last location", e)
        }
    }

    suspend fun getLastLocation(): Pair<Double, Double>? {
        return try {
            userPrefs.getLastLocation()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting last location", e)
            null
        }
    }

    suspend fun clearLastSavedLocation() {
        try {
            userPrefs.clearLastLocation()
            Log.d(TAG, "Last saved location cleared")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing last location", e)
        }
    }
}
