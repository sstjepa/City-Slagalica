package com.example.cityslagalica.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await

/** Funkcije iz functions/index.js. */
enum class ServerFunction(val id: String) {
    CREATE_PROFILE("createProfile"),
    ADD_POI("addPoi"),
    ANSWER_QUIZ("answerQuiz"),
    DELETE_ACCOUNT("deleteAccount")
}

class FirestoreRepository {
    private val db = FirebaseFirestore.getInstance()
    private val poisCollection = db.collection("pois")
    private val usersCollection = db.collection("users")
    private val userLocationsCollection = db.collection("user_locations")
    private val storage = FirebaseStorage.getInstance().apply {
        maxUploadRetryTimeMillis = 30_000 // podrazumevano je 10 minuta
    }
    // Poeni, lokacije i korisnička imena se upisuju samo preko functions/index.js
    private val functions = FirebaseFunctions.getInstance("europe-west1")

    companion object {
        private const val TAG = "FirestoreRepository"
    }

    // Optimizovano - koristi cache first, pa server
    fun observePois(): Flow<List<PoiEntity>> = callbackFlow {
        val listener = poisCollection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing POIs", error)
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

                Log.d(TAG, "POIs loaded: ${pois.size} items from ${if (snapshot?.metadata?.isFromCache == true) "CACHE" else "SERVER"}")
                trySend(pois)
            }
        awaitClose {
            listener.remove()
            Log.d(TAG, "POI listener removed")
        }
    }

    suspend fun call(function: ServerFunction, vararg data: Pair<String, Any>): Any? =
        functions.getHttpsCallable(function.id).call(mapOf(*data)).await().data

    suspend fun addPoi(poi: PoiEntity, quizAnswer: String) {
        call(
            ServerFunction.ADD_POI,
            "title" to poi.title,
            "description" to poi.description,
            "category" to poi.category,
            "quizQuestion" to poi.quizQuestion,
            "quizAnswer" to quizAnswer,
            "lat" to poi.lat,
            "lng" to poi.lng,
            "imageUrl" to poi.imageUrl,
            "imagePreview" to poi.imagePreview
        )
    }

    suspend fun answerQuiz(poiId: String, answer: String): QuizResult {
        val response = call(ServerFunction.ANSWER_QUIZ, "poiId" to poiId, "answer" to answer) as Map<*, *>
        return QuizResult.valueOf(response["result"] as String)
    }

    // Optimizovano leaderboard observing
    fun observeLeaderboard(): Flow<List<UserScoreEntity>> = callbackFlow {
        Log.d(TAG, "📊 Setting up leaderboard listener...")
        val listener = usersCollection
            .orderBy("points", Query.Direction.DESCENDING)
            .limit(20) // Top 20 korisnika
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "❌ Error observing leaderboard", error)
                    Log.e(TAG, "Error message: ${error.message}")
                    Log.e(TAG, "Error cause: ${error.cause}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                Log.d(TAG, "📊 Leaderboard snapshot received. Document count: ${snapshot?.documents?.size ?: 0}")

                val users = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        Log.d(TAG, "Processing user document: ${doc.id}")
                        val user = doc.toObject(UserScoreEntity::class.java)
                        Log.d(TAG, "Parsed user: ${user?.username}, points: ${user?.points}")
                        user
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing user document ${doc.id}", e)
                        Log.e(TAG, "Document data: ${doc.data}")
                        null
                    }
                } ?: emptyList()

                Log.d(TAG, "✅ Leaderboard loaded: ${users.size} users from ${if (snapshot?.metadata?.isFromCache == true) "CACHE" else "SERVER"}")
                users.forEach { user ->
                    Log.d(TAG, "   - ${user.username}: ${user.points} points")
                }
                trySend(users)
            }
        awaitClose {
            listener.remove()
            Log.d(TAG, "Leaderboard listener removed")
        }
    }

    /** null znači da je server potvrdio da profil ne postoji. Dok se to ne zna (npr. nema interneta), ne šalje ništa. */
    fun observeUser(uid: String): Flow<UserScoreEntity?> = callbackFlow {
        val listener = usersCollection.document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    snapshot == null -> close(error)
                    snapshot.exists() -> trySend(snapshot.toObject(UserScoreEntity::class.java))
                    !snapshot.metadata.isFromCache -> trySend(null)
                }
            }
        awaitClose { listener.remove() }
    }.retryWhen { e, _ ->
        Log.e(TAG, "Error observing user, retrying", e)
        delay(5000)
        true
    }

    fun observePrivateProfile(uid: String): Flow<PrivateProfile?> = callbackFlow {
        val listener = privateProfile(uid).addSnapshotListener { snapshot, error ->
            if (error != null) Log.e(TAG, "Error observing private profile", error)
            trySend(snapshot?.toObject(PrivateProfile::class.java))
        }
        awaitClose { listener.remove() }
    }

    private fun privateProfile(uid: String) =
        usersCollection.document(uid).collection("private").document("profile")

    suspend fun createProfile(username: String, details: PrivateProfile) {
        call(
            ServerFunction.CREATE_PROFILE,
            "username" to username,
            "firstName" to details.firstName,
            "lastName" to details.lastName,
            "phoneNumber" to details.phoneNumber
        )
    }

    // Na ovom telefonu se vidi odmah. Bez interneta čeka, pa se pošalje kad se veza vrati
    suspend fun deleteAccount() {
        call(ServerFunction.DELETE_ACCOUNT, "confirm" to true)
    }

    suspend fun updateDetails(uid: String, details: PrivateProfile) {
        privateProfile(uid).set(details).await()
    }

    suspend fun updatePhoto(uid: String, photoUrl: String) {
        usersCollection.document(uid).update("photoUrl", photoUrl).await()
    }

    /** Vraća adresu za prikaz fotografije. */
    suspend fun uploadPhoto(path: String, jpeg: ByteArray): String {
        val photoRef = storage.reference.child(path)
        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
        photoRef.putBytes(jpeg, metadata).await()
        return photoRef.downloadUrl.await().toString()
    }

    fun observeUserLocations(): Flow<List<UserLocationEntity>> = callbackFlow {
        // Bez uslova bi svako otvaranje mape čitalo i lokacije svih koji su ikad koristili aplikaciju
        val listener = userLocationsCollection
            .whereGreaterThan("timestamp", System.currentTimeMillis() - 5 * 60 * 1000)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing user locations", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val locations = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val uid = doc.id
                        val username = doc.getString("username") ?: uid
                        val latitude = doc.getDouble("latitude") ?: 0.0
                        val longitude = doc.getDouble("longitude") ?: 0.0
                        val timestamp = doc.getLong("timestamp") ?: 0L
                        val accuracy = doc.getDouble("accuracy")?.toFloat() ?: 0f

                        // Skip old locations (older than 5 minutes)
                        if (System.currentTimeMillis() - timestamp > 5 * 60 * 1000) {
                            return@mapNotNull null
                        }

                        UserLocationEntity(
                            userId = uid,
                            username = username,
                            latitude = latitude,
                            longitude = longitude,
                            timestamp = timestamp,
                            accuracy = accuracy
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing user location document ${doc.id}", e)
                        null
                    }
                } ?: emptyList()
                trySend(locations)
            }
        awaitClose {
            listener.remove()
            Log.d(TAG, "User locations listener removed")
        }
    }
}

@IgnoreExtraProperties
data class PoiFirestoreModel(
    val title: String = "",
    val description: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val author: String = "",
    val category: String = "general",
    val quizQuestion: String = "",
    val imageUrl: String = "",
    val imagePreview: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastInteractionAt: Long = System.currentTimeMillis(),
    val scoreValue: Int = 10,
    val answeredBy: List<String> = emptyList()
) {
    fun toEntity(firestoreId: String): PoiEntity {
        return PoiEntity(
            firestoreId = firestoreId,
            title = title,
            description = description,
            lat = lat,
            lng = lng,
            author = author,
            category = category,
            quizQuestion = quizQuestion,
            imageUrl = imageUrl,
            imagePreview = imagePreview,
            createdAt = createdAt,
            lastInteractionAt = lastInteractionAt,
            scoreValue = scoreValue,
            answeredBy = answeredBy
        )
    }
}
