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
            firestore.addPoints(poi.author, 5) // reward contribution
        } catch (e: Exception) {
            Log.e(TAG, "Error adding POI", e)
            throw e
        }
    }

    suspend fun answerQuiz(poiId: Long, username: String, answer: String): Boolean {
        return try {
            val poi = firestore.getPoiById(poiId.toString()) ?: return false
            val correct = poi.quizAnswer.trim().equals(answer.trim(), ignoreCase = true)
            if (correct) {
                ensureUser(username)
                firestore.addPoints(username, poi.scoreValue)
                firestore.updatePoi(poi.copy(lastInteractionAt = System.currentTimeMillis()))
            }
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

    suspend fun createUserIfMissing(username: String) = ensureUser(username)

    suspend fun currentUsername(): String? = try {
        userPrefs.username.first()
    } catch (e: Exception) {
        Log.e(TAG, "Error getting current username", e)
        null
    }

    fun observeUsername(): Flow<String?> = userPrefs.username
        .catch { e ->
            Log.e(TAG, "Error observing username", e)
            emit(null)
        }

    suspend fun setUsername(name: String) {
        try {
            userPrefs.setUsername(name)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting username", e)
        }
    }
}
