// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

import androidx.compose.runtime.Immutable
import com.google.firebase.firestore.DocumentId

/** Deo profila koji vide svi igrači. */
@Immutable
data class UserScoreEntity(
    @DocumentId val uid: String = "",
    val username: String = "",
    val points: Int = 0,
    val poisAdded: Int = 0,
    val quizzesCompleted: Int = 0,
    val photoUrl: String = ""
)

/** Deo profila koji vidi samo vlasnik. */
data class PrivateProfile(
    val firstName: String = "",
    val lastName: String = "",
    val phoneNumber: String = ""
)
