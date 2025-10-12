package com.example.cityslagalica.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class Repository private constructor(context: Context) {
    private val db = AppDatabase.get(context)
    private val poiDao = db.poiDao()
    private val userDao = db.userScoreDao()
    val userPrefs = UserPrefs(context)

    fun observePois(): Flow<List<PoiEntity>> = poiDao.observeAll()

    fun observeLeaderboard(): Flow<List<UserScoreEntity>> = userDao.observeLeaderboard()

    suspend fun addPoi(poi: PoiEntity) {
        poiDao.insert(poi)
        ensureUser(poi.author)
        userDao.addPoints(poi.author, 5) // reward contribution
    }

    suspend fun answerQuiz(poiId: Long, username: String, answer: String): Boolean {
        val poi = poiDao.getById(poiId) ?: return false
        val correct = poi.quizAnswer.trim().equals(answer.trim(), ignoreCase = true)
        if (correct) {
            ensureUser(username)
            userDao.addPoints(username, poi.scoreValue)
            poiDao.update(poi.copy(lastInteractionAt = System.currentTimeMillis()))
        }
        return correct
    }

    private suspend fun ensureUser(username: String) {
        userDao.insertIfAbsent(UserScoreEntity(username = username, points = 0))
    }

    suspend fun createUserIfMissing(username: String) = ensureUser(username)

    suspend fun currentUsername(): String? = userPrefs.username.first()
    fun observeUsername(): Flow<String?> = userPrefs.username
    suspend fun setUsername(name: String) { userPrefs.setUsername(name) }

    companion object {
        @Volatile private var INSTANCE: Repository? = null
        fun get(context: Context): Repository = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Repository(context.applicationContext).also { INSTANCE = it }
        }
    }
}
