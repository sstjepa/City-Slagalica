package com.example.cityslagalica.data

import android.net.Uri
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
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

    fun observeLeaderboard(): Flow<List<UserScoreEntity>> = callbackFlow {
        val listener = usersCollection
            .orderBy("points", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing leaderboard", error)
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

    suspend fun addPoints(username: String, delta: Int) {
        try {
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

    suspend fun uploadUserPhoto(username: String, photoUri: Uri): String? {
        return try {
            Log.d(TAG, "=== STARTING PHOTO UPLOAD ===")
            Log.d(TAG, "Username: $username")
            Log.d(TAG, "Photo URI: $photoUri")
            Log.d(TAG, "URI scheme: ${photoUri.scheme}")
            Log.d(TAG, "URI path: ${photoUri.path}")

            try {
                storage.reference
                Log.d(TAG, "Firebase Storage is initialized")
            } catch (e: Exception) {
                Log.e(TAG, "Firebase Storage NOT initialized!", e)
                throw e
            }

            val photoRef = storage.reference.child("user_photos/$username.jpg")
            Log.d(TAG, "Storage reference created: ${photoRef.path}")
            Log.d(TAG, "Storage bucket: ${photoRef.bucket}")

            Log.d(TAG, "Starting file upload...")
            val uploadTask = photoRef.putFile(photoUri)

            uploadTask.addOnProgressListener { taskSnapshot ->
                val progress = (100.0 * taskSnapshot.bytesTransferred / taskSnapshot.totalByteCount)
                Log.d(TAG, "Upload progress: ${progress.toInt()}%")
            }.addOnFailureListener { exception ->
                Log.e(TAG, "Upload failed in listener", exception)
            }

            val result = uploadTask.await()
            Log.d(TAG, "File uploaded successfully!")
            Log.d(TAG, "Upload result: bytesTransferred=${result.bytesTransferred}, totalByteCount=${result.totalByteCount}")

            Log.d(TAG, "Getting download URL...")
            val downloadUrl = photoRef.downloadUrl.await()
            Log.d(TAG, "Download URL obtained: $downloadUrl")

            Log.d(TAG, "=== PHOTO UPLOAD COMPLETED SUCCESSFULLY ===")
            downloadUrl.toString()
        } catch (e: com.google.firebase.storage.StorageException) {
            Log.e(TAG, "=== FIREBASE STORAGE EXCEPTION ===")
            Log.e(TAG, "Error code: ${e.errorCode}")
            Log.e(TAG, "HTTP result code: ${e.httpResultCode}")
            Log.e(TAG, "Error message: ${e.message}")
            Log.e(TAG, "Cause: ${e.cause}")
            e.printStackTrace()
            null
        } catch (e: Exception) {
            Log.e(TAG, "=== GENERAL EXCEPTION DURING UPLOAD ===")
            Log.e(TAG, "Exception type: ${e.javaClass.name}")
            Log.e(TAG, "Error message: ${e.message}")
            Log.e(TAG, "Stack trace:", e)
            e.printStackTrace()
            null
        }
    }

    suspend fun uploadImageToStorage(imageUri: Uri, storagePath: String): String? {
        return try {
            Log.d(TAG, "=== STARTING POI IMAGE UPLOAD ===")
            Log.d(TAG, "Image URI: $imageUri")
            Log.d(TAG, "URI scheme: ${imageUri.scheme}")
            Log.d(TAG, "URI path: ${imageUri.path}")
            Log.d(TAG, "Storage path: $storagePath")

            try {
                storage.reference
                Log.d(TAG, "Firebase Storage is initialized")
            } catch (e: Exception) {
                Log.e(TAG, "Firebase Storage NOT initialized!", e)
                throw e
            }

            val imageRef = storage.reference.child(storagePath)
            Log.d(TAG, "Storage reference created: ${imageRef.path}")
            Log.d(TAG, "Storage bucket: ${imageRef.bucket}")

            Log.d(TAG, "Starting image upload...")
            val uploadTask = imageRef.putFile(imageUri)

            uploadTask.addOnProgressListener { taskSnapshot ->
                val progress = (100.0 * taskSnapshot.bytesTransferred / taskSnapshot.totalByteCount)
                Log.d(TAG, "Upload progress: ${progress.toInt()}%")
            }.addOnFailureListener { exception ->
                Log.e(TAG, "Upload failed in listener", exception)
            }

            val result = uploadTask.await()
            Log.d(TAG, "Image uploaded successfully!")
            Log.d(TAG, "Upload result: bytesTransferred=${result.bytesTransferred}, totalByteCount=${result.totalByteCount}")

            Log.d(TAG, "Getting download URL...")
            val downloadUrl = imageRef.downloadUrl.await()
            Log.d(TAG, "Download URL obtained: $downloadUrl")

            Log.d(TAG, "=== POI IMAGE UPLOAD COMPLETED SUCCESSFULLY ===")
            downloadUrl.toString()
        } catch (e: com.google.firebase.storage.StorageException) {
            Log.e(TAG, "=== FIREBASE STORAGE EXCEPTION ===")
            Log.e(TAG, "Error code: ${e.errorCode}")
            Log.e(TAG, "HTTP result code: ${e.httpResultCode}")
            Log.e(TAG, "Error message: ${e.message}")
            Log.e(TAG, "Cause: ${e.cause}")
            e.printStackTrace()
            null
        } catch (e: Exception) {
            Log.e(TAG, "=== GENERAL EXCEPTION DURING UPLOAD ===")
            Log.e(TAG, "Exception type: ${e.javaClass.name}")
            Log.e(TAG, "Error message: ${e.message}")
            Log.e(TAG, "Stack trace:", e)
            e.printStackTrace()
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
                        val userId = doc.getString("userId") ?: ""
                        val latitude = doc.getDouble("latitude") ?: 0.0
                        val longitude = doc.getDouble("longitude") ?: 0.0
                        val timestamp = doc.getLong("timestamp") ?: 0L
                        val accuracy = doc.getDouble("accuracy")?.toFloat() ?: 0f

                        // Skip old locations (older than 5 minutes)
                        if (System.currentTimeMillis() - timestamp > 5 * 60 * 1000) {
                            return@mapNotNull null
                        }

                        UserLocationEntity(
                            userId = userId,
                            username = doc.id, // Document ID is the user ID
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
