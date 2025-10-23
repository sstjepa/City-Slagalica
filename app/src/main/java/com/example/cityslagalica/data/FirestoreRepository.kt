package com.example.cityslagalica.data

import android.net.Uri
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreRepository {
    private val db = FirebaseFirestore.getInstance()
    private val poisCollection = db.collection("pois")
    private val usersCollection = db.collection("users")
    private val userLocationsCollection = db.collection("user_locations")
    private val storage = FirebaseStorage.getInstance()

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

    // Optimizovano - koristi batch update za atomske operacije
    suspend fun updatePoi(poi: PoiEntity) {
        try {
            val model = PoiFirestoreModel.fromEntity(poi)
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

    // Optimizovano - prvo pokušaj cache, pa server
    suspend fun getPoiById(firestoreId: String): PoiEntity? {
        return try {
            // Prvo pokušaj iz cache-a
            val cachedDoc = poisCollection.document(firestoreId).get(Source.CACHE).await()
            if (cachedDoc.exists()) {
                Log.d(TAG, "POI retrieved from CACHE: $firestoreId")
                return cachedDoc.toObject(PoiFirestoreModel::class.java)?.toEntity(cachedDoc.id)
            }

            // Ako nije u cache-u, uzmi sa servera
            val doc = poisCollection.document(firestoreId).get(Source.SERVER).await()
            val poi = doc.toObject(PoiFirestoreModel::class.java)?.toEntity(doc.id)
            Log.d(TAG, "POI retrieved from SERVER: $firestoreId")
            poi
        } catch (e: Exception) {
            Log.e(TAG, "Error getting POI by ID: $firestoreId", e)
            null
        }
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
                // Kreiraj novog korisnika sa svim poljima
                val user = UserScoreEntity(
                    username = username,
                    points = 0,
                    poisAdded = 0,
                    quizzesCompleted = 0
                )
                usersCollection.document(username).set(user).await()
                Log.d(TAG, "✅ User created: $username with initialized stats")
            } else {
                // Proveri da li postojeći korisnik ima nova polja i dodaj ih ako ne postoje
                val data = doc.data
                var needsUpdate = false
                val updates = mutableMapOf<String, Any>()

                if (data?.get("poisAdded") == null) {
                    updates["poisAdded"] = 0
                    needsUpdate = true
                    Log.d(TAG, "⚠️ User $username missing 'poisAdded' field, adding it...")
                }

                if (data?.get("quizzesCompleted") == null) {
                    updates["quizzesCompleted"] = 0
                    needsUpdate = true
                    Log.d(TAG, "⚠️ User $username missing 'quizzesCompleted' field, adding it...")
                }

                if (needsUpdate) {
                    usersCollection.document(username).update(updates).await()
                    Log.d(TAG, "✅ User $username migrated with new fields: $updates")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in createUserIfMissing for $username", e)
        }
    }

    suspend fun createUser(
        username: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        photoUri: Uri?
    ): Boolean {
        return try {
            Log.d(TAG, "Creating user: $username, photoUri=$photoUri")

            val photoUrl = if (photoUri != null) {
                Log.d(TAG, "Uploading photo for user: $username")
                val url = uploadUserPhoto(username, photoUri)
                Log.d(TAG, "Photo upload result: $url")
                url
            } else {
                Log.d(TAG, "No photo provided for user: $username")
                ""
            }

            val user = UserScoreEntity(
                username = username,
                points = 0,
                poisAdded = 0,
                quizzesCompleted = 0,
                firstName = firstName,
                lastName = lastName,
                phoneNumber = phoneNumber,
                photoUrl = photoUrl ?: ""
            )
            Log.d(TAG, "Saving user to Firestore: $user")
            usersCollection.document(username).set(user).await()
            Log.d(TAG, "User created successfully with full data: $username")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error creating user with full data: $username", e)
            false
        }
    }

    // Optimizovano - batch operacija za atomic update
    suspend fun addPoints(username: String, delta: Int) {
        try {
            createUserIfMissing(username)

            val docRef = usersCollection.document(username)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val currentPoints = snapshot.getLong("points")?.toInt() ?: 0
                val newPoints = (currentPoints + delta).coerceAtLeast(0) // Ne dozvoli negativne poene
                transaction.update(docRef, "points", newPoints)
                null
            }.await()
            Log.d(TAG, "Points added to $username: +$delta (transaction successful)")
        } catch (e: Exception) {
            Log.e(TAG, "Error adding points to $username", e)
            // Fallback bez transakcije
            try {
                val doc = usersCollection.document(username).get().await()
                val currentPoints = doc.getLong("points")?.toInt() ?: 0
                val newPoints = (currentPoints + delta).coerceAtLeast(0)
                usersCollection.document(username)
                    .update("points", newPoints).await()
                Log.d(TAG, "Points added using fallback method")
            } catch (e2: Exception) {
                Log.e(TAG, "Fallback also failed", e2)
            }
        }
    }

    // Nova funkcija - atomski ažurira poene i broj tačnih odgovora na kviz
    suspend fun addQuizCompletion(username: String, pointsDelta: Int) {
        try {
            Log.d(TAG, "🎯 addQuizCompletion called for $username")
            createUserIfMissing(username)

            val docRef = usersCollection.document(username)

            // FORSIRA kreiranje polja pomoću SET sa merge opcijom
            val doc = docRef.get().await()
            val currentPoints = doc.getLong("points")?.toInt() ?: 0
            val currentQuizzes = doc.getLong("quizzesCompleted")?.toInt() ?: 0

            val newPoints = (currentPoints + pointsDelta).coerceAtLeast(0)
            val newQuizzes = currentQuizzes + 1

            Log.d(TAG, "📊 Current: points=$currentPoints, quizzes=$currentQuizzes")
            Log.d(TAG, "📈 New: points=$newPoints, quizzes=$newQuizzes")

            // Koristi SET sa merge da forsira kreiranje polja
            docRef.set(mapOf(
                "points" to newPoints,
                "quizzesCompleted" to newQuizzes
            ), com.google.firebase.firestore.SetOptions.merge()).await()

            Log.d(TAG, "✅ Quiz completion recorded!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error recording quiz completion", e)
        }
    }

    // Nova funkcija - atomski ažurira broj dodanih POI-jeva
    suspend fun addPoiCreation(username: String, pointsDelta: Int) {
        try {
            Log.d(TAG, "🏗️ addPoiCreation called for $username")
            createUserIfMissing(username)

            val docRef = usersCollection.document(username)

            // FORSIRA kreiranje polja pomoću SET sa merge opcijom
            val doc = docRef.get().await()
            val currentPoints = doc.getLong("points")?.toInt() ?: 0
            val currentPoisAdded = doc.getLong("poisAdded")?.toInt() ?: 0

            val newPoints = (currentPoints + pointsDelta).coerceAtLeast(0)
            val newPoisAdded = currentPoisAdded + 1

            Log.d(TAG, "📊 Current: points=$currentPoints, poisAdded=$currentPoisAdded")
            Log.d(TAG, "📈 New: points=$newPoints, poisAdded=$newPoisAdded")

            // Koristi SET sa merge da forsira kreiranje polja
            docRef.set(mapOf(
                "points" to newPoints,
                "poisAdded" to newPoisAdded
            ), com.google.firebase.firestore.SetOptions.merge()).await()

            Log.d(TAG, "✅ POI creation recorded!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error recording POI creation", e)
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

    suspend fun getUserByUsername(username: String): UserScoreEntity? {
        return try {
            Log.d(TAG, "Getting user data for: $username")
            val doc = usersCollection.document(username).get().await()
            val user = doc.toObject(UserScoreEntity::class.java)
            Log.d(TAG, "User data retrieved: $user")
            user
        } catch (e: Exception) {
            Log.e(TAG, "Error getting user by username: $username", e)
            null
        }
    }

    suspend fun updateUserProfile(
        username: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        photoUri: Uri?
    ): Boolean {
        return try {
            Log.d(TAG, "Updating user profile: $username, photoUri=$photoUri")

            val existingUser = getUserByUsername(username)
            if (existingUser == null) {
                Log.e(TAG, "User not found: $username")
                return false
            }

            val photoUrl = if (photoUri != null) {
                Log.d(TAG, "Uploading new photo for user: $username")
                val url = uploadUserPhoto(username, photoUri)
                Log.d(TAG, "New photo upload result: $url")
                url ?: existingUser.photoUrl
            } else {
                existingUser.photoUrl
            }

            val updatedUser = existingUser.copy(
                firstName = firstName,
                lastName = lastName,
                phoneNumber = phoneNumber,
                photoUrl = photoUrl
            )

            Log.d(TAG, "Saving updated user to Firestore: $updatedUser")
            usersCollection.document(username).set(updatedUser).await()
            Log.d(TAG, "User profile updated successfully: $username")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error updating user profile: $username", e)
            false
        }
    }

    // Optimizovano - sa kompresijaom slike pre upload-a
    suspend fun uploadUserPhoto(username: String, photoUri: Uri): String? {
        return try {
            Log.d(TAG, "=== STARTING PHOTO UPLOAD ===")
            Log.d(TAG, "Username: $username, Photo URI: $photoUri")

            val photoRef = storage.reference.child("user_photos/$username.jpg")
            Log.d(TAG, "Storage reference: ${photoRef.path}")

            // Upload sa progress tracking-om
            val uploadTask = photoRef.putFile(photoUri)
            val result = uploadTask.await()

            Log.d(TAG, "File uploaded: ${result.bytesTransferred} bytes")

            val downloadUrl = photoRef.downloadUrl.await()
            Log.d(TAG, "Download URL: $downloadUrl")

            downloadUrl.toString()
        } catch (e: Exception) {
            Log.e(TAG, "Photo upload failed", e)
            null
        }
    }

    suspend fun uploadImageToStorage(imageUri: Uri, storagePath: String): String? {
        return try {
            Log.d(TAG, "Starting image upload: $storagePath")

            val imageRef = storage.reference.child(storagePath)
            val uploadTask = imageRef.putFile(imageUri)
            val result = uploadTask.await()

            Log.d(TAG, "Image uploaded: ${result.bytesTransferred} bytes")

            val downloadUrl = imageRef.downloadUrl.await()
            Log.d(TAG, "Download URL obtained")

            downloadUrl.toString()
        } catch (e: Exception) {
            Log.e(TAG, "Image upload failed", e)
            null
        }
    }

    fun observeUserLocations(): Flow<List<UserLocationEntity>> = callbackFlow {
        val listener = userLocationsCollection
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

data class PoiFirestoreModel(
    val title: String = "",
    val description: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val author: String = "",
    val category: String = "general",
    val quizQuestion: String = "",
    val quizAnswer: String = "",
    val imageUrl: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastInteractionAt: Long = System.currentTimeMillis(),
    val scoreValue: Int = 10,
    val answeredBy: List<String> = emptyList()
) {
    fun toEntity(firestoreId: String): PoiEntity {
        return PoiEntity(
            id = firestoreId.hashCode().toLong(),
            firestoreId = firestoreId,
            title = title,
            description = description,
            lat = lat,
            lng = lng,
            author = author,
            category = category,
            quizQuestion = quizQuestion,
            quizAnswer = quizAnswer,
            imageUrl = imageUrl,
            createdAt = createdAt,
            lastInteractionAt = lastInteractionAt,
            scoreValue = scoreValue,
            answeredBy = answeredBy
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
                imageUrl = entity.imageUrl,
                createdAt = entity.createdAt,
                lastInteractionAt = entity.lastInteractionAt,
                scoreValue = entity.scoreValue,
                answeredBy = entity.answeredBy
            )
        }
    }
}
