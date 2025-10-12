package com.example.cityslagalica.data

// Firestore compatible model (bez Room anotacija)
data class UserScoreEntity(
    val username: String = "",
    val points: Int = 0
)
