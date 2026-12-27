package com.example.cityslagalica.viewmodel

import android.content.Context
import android.location.Location
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.*
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.PrivateProfile
import com.example.cityslagalica.data.QuizResult
import com.example.cityslagalica.data.Repository
import com.example.cityslagalica.data.UserScoreEntity
import com.example.cityslagalica.location.LocationTracker
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.withinRadius
import com.example.cityslagalica.worker.LocationTrackingWorker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

sealed interface Session {
    /** Korisnik je prijavljen od ranije, a profil još nije učitan. */
    data object Loading : Session
    data object SignedOut : Session
    /** Nalog postoji, ali registracija nije završena. */
    data object NeedsProfile : Session
    data class Ready(val user: UserScoreEntity) : Session
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AppViewModel(private val context: Context) : ViewModel() {
    private val repo = Repository.get(context)
    private val auth = FirebaseAuth.getInstance()
    private val workManager = WorkManager.getInstance(context)

    companion object {
        private const val TAG = "AppViewModel"
        private const val LOCATION_WORK_NAME = "location_tracking_work"
    }

    // Current user ID
    private val _currentUid = MutableStateFlow(auth.currentUser?.uid)
    val currentUid: StateFlow<String?> = _currentUid.asStateFlow()

    // Posle prijave ostaje SignedOut dok se ne sazna da li profil postoji, da ekran za prijavu ne bi treperio
    val session: StateFlow<Session> = currentUid
        .flatMapLatest { uid ->
            if (uid == null) flowOf(Session.SignedOut)
            else repo.observeUser(uid).map { user -> user?.let(Session::Ready) ?: Session.NeedsProfile }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            if (auth.currentUser == null) Session.SignedOut else Session.Loading
        )

    // Ime, prezime i telefon prijavljenog korisnika
    val privateProfile: StateFlow<PrivateProfile?> = currentUid
        .flatMapLatest { uid -> if (uid == null) flowOf(null) else repo.observePrivateProfile(uid) }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    // Location permission
    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    // Notification permission
    private val _hasNotificationPermission = MutableStateFlow(false)
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    // User location
    private val _myLocation = MutableStateFlow<Location?>(null)
    val myLocation: StateFlow<Location?> = _myLocation.asStateFlow()

    // Filters
    private val _radiusMeters = MutableStateFlow(10000.0) // Povećano sa 1000m na 10km za bolju vidljivost u drugim gradovima
    val radiusMeters: StateFlow<Double> = _radiusMeters.asStateFlow()

    private val _filterAuthor = MutableStateFlow("")
    val filterAuthor: StateFlow<String> = _filterAuthor.asStateFlow()

    private val _filterCategory = MutableStateFlow("")
    val filterCategory: StateFlow<String> = _filterCategory.asStateFlow()

    private val _filterTitle = MutableStateFlow("")
    val filterTitle: StateFlow<String> = _filterTitle.asStateFlow()

    private val _filterDescription = MutableStateFlow("")
    val filterDescription: StateFlow<String> = _filterDescription.asStateFlow()

    private val _filterDateFrom = MutableStateFlow<Long?>(null)
    val filterDateFrom: StateFlow<Long?> = _filterDateFrom.asStateFlow()

    private val _filterDateTo = MutableStateFlow<Long?>(null)
    val filterDateTo: StateFlow<Long?> = _filterDateTo.asStateFlow()

    private val _filterByLastInteraction = MutableStateFlow(false)
    val filterByLastInteraction: StateFlow<Boolean> = _filterByLastInteraction.asStateFlow()

    // Leaderboard filteri
    private val _filterUsername = MutableStateFlow("")
    val filterUsername: StateFlow<String> = _filterUsername.asStateFlow()

    private val _filterMinPoints = MutableStateFlow(0)
    val filterMinPoints: StateFlow<Int> = _filterMinPoints.asStateFlow()

    private val _leaderboardRadiusMeters = MutableStateFlow(10000.0)
    val leaderboardRadiusMeters: StateFlow<Double> = _leaderboardRadiusMeters.asStateFlow()

    // Tracking notified POIs to avoid spam
    private val notifiedPois = mutableSetOf<String>()

    private var locationJob: Job? = null
    private var proximityJob: Job? = null

    // Dijalog za notifikacije prikazujemo samo jednom po pokretanju
    var notificationPromptShown = false

    // Firestore gasi listener kad se korisnik odjavi, pa ga pri svakoj prijavi pokrećemo ponovo
    private fun <T> whileSignedIn(source: () -> Flow<List<T>>): Flow<List<T>> =
        currentUid.flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else source() }

