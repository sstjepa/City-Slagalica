package com.example.cityslagalica.data

data class UserScoreEntity(
    val username: String = "",
    val points: Int = 0,
    val poisAdded: Int = 0,
    val quizzesCompleted: Int = 0,
    val firstName: String = "",
    val lastName: String = "",
    val phoneNumber: String = "",
    val photoUrl: String = ""
)
