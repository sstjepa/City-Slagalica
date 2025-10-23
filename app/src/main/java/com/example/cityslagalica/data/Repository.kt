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

    suspend fun addPoi(poi: PoiEntity) {
        try {
            val poiId = firestore.addPoi(poi)
            ensureUser(poi.author)
            // Koristi novu funkciju koja ažuruje i poene i broj dodanih POI-jeva
            firestore.addPoiCreation(poi.author, 5)
        } catch (e: Exception) {
            Log.e(TAG, "Error adding POI", e)
            throw e
        }
    }

    suspend fun answerQuiz(firestoreId: String, username: String, answer: String): Boolean {
        return try {
            Log.d(TAG, "========================================")
            Log.d(TAG, "ANSWERING QUIZ")
            Log.d(TAG, "POI ID: $firestoreId")
            Log.d(TAG, "Username: $username")
            Log.d(TAG, "User answer: $answer")

            val poi = firestore.getPoiById(firestoreId) ?: run {
                Log.e(TAG, "POI not found: $firestoreId")
                return false
            }

            Log.d(TAG, "POI loaded from Firestore: ${poi.title}")
            Log.d(TAG, "AnsweredBy list: ${poi.answeredBy}")
            Log.d(TAG, "AnsweredBy size: ${poi.answeredBy.size}")

            if (poi.answeredBy.contains(username)) {
                Log.d(TAG, "❌ User $username has already answered this quiz correctly!")
                Log.d(TAG, "========================================")
                return false
            }

            Log.d(TAG, "✓ User has NOT answered yet, proceeding...")
            Log.d(TAG, "POI correct answer: '${poi.quizAnswer}'")
            Log.d(TAG, "User answer: '$answer'")

            val correct = poi.quizAnswer.trim().equals(answer.trim(), ignoreCase = true)
            Log.d(TAG, "Answer is correct: $correct")

            if (correct) {
                Log.d(TAG, "✓ CORRECT ANSWER! Adding ${poi.scoreValue} points to $username")
                ensureUser(username)
                // Koristi novu funkciju koja ažurira i poene i broj tačnih odgovora
                firestore.addQuizCompletion(username, poi.scoreValue)

                val updatedAnsweredBy = poi.answeredBy + username
                Log.d(TAG, "Updating answeredBy list from ${poi.answeredBy} to $updatedAnsweredBy")

                firestore.updatePoi(
                    poi.copy(
                        lastInteractionAt = System.currentTimeMillis(),
                        answeredBy = updatedAnsweredBy
                    )
                )
                Log.d(TAG, "POI updated in Firestore with new answeredBy list")
            } else {
                Log.d(TAG, "✗ INCORRECT ANSWER")
            }
            Log.d(TAG, "========================================")
            correct
        } catch (e: Exception) {
            Log.e(TAG, "Error answering quiz", e)
            false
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
    ): Boolean {
        return try {
            firestore.createUser(username, firstName, lastName, phoneNumber, photoUri)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating user", e)
            false
        }
    }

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
