package com.example.cityslagalica.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreRepository {
    private val db = FirebaseFirestore.getInstance()
    private val poisCollection = db.collection("pois")
    private val usersCollection = db.collection("users")

    companion object {
        private const val TAG = "FirestoreRepository"
    }

    // ==================== POI Operations ====================

    fun observePois(): Flow<List<PoiEntity>> = callbackFlow {
        val listener = poisCollection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing POIs", error)
                    // Ne zatvaraj kanal, pošalji praznu listu
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val pois = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        doc.toObject(PoiFirestoreModel::class.java)?.toEntity(doc.id)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing POI document ${doc.id}", e)
                        null
                    }
                } ?: emptyList()
                trySend(pois)
            }
        awaitClose {
            listener.remove()
            Log.d(TAG, "POI listener removed")
        }
    }

    suspend fun addPoi(poi: PoiEntity): String {
        return try {
            val model = PoiFirestoreModel.fromEntity(poi)
            val docRef = poisCollection.add(model).await()
            Log.d(TAG, "POI added: ${docRef.id}")
            docRef.id
        } catch (e: Exception) {
            Log.e(TAG, "Error adding POI", e)
            throw e
        }
    }

    suspend fun updatePoi(poi: PoiEntity) {
        try {
            val model = PoiFirestoreModel.fromEntity(poi)
            // Koristimo firestoreId umesto id
            poisCollection.document(poi.firestoreId).set(model).await()
            Log.d(TAG, "POI updated: ${poi.firestoreId}")
        } catch (e: Exception) {
            Log.e(TAG, "Error updating POI", e)
            throw e
        }
    }

    suspend fun deletePoi(poiId: String) {
        try {
            poisCollection.document(poiId).delete().await()
            Log.d(TAG, "POI deleted: $poiId")
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting POI", e)
            throw e
        }
    }

    suspend fun getPoiById(firestoreId: String): PoiEntity? {
        return try {
            val doc = poisCollection.document(firestoreId).get().await()
            val poi = doc.toObject(PoiFirestoreModel::class.java)?.toEntity(doc.id)
            Log.d(TAG, "POI retrieved: $firestoreId")
            poi
        } catch (e: Exception) {
            Log.e(TAG, "Error getting POI by ID: $firestoreId", e)
            null
        }
    }

    // ==================== User Score Operations ====================

    fun observeLeaderboard(): Flow<List<UserScoreEntity>> = callbackFlow {
        val listener = usersCollection
            .orderBy("points", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing leaderboard", error)
                    // Ne zatvaraj kanal, pošalji praznu listu
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val users = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        doc.toObject(UserScoreEntity::class.java)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing user document ${doc.id}", e)
                        null
                    }
                } ?: emptyList()
                trySend(users)
            }
        awaitClose {
            listener.remove()
            Log.d(TAG, "Leaderboard listener removed")
        }
    }

    fun observeUser(username: String): Flow<UserScoreEntity?> = callbackFlow {
        val listener = usersCollection
            .document(username)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing user $username", error)
                    trySend(null)
                    return@addSnapshotListener
                }
                val user = try {
                    snapshot?.toObject(UserScoreEntity::class.java)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing user document", e)
                    null
                }
                trySend(user)
            }
        awaitClose {
            listener.remove()
            Log.d(TAG, "User listener removed for $username")
        }
    }

    suspend fun createUserIfMissing(username: String) {
        try {
            val doc = usersCollection.document(username).get().await()
            if (!doc.exists()) {
                val user = UserScoreEntity(username = username, points = 0)
                usersCollection.document(username).set(user).await()
                Log.d(TAG, "User created: $username")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error creating user", e)
            // Ne baci exception, samo loguj
        }
    }

    suspend fun addPoints(username: String, delta: Int) {
        try {
            // Prvo kreiraj korisnika ako ne postoji
            createUserIfMissing(username)

            val docRef = usersCollection.document(username)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val currentPoints = snapshot.getLong("points")?.toInt() ?: 0
                val newPoints = currentPoints + delta
                transaction.update(docRef, "points", newPoints)
                null
            }.await()
            Log.d(TAG, "Points added to $username: +$delta")
        } catch (e: Exception) {
            Log.e(TAG, "Error adding points to $username", e)
            // Fallback - pokušaj direktno da postaviš vrednost
            try {
                val doc = usersCollection.document(username).get().await()
                val currentPoints = doc.getLong("points")?.toInt() ?: 0
                usersCollection.document(username)
                    .update("points", currentPoints + delta).await()
            } catch (e2: Exception) {
                Log.e(TAG, "Fallback failed", e2)
            }
        }
    }

    suspend fun updateUser(user: UserScoreEntity) {
        try {
            usersCollection.document(user.username).set(user).await()
            Log.d(TAG, "User updated: ${user.username}")
        } catch (e: Exception) {
            Log.e(TAG, "Error updating user", e)
        }
    }
}

// Firestore model for POI (bez Room anotacija)
data class PoiFirestoreModel(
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
) {
    fun toEntity(firestoreId: String): PoiEntity {
        return PoiEntity(
            id = firestoreId.hashCode().toLong(),
            firestoreId = firestoreId, // Čuvamo pravi Firestore ID
            title = title,
            description = description,
            lat = lat,
            lng = lng,
            author = author,
            category = category,
            quizQuestion = quizQuestion,
            quizAnswer = quizAnswer,
            createdAt = createdAt,
            lastInteractionAt = lastInteractionAt,
            scoreValue = scoreValue
        )
    }

    companion object {
        fun fromEntity(entity: PoiEntity): PoiFirestoreModel {
            return PoiFirestoreModel(
                title = entity.title,
                description = entity.description,
                lat = entity.lat,
                lng = entity.lng,
                author = entity.author,
                category = entity.category,
                quizQuestion = entity.quizQuestion,
                quizAnswer = entity.quizAnswer,
                createdAt = entity.createdAt,
                lastInteractionAt = entity.lastInteractionAt,
                scoreValue = entity.scoreValue
            )
        }
    }
}
