package com.example.cityslagalica.data

// Firestore compatible model (bez Room anotacija)
data class PoiEntity(
    val id: Long = 0L,
    val firestoreId: String = "", // Dodajemo Firestore document ID
    val title: String = "",
    val description: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val author: String = "",
    val category: String = "general",
    val quizQuestion: String = "",
    val quizAnswer: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastInteractionAt: Long = System.currentTimeMillis(),
    val scoreValue: Int = 10
)
