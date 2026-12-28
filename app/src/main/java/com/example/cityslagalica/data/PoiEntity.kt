// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

import androidx.compose.runtime.Immutable

@Immutable // sa novim podacima se crtaju samo redovi koji su se promenili
data class PoiEntity(
    val firestoreId: String = "",
    val title: String = "",
    val description: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val author: String = "",
    val authorUid: String = "",
    val category: String = "general",
    val quizQuestion: String = "",
    val imageUrl: String = "",
    val imagePreview: String = "", // sićušna slika u Base64, vidi util/Photo.kt
    val createdAt: Long = System.currentTimeMillis(),
    val lastInteractionAt: Long = System.currentTimeMillis(),
    val scoreValue: Int = 10,
    val answeredBy: List<String> = emptyList()
) {
    fun stateFor(uid: String?) = when {
        uid in answeredBy -> PlaceState.SOLVED
        uid == authorUid -> PlaceState.OWN
        else -> PlaceState.UNSOLVED
    }
}

/** Šta je mesto jednom igraču. Na pitanje o svom mestu autor ne odgovara, jer zna odgovor. */
enum class PlaceState { UNSOLVED, SOLVED, OWN }
