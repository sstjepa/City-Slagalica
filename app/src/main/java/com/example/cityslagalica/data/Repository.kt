package com.example.cityslagalica.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.cityslagalica.util.compressPhoto
import com.example.cityslagalica.util.encodePreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

class Repository private constructor(private val context: Context) {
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

    suspend fun addPoi(poi: PoiEntity, quizAnswer: String) = firestore.addPoi(poi, quizAnswer)

    // Prazan zahtev: server ga odbija i ništa ne upisuje, ali se funkcija pokrene
    suspend fun wakeUp(function: ServerFunction) {
        runCatching { firestore.call(function) }
    }

    suspend fun answerQuiz(firestoreId: String, answer: String): QuizResult {
        return try {
            firestore.answerQuiz(firestoreId, answer)
        } catch (e: Exception) {
            Log.e(TAG, "Error answering quiz", e)
            QuizResult.ERROR
        }
    }

    fun observeUserLocations(): Flow<List<UserLocationEntity>> = firestore.observeUserLocations()

    fun observeUser(uid: String): Flow<UserScoreEntity?> = firestore.observeUser(uid)

    fun observePrivateProfile(uid: String): Flow<PrivateProfile?> = firestore.observePrivateProfile(uid)

    suspend fun createProfile(username: String, details: PrivateProfile) =
        firestore.createProfile(username, details)

    suspend fun deleteAccount() = firestore.deleteAccount()

    suspend fun updateDetails(uid: String, details: PrivateProfile) = firestore.updateDetails(uid, details)

    suspend fun updatePhoto(uid: String, photoUri: Uri) {
        val url = firestore.uploadPhoto("user_photos/$uid/profile.jpg", compressPhoto(context, photoUri))
        firestore.updatePhoto(uid, url)
    }

    /** Vraća adresu fotografije i njen mutan pregled. */
    suspend fun uploadPoiImage(uid: String, imageUri: Uri): Pair<String, String> {
        val jpeg = compressPhoto(context, imageUri)
        return firestore.uploadPhoto("poi_photos/$uid/${System.currentTimeMillis()}.jpg", jpeg) to encodePreview(jpeg)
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

    suspend fun clearPrefs() {
        try {
            userPrefs.clear()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing preferences", e)
        }
    }
}
