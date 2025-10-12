package com.example.cityslagalica.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserScoreDao {
    @Query("SELECT * FROM user_scores ORDER BY points DESC, username ASC")
    fun observeLeaderboard(): Flow<List<UserScoreEntity>>

    @Query("SELECT * FROM user_scores WHERE username = :username")
    fun observeUser(username: String): Flow<UserScoreEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: UserScoreEntity)

    @Update
    suspend fun update(entity: UserScoreEntity)

    @Query("UPDATE user_scores SET points = points + :delta WHERE username = :username")
    suspend fun addPoints(username: String, delta: Int)
}

