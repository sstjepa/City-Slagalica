package com.example.cityslagalica.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_scores")
data class UserScoreEntity(
    @PrimaryKey val username: String,
    val points: Int = 0
)