    // All POIs from Firestore
    val allPois: StateFlow<List<PoiEntity>> = whileSignedIn { repo.observePois() }
        .catch { e ->
            Log.e(TAG, "Error observing POIs", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // User locations from Firestore
    val userLocations: StateFlow<List<com.example.cityslagalica.data.UserLocationEntity>> = whileSignedIn { repo.observeUserLocations() }
        .catch { e ->
            Log.e(TAG, "Error observing user locations", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Unique authors from all POIs - optimizovano sa distinctUntilChanged
    val uniqueAuthors: StateFlow<List<String>> = allPois
        .map { pois -> pois.map { it.author }.distinct().sorted() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Unique categories from all POIs - optimizovano sa distinctUntilChanged
    val uniqueCategories: StateFlow<List<String>> = allPois
        .map { pois -> pois.map { it.category }.distinct().sorted() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Optimizovano filtriranje - nested combine za više od 5 flow-ova
    val filteredPois: StateFlow<List<PoiEntity>> = allPois.combine(myLocation) { pois, loc ->
        pois to loc
    }.combine(radiusMeters) { (pois, loc), radius ->
        Triple(pois, loc, radius)
    }.combine(filterAuthor.debounce(300)) { triple, author ->
        listOf(triple.first, triple.second, triple.third, author)
    }.combine(filterCategory.debounce(300)) { list, category ->
        list + category
    }.combine(filterTitle.debounce(300)) { list, title ->
        list + title
    }.combine(filterDescription.debounce(300)) { list, description ->
        list + description
    }.combine(filterDateFrom) { list, dateFrom ->
        list + dateFrom
    }.combine(filterDateTo) { list, dateTo ->
        list + dateTo
    }.combine(filterByLastInteraction) { list, byLastInteraction ->
        @Suppress("UNCHECKED_CAST")
        val pois = list[0] as List<PoiEntity>
        val loc = list[1] as Location?
        val radius = list[2] as Double
        val author = list[3] as String
        val category = list[4] as String
        val title = list[5] as String
        val description = list[6] as String
        val dateFrom = list[7] as Long?
        val dateTo = list[8] as Long?

        if (pois.isEmpty()) return@combine emptyList()

        try {
            val center = loc?.let { GeoPoint(it.latitude, it.longitude) }

            pois.filter { poi ->
                // Filter by author
                if (author.isNotBlank() && poi.author != author) {
                    return@filter false
                }

                // Filter by radius (samo ako je aktiviran mali radius)
                if (radius <= 1000.0 && center != null) {
                    if (!withinRadius(center, GeoPoint(poi.lat, poi.lng), radius)) {
                        return@filter false
                    }
                }

                // Filter by category
                if (category.isNotBlank() && poi.category != category) {
                    return@filter false
                }

                // Filter by title
                if (title.isNotBlank() && !poi.title.contains(title, ignoreCase = true)) {
                    return@filter false
                }

                // Filter by description
                if (description.isNotBlank() && !poi.description.contains(description, ignoreCase = true)) {
                    return@filter false
                }

                // Filter by date range
                val dateToCheck = if (byLastInteraction) poi.lastInteractionAt else poi.createdAt
                if (dateFrom != null && dateToCheck < dateFrom) {
                    return@filter false
                }
                if (dateTo != null && dateToCheck > dateTo) {
                    return@filter false
                }

                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error filtering POIs", e)
            pois
        }
    }
        .distinctUntilChanged() // Ne emituj ako se lista nije promenila
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Leaderboard from Firestore
    val leaderboard: StateFlow<List<UserScoreEntity>> = whileSignedIn { repo.observeLeaderboard() }
        .catch { e ->
            Log.e(TAG, "Error observing leaderboard", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Optimizovano filtriranje leaderboard-a
    val filteredLeaderboard: StateFlow<List<UserScoreEntity>> = combine(
        leaderboard,
        myLocation,
        leaderboardRadiusMeters,
        filterUsername.debounce(300),
        filterMinPoints
    ) { users, loc, radius, username, minPoints ->

        if (users.isEmpty()) return@combine emptyList()

        try {
            users.filter { user ->
                // Filter by username
                if (username.isNotBlank() && !user.username.contains(username, ignoreCase = true)) {
                    return@filter false
                }

                // Filter by minimum points
                if (user.points < minPoints) {
                    return@filter false
                }

                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error filtering leaderboard", e)
            users
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        auth.addAuthStateListener { _currentUid.value = it.currentUser?.uid }

        // Automatski šalji lokaciju u Firestore svaki put kada se promeni
        viewModelScope.launch {
            combine(myLocation.filterNotNull(), session) { location, _ -> location }
                .debounce(3000) // Čekaj 3 sekunde između slanja da ne spamujemo
                .collect { location ->
                    try {
                        val currentUser = auth.currentUser
                        if (currentUser != null && _hasLocationPermission.value) {
                            sendLocationToFirestore(location)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error sending location to Firestore", e)
                    }
                }
        }
    }

    private suspend fun sendLocationToFirestore(location: Location) {
        try {
            val user = auth.currentUser ?: return
            val uid = user.uid
            val usernameForDisplay = (session.value as? Session.Ready)?.user?.username ?: return
            val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()

            val locationData = hashMapOf(
                "userId" to uid, // canonical ID
                "username" to usernameForDisplay, // for prikaz
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "timestamp" to System.currentTimeMillis(),
                "accuracy" to location.accuracy.toDouble()
            )

            firestore.collection("user_locations")
                .document(uid)
                .set(locationData)
                .addOnSuccessListener {
                    Log.d(TAG, "✅ Location sent to Firestore: $uid at ${location.latitude}, ${location.longitude}")
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "❌ Failed to send location to Firestore", e)
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error in sendLocationToFirestore", e)
        }
    }

    // Authentication methods
    fun signIn(email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                auth.signInWithEmailAndPassword(email, password).await()
                awaitSession { it is Session.Ready || it is Session.NeedsProfile }
                onResult(true, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error signing in", e)
                onResult(false, e.message ?: "Greška pri prijavljivanju")
            }
        }
    }

    fun signUp(
        email: String,
        password: String,
        username: String,
        details: PrivateProfile,
        photoUri: Uri?,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                auth.createUserWithEmailAndPassword(email, password).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error signing up", e)
                onResult(false, e.message ?: "Greška pri registraciji")
                return@launch
            }
            createProfile(username, details, photoUri, onResult)
        }
    }

    /** Ako ne uspe (npr. ime je zauzeto), nalog ostaje i korisnik pokušava ponovo na ekranu za dovršavanje profila. */
    fun createProfile(
        username: String,
        details: PrivateProfile,
        photoUri: Uri?,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repo.createProfile(username, details)
                awaitSession { it is Session.Ready }
                onResult(true, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error creating profile", e)
                onResult(false, errorText(e, "Profil nije sačuvan. Proverite internet i pokušajte ponovo."))
                return@launch
            }
            // Slika nije obavezna: ako slanje ne uspe, korisnik je dodaje kasnije kroz izmenu profila
            val uid = auth.currentUser?.uid
            if (photoUri != null && uid != null) {
                runCatching { repo.updateProfile(uid, details = null, photoUri) }
                    .onFailure { Log.e(TAG, "Error uploading user photo", it) }
            }
        }
    }

    private suspend fun awaitSession(condition: (Session) -> Boolean) {
        withTimeoutOrNull(15_000) { session.first(condition) }
            ?: throw IllegalStateException("Profil se ne učitava. Proverite internet i pokušajte ponovo.")
    }

    // Funkcije na serveru vraćaju poruku za korisnika samo uz ove greške
    private fun errorText(e: Exception, fallback: String): String = when {
        e is IllegalStateException -> e.message
        e is FirebaseFunctionsException && e.code in listOf(
            FirebaseFunctionsException.Code.ALREADY_EXISTS,
            FirebaseFunctionsException.Code.INVALID_ARGUMENT
        ) -> e.message
        else -> null
    } ?: fallback

    fun signOut() {
        viewModelScope.launch {
            // Lokacija mora da se obriše pre odjave, posle nje više nemamo pravo upisa
            auth.currentUser?.uid?.let { uid ->
                withTimeoutOrNull(3000) {
                    runCatching {
                        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection("user_locations").document(uid).delete().await()
                    }.onFailure { Log.e(TAG, "Failed to remove user location from Firestore", it) }
                }
            }

            auth.signOut()
            workManager.cancelUniqueWork(LOCATION_WORK_NAME)

            repo.clearLastSavedLocation()
            notifiedPois.clear()
        }
    }

    fun resetPassword(email: String, onResult: (Boolean, String?) -> Unit) {
        try {
            auth.sendPasswordResetEmail(email)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        onResult(true, null)
                    } else {
                        onResult(false, task.exception?.message ?: "Greška pri slanju emaila")
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error resetting password", e)
            onResult(false, e.message ?: "Greška pri slanju emaila")
        }
    }

    // Location methods
    fun onLocationPermissionResult(granted: Boolean) {
        _hasLocationPermission.value = granted
        if (granted) startLocationUpdates()
    }

    private fun startLocationUpdates() {
        if (locationJob?.isActive == true) return
        try {
            val tracker = LocationTracker(context)
            locationJob = viewModelScope.launch {
                try {
                    tracker.observe()
                        .catch { e ->
                            Log.e(TAG, "Error observing location", e)
                        }
                        .collect { location ->
                            _myLocation.value = location
                            // Sačuvaj poslednju lokaciju kada se promeni
                            location?.let {
                                launch(Dispatchers.IO) {
                                    repo.saveLastLocation(it.latitude, it.longitude)
                                }
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Error in location updates", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting location updates", e)
        }
    }

    // Funkcija za dobijanje poslednje sačuvane lokacije
    suspend fun getLastSavedLocation(): Pair<Double, Double>? {
        return try {
            repo.getLastLocation()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting last saved location", e)
            null
        }
    }

    // Notification methods
    fun onNotificationPermissionResult(granted: Boolean) {
        _hasNotificationPermission.value = granted
        if (granted) {
            // 15 minuta je najkraći period koji WorkManager dozvoljava
            val workRequest = PeriodicWorkRequestBuilder<LocationTrackingWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            workManager.enqueueUniquePeriodicWork(
                LOCATION_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )

            // Pokreni instant proveru blizine POI-eva
            startProximityChecks()
        } else {
            // Cancel the work if permission is revoked
            workManager.cancelUniqueWork(LOCATION_WORK_NAME)
        }
    }

    // Instant proximity checks - aktivno prati lokaciju i šalje notifikacije
    private fun startProximityChecks() {
        if (proximityJob?.isActive == true) return
        proximityJob = viewModelScope.launch {
            combine(myLocation, allPois) { location, pois ->
                location to pois
            }
                .debounce(2000) // Provera na svake 2 sekunde umesto konstantno
                .collect { (location, pois) ->
                    if (location != null && _hasNotificationPermission.value) {
                        checkProximityAndNotify(location, pois)
                    }
                }
        }
    }

    private fun checkProximityAndNotify(location: Location, pois: List<PoiEntity>) {
        try {
            val userPos = GeoPoint(location.latitude, location.longitude)

            // Optimizacija: prvo filtriraj bliske POI-eve pa tek onda procesuj
            val nearbyPois = pois.filter { poi ->
                val distance = com.example.cityslagalica.util.distanceMeters(
                    userPos,
                    GeoPoint(poi.lat, poi.lng)
                )
                distance <= 150.0 // Malo veći radius za pre-filtering
            }

            nearbyPois.forEach { poi ->
                val poiPos = GeoPoint(poi.lat, poi.lng)
                val distance = com.example.cityslagalica.util.distanceMeters(userPos, poiPos)

                // Ako je POI blizu (<100m) i nije već notifikovan
                if (distance <= 100.0 && !notifiedPois.contains(poi.firestoreId)) {
                    Log.d(TAG, "POI '${poi.title}' is nearby! Sending notification...")

                    // Pošalji notifikaciju
                    com.example.cityslagalica.notification.NotificationHelper.showPoiProximityNotification(
                        context,
                        poi.title,
                        distance.toInt(),
                        poi.firestoreId.hashCode()
                    )

                    notifiedPois.add(poi.firestoreId)
                }

                // Ako se korisnik udaljio, ukloni iz notifikovanih
                if (distance > 150.0) {
                    notifiedPois.remove(poi.firestoreId)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking proximity", e)
        }
    }

    // Filter methods
    fun updateRadius(radius: Double) { _radiusMeters.value = radius }
    fun updateFilterAuthor(author: String) { _filterAuthor.value = author }
    fun updateFilterCategory(category: String) { _filterCategory.value = category }
    fun updateFilterTitle(title: String) { _filterTitle.value = title }
    fun updateFilterDescription(description: String) { _filterDescription.value = description }
    fun updateFilterDateFrom(dateFrom: Long?) { _filterDateFrom.value = dateFrom }
    fun updateFilterDateTo(dateTo: Long?) { _filterDateTo.value = dateTo }
    fun toggleFilterByLastInteraction() { _filterByLastInteraction.value = !_filterByLastInteraction.value }

    // Leaderboard filter methods
    fun updateFilterUsername(username: String) { _filterUsername.value = username }
    fun updateFilterMinPoints(minPoints: Int) { _filterMinPoints.value = minPoints }
    fun updateLeaderboardRadius(radius: Double) { _leaderboardRadiusMeters.value = radius }

    // POI methods
    fun addPoi(
        title: String,
        description: String,
        lat: Double,
        lng: Double,
        category: String,
        question: String,
        answer: String,
        imageUri: Uri? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            try {
                val uid = auth.currentUser?.uid ?: return@launch
                val imageUrl = try {
                    imageUri?.let { repo.uploadPoiImage(uid, it) }.orEmpty()
                } catch (e: Exception) {
                    Log.e(TAG, "Error uploading POI image", e)
                    onResult(false, "Slanje fotografije nije uspelo. Pokušajte ponovo ili uklonite fotografiju.")
                    return@launch
                }

                val poi = PoiEntity(
                    title = title.trim(),
                    description = description.trim(),
                    lat = lat,
                    lng = lng,
                    category = category.trim().ifBlank { "opšte" },
                    quizQuestion = question.trim(),
                    imageUrl = imageUrl
                )
                repo.addPoi(poi, quizAnswer = answer.trim())

                onResult(true, null)
            } catch (e: Exception) {
                Log.e(TAG, "Error adding POI", e)
                onResult(false, errorText(e, "Lokacija nije dodata. Proverite internet i pokušajte ponovo."))
            }
        }
    }

    fun answerQuiz(firestoreId: String, answer: String, onResult: (QuizResult) -> Unit) {
        viewModelScope.launch {
            onResult(repo.answerQuiz(firestoreId, answer))
        }
    }

    fun updateProfile(details: PrivateProfile, photoUri: Uri?, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val uid = auth.currentUser?.uid ?: return@launch
                repo.updateProfile(uid, details, photoUri)
                onResult(true, null)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating profile", e)
                onResult(false, "Greška pri ažuriranju profila")
            }
        }
    }

    // Instant notification for new POIs
    private fun notifyNewPoi(poi: PoiEntity) {
        try {
            // Check if the user is within the radius
            val userLocation = myLocation.value
            val center = userLocation?.let { GeoPoint(it.latitude, it.longitude) }
            val inRadius = center?.let { withinRadius(it, GeoPoint(poi.lat, poi.lng), radiusMeters.value) } ?: false

            if (inRadius) {
                // Check if the user has not been notified about this POI yet
                if (!notifiedPois.contains(poi.firestoreId)) {
                    Log.d(TAG, "New POI nearby: ${poi.title} by ${poi.author}")

                    // Pošalji notifikaciju
                    com.example.cityslagalica.notification.NotificationHelper.showPoiProximityNotification(
                        context,
                        poi.title,
                        com.example.cityslagalica.util.distanceMeters(
                            center!!,
                            GeoPoint(poi.lat, poi.lng)
                        ).toInt(),
                        poi.firestoreId.hashCode()
                    )

                    // Add the POI to the notified set
                    notifiedPois.add(poi.firestoreId)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in instant notification", e)
        }
    }

    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "ViewModel cleared")
    }
}

class AppViewModelFactory(private val appContext: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return AppViewModel(appContext) as T
    }
}
