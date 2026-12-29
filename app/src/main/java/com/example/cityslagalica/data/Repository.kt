// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

import android.content.Context
import android.location.Location
import android.net.Uri
import android.util.Log
import com.example.cityslagalica.util.compressPhoto
import com.example.cityslagalica.util.encodePreview
import com.example.cityslagalica.util.encodeThumb
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await

private const val TAG = "Repository"

/** Funkcije iz functions/index.js. */
enum class ServerFunction(val id: String) {
    CREATE_PROFILE("createProfile"),
    ADD_POI("addPoi"),
    ANSWER_QUIZ("answerQuiz"),
    DELETE_ACCOUNT("deleteAccount")
}

/** Podaci na serveru. Poene, mesta i korisnička imena upisuju samo funkcije, vidi docs/BACKEND.md. */
class Repository(private val context: Context) {
    private val db = FirebaseFirestore.getInstance()
    private val users = db.collection("users")
    private val locations = db.collection("user_locations")
    private val functions = FirebaseFunctions.getInstance("europe-west1")
    private val storage = FirebaseStorage.getInstance().apply {
        maxUploadRetryTimeMillis = 30_000 // podrazumevano je 10 minuta
    }

    // Jedan po jedan, da novija lista ne bi stigla pre starije
    private val parser = Dispatchers.Default.limitedParallelism(1).asExecutor()

    /**
     * Dokument koji ne može da se pročita se preskače, a kad server odbije upit lista je prazna.
     * Čitaju se samo dokumenti koji su se promenili, van glavne niti: jedan tuđi odgovor ne sme da košta kao ceo grad.
     */
    private inline fun <reified T : Any> observe(query: Query): Flow<List<T>> = callbackFlow {
        val parsed = HashMap<String, T?>()
        val listener = query.addSnapshotListener(parser) { snapshot, error ->
            if (error != null) Log.e(TAG, "Error observing ${T::class.java.simpleName}", error)
            snapshot?.documentChanges.orEmpty().forEach { change ->
                val doc = change.document
                if (change.type == DocumentChange.Type.REMOVED) parsed.remove(doc.id)
                else parsed[doc.id] = runCatching { doc.toObject(T::class.java) }
                    .onFailure { Log.e(TAG, "Error parsing ${doc.reference.path}", it) }.getOrNull()
            }
            trySend(snapshot?.documents.orEmpty().mapNotNull { parsed[it.id] })
        }
        awaitClose { listener.remove() }
    }

    fun observePois() = observe<PoiEntity>(db.collection("pois").orderBy("createdAt", Query.Direction.DESCENDING))

    fun observeLeaderboard() = observe<UserScoreEntity>(users.orderBy("points", Query.Direction.DESCENDING).limit(20))

    // Bez uslova bi svako otvaranje mape čitalo i lokacije svih koji su ikad koristili aplikaciju
    fun observeLocations() = observe<UserLocationEntity>(
        locations.whereGreaterThan("timestamp", System.currentTimeMillis() - LOCATION_LIFETIME_MS)
    )

    /** null znači da je server potvrdio da profil ne postoji. Dok se to ne zna (npr. nema interneta), ne šalje ništa. */
    fun observeUser(uid: String): Flow<UserScoreEntity?> = callbackFlow {
        val listener = users.document(uid).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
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
        val listener = privateProfile(uid).addSnapshotListener { snapshot, _ ->
            trySend(snapshot?.toObject(PrivateProfile::class.java))
        }
        awaitClose { listener.remove() }
    }

    private fun privateProfile(uid: String) = users.document(uid).collection("private").document("profile")

    private suspend fun call(function: ServerFunction, vararg data: Pair<String, Any>): Any? =
        functions.getHttpsCallable(function.id).call(mapOf(*data)).await().data

    // Prazan zahtev: server ga odbija i ništa ne upisuje, ali se funkcija pokrene
    suspend fun wakeUp(function: ServerFunction) {
        runCatching { call(function) }
    }

    suspend fun createProfile(username: String, details: PrivateProfile) {
        call(
            ServerFunction.CREATE_PROFILE,
            "username" to username,
            "firstName" to details.firstName,
            "lastName" to details.lastName,
            "phoneNumber" to details.phoneNumber
        )
    }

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
            "thumbUrl" to poi.thumbUrl,
            "imagePreview" to poi.imagePreview
        )
    }

    suspend fun answerQuiz(poiId: String, answer: String): QuizResult = try {
        val response = call(ServerFunction.ANSWER_QUIZ, "poiId" to poiId, "answer" to answer) as Map<*, *>
        QuizResult.valueOf(response["result"] as String)
    } catch (e: Exception) {
        Log.e(TAG, "Error answering quiz", e)
        QuizResult.ERROR
    }

    suspend fun deleteAccount() {
        call(ServerFunction.DELETE_ACCOUNT, "confirm" to true)
    }

    // Na ovom telefonu se vidi odmah. Bez interneta čeka, pa se pošalje kad se veza vrati
    suspend fun updateDetails(uid: String, details: PrivateProfile) {
        privateProfile(uid).set(details).await()
    }

    suspend fun updatePhoto(uid: String, photo: Uri) {
        val url = upload("user_photos/$uid/profile.jpg", compressPhoto(context, photo))
        users.document(uid).update("photoUrl", url).await()
    }

    /** Vraća adresu fotografije, adresu umanjene i mutan pregled. */
    suspend fun uploadPoiImage(uid: String, photo: Uri): Triple<String, String, String> = coroutineScope {
        val jpeg = compressPhoto(context, photo)
        val path = "poi_photos/$uid/${System.currentTimeMillis()}"
        val thumb = async { upload("${path}_small.jpg", encodeThumb(jpeg)) }
        Triple(upload("$path.jpg", jpeg), thumb.await(), encodePreview(jpeg))
    }

    private suspend fun upload(path: String, jpeg: ByteArray): String {
        val photo = storage.reference.child(path)
        photo.putBytes(jpeg, StorageMetadata.Builder().setContentType("image/jpeg").build()).await()
        return photo.downloadUrl.await().toString()
    }

    fun shareLocation(user: UserScoreEntity, location: Location): Task<Void> = locations.document(user.uid).set(
        UserLocationEntity(
            user.uid, user.username, location.latitude, location.longitude, System.currentTimeMillis(), location.accuracy
        )
    )

    suspend fun deleteLocation(uid: String) {
        locations.document(uid).delete().await()
    }
}
