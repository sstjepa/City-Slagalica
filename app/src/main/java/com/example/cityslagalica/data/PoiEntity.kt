// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

import androidx.compose.runtime.Immutable
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Immutable // sa novim podacima se crtaju samo redovi koji su se promenili
@IgnoreExtraProperties
data class PoiEntity(
    @DocumentId val firestoreId: String = "",
    val title: String = "",
    val description: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val author: String = "",
    val authorUid: String = "",
    val category: String = "general",
    val quizQuestion: String = "",
    val imageUrl: String = "",
    val thumbUrl: String = "", // ista fotografija u 480 px, prazno za mesta dodata pre nje
    val imagePreview: String = "", // sićušna slika u Base64, vidi util/Photo.kt
    val createdAt: Long = 0L,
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
