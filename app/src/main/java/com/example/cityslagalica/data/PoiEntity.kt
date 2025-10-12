package com.example.cityslagalica.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pois")
data class PoiEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val lat: Double,
    val lng: Double,
    val author: String,
    val category: String = "general",
    val quizQuestion: String = "",
    val quizAnswer: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastInteractionAt: Long = System.currentTimeMillis(),
    val scoreValue: Int = 10
)

