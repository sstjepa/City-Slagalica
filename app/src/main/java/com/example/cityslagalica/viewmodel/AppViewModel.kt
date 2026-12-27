package com.example.cityslagalica.viewmodel

import android.content.Context
import android.location.Location
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.*
import com.example.cityslagalica.data.GoogleSignIn
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.PrivateProfile
import com.example.cityslagalica.data.QuizResult
import com.example.cityslagalica.data.Repository
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.data.UserScoreEntity
import com.example.cityslagalica.location.LocationTracker
import com.example.cityslagalica.notification.NotificationHelper
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.PoiFilter
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.util.formatDistance
import com.example.cityslagalica.worker.LocationTrackingWorker
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.functions.FirebaseFunctionsException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

sealed interface Session {
    /** Korisnik je prijavljen od ranije, a profil još nije učitan. */
    data object Loading : Session
    data object SignedOut : Session
    /** Nalog postoji, ali registracija nije završena. */
    data object NeedsProfile : Session
    data class Ready(val user: UserScoreEntity) : Session
}

/** Red u listi mesta. [distance] je tekst, pa se red menja tek kad se promeni ono što piše u njemu. */
@Immutable
data class NearbyPlace(val poi: PoiEntity, val distance: String?)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AppViewModel(private val context: Context) : ViewModel() {
    private val repo = Repository.get(context)
    private val auth = FirebaseAuth.getInstance()
    private val google = GoogleSignIn(context)
    private val workManager = WorkManager.getInstance(context)

    companion object {
        private const val TAG = "AppViewModel"
        private const val LOCATION_WORK_NAME = "location_tracking_work"
    }

    // Current user ID
    private val _currentUid = MutableStateFlow(auth.currentUser?.uid)
    val currentUid: StateFlow<String?> = _currentUid.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    // Posle prijave ostaje SignedOut dok se ne sazna da li profil postoji, da ekran za prijavu ne bi treperio
    val session: StateFlow<Session> = currentUid
        .flatMapLatest { uid ->
            if (uid == null) flowOf(Session.SignedOut)
            else repo.observeUser(uid).mapNotNull { user ->
                when {
                    user != null -> Session.Ready(user)
                    _isDeletingAccount.value -> null // profil je već obrisan, a nalog još nije
                    else -> Session.NeedsProfile
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            if (auth.currentUser == null) Session.SignedOut else Session.Loading
        )

    val shareLocation: StateFlow<Boolean> = repo.userPrefs.shareLocation
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setShareLocation(share: Boolean) {
        viewModelScope.launch {
            repo.userPrefs.setShareLocation(share)
            if (!share) removeMyLocation()
        }
    }

    // Ime, prezime i telefon prijavljenog korisnika
    val privateProfile: StateFlow<PrivateProfile?> = currentUid
        .flatMapLatest { uid -> if (uid == null) flowOf(null) else repo.observePrivateProfile(uid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Location permission
    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    // Notification permission
    private val _hasNotificationPermission = MutableStateFlow(false)
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    // User location
    private val _myLocation = MutableStateFlow<Location?>(null)
    val myLocation: StateFlow<Location?> = _myLocation.asStateFlow()

    private val _filter = MutableStateFlow(PoiFilter())
    val filter: StateFlow<PoiFilter> = _filter.asStateFlow()

    fun updateFilter(filter: PoiFilter) {
        _filter.value = filter
    }

    private var locationJob: Job? = null
    private var proximityJob: Job? = null

    // Dijalog za notifikacije prikazujemo samo jednom po pokretanju
    var notificationPromptShown = false

    // Firestore gasi listener kad se korisnik odjavi, pa ga pri svakoj prijavi pokrećemo ponovo
    private fun <T> whileSignedIn(source: () -> Flow<List<T>>): Flow<List<T>?> =
        currentUid.flatMapLatest { uid -> if (uid == null) flowOf(null) else source() }

    // All POIs from Firestore, null dok se ne učitaju
    val allPois: StateFlow<List<PoiEntity>?> = whileSignedIn { repo.observePois() }
        .catch { e ->
            Log.e(TAG, "Error observing POIs", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // User locations from Firestore, samo dok je mapa otvorena
    val userLocations: StateFlow<List<com.example.cityslagalica.data.UserLocationEntity>> = whileSignedIn { repo.observeUserLocations() }
        .catch { e ->
            Log.e(TAG, "Error observing user locations", e)
            emit(emptyList())
        }
        .map { it.orEmpty() }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Unique authors from all POIs - optimizovano sa distinctUntilChanged
    val uniqueAuthors: StateFlow<List<String>> = allPois
        .map { pois -> pois.orEmpty().map { it.author }.distinct().sorted() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Unique categories from all POIs - optimizovano sa distinctUntilChanged
    val uniqueCategories: StateFlow<List<String>> = allPois
        .map { pois -> pois.orEmpty().map { it.category }.distinct().sorted() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val filteredPois: StateFlow<List<PoiEntity>?> = combine(allPois, myLocation, filter) { pois, location, filter ->
        pois?.let { filter.apply(it, location?.let { GeoPoint(it.latitude, it.longitude) }) }
    }
        .distinctUntilChanged() // Ne emituj ako se lista nije promenila
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Najbliže mesto je prvo, a bez GPS-a najnovije. */
    val nearbyPlaces: StateFlow<List<NearbyPlace>?> = combine(filteredPois, myLocation) { pois, location ->
        val here = location?.let { GeoPoint(it.latitude, it.longitude) }
        if (here == null) pois?.map { NearbyPlace(it, null) }
        else pois?.map { it to distanceMeters(here, GeoPoint(it.lat, it.lng)) }
            ?.sortedBy { (_, meters) -> meters }
            ?.map { (poi, meters) -> NearbyPlace(poi, formatDistance(meters)) }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Poruke o onome što nije uspelo u pozadini, kad je ekran sa kog je krenulo već zatvoren. */
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** Nova slika profila sa telefona, dok ne stigne na server. */
    private val _newPhoto = MutableStateFlow<Uri?>(null)
    val newPhoto: StateFlow<Uri?> = _newPhoto.asStateFlow()

    // Leaderboard from Firestore, null dok se ne učita. Učitava se odmah, da ekran ne bi čekao server
    val leaderboard: StateFlow<List<UserScoreEntity>?> = whileSignedIn { repo.observeLeaderboard() }
        .catch { e ->
            Log.e(TAG, "Error observing leaderboard", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        auth.addAuthStateListener {
            val uid = it.currentUser?.uid
            if (uid == currentUid.value) return@addAuthStateListener
            _currentUid.value = uid
            _newPhoto.value = null
            updateLocationWork()
        }

        // Ako je korisnik uključio deljenje, šalji lokaciju kad se pomeri ili na 2 minuta (starije od 5 se ne prikazuju)
        viewModelScope.launch {
            var lastSent: Location? = null
            var lastSentAt = 0L
            combine(myLocation, session, shareLocation) { location, session, share ->
                location.takeIf { share && session is Session.Ready }
            }.collect { location ->
                if (location == null) {
                    lastSent = null
                    return@collect
                }
                val now = System.currentTimeMillis()
                val moved = lastSent?.distanceTo(location) ?: Float.MAX_VALUE
                if (moved >= 25 || now - lastSentAt >= 2 * 60 * 1000) {
                    sendLocationToFirestore(location)
                    lastSent = location
                    lastSentAt = now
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
                onResult(false, errorText(e, "Prijava nije uspela. Pokušajte ponovo."))
            }
        }
    }

    fun signInWithGoogle(activity: Context, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val token = google.requestIdToken(activity)
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                awaitSession { it is Session.Ready || it is Session.NeedsProfile }
                onResult(true, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                onResult(false, null) // korisnik je zatvorio prozor
            } catch (e: NoCredentialException) {
                Log.e(TAG, "No Google account", e)
                onResult(false, "Na telefonu nema Google naloga. Dodajte ga u podešavanjima telefona.")
            } catch (e: Exception) {
                Log.e(TAG, "Error signing in with Google", e)
                onResult(false, errorText(e, "Prijava nije uspela. Proverite internet i pokušajte ponovo."))
            }
        }
    }

    /** Ime sa Google naloga, da ga korisnik ne bi kucao ponovo. */
    val googleName: String?
        get() = auth.currentUser?.providerData
            ?.find { it.providerId == GoogleAuthProvider.PROVIDER_ID }?.displayName?.takeIf { it.isNotBlank() }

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
                onResult(false, errorText(e, "Nalog nije napravljen. Pokušajte ponovo."))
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
                uploadProfilePhoto(uid, photoUri)
            }
        }
    }

    private suspend fun awaitSession(condition: (Session) -> Boolean) {
        withTimeoutOrNull(15_000) { session.first(condition) }
            ?: throw IllegalStateException("Profil se ne učitava. Proverite internet i pokušajte ponovo.")
    }

    private fun errorText(e: Exception, fallback: String): String = when {
        e is FirebaseNetworkException -> "Nema interneta. Proverite vezu i pokušajte ponovo."
        e is FirebaseTooManyRequestsException -> "Previše pokušaja. Sačekajte malo, pa probajte ponovo."
        e is FirebaseAuthUserCollisionException -> "Nalog sa ovim emailom već postoji. Prijavite se."
        e is FirebaseAuthInvalidUserException -> "Email ili lozinka nisu tačni"
        e is FirebaseAuthInvalidCredentialsException ->
            if (e.errorCode == "ERROR_INVALID_EMAIL") "Email adresa nije ispravna" else "Email ili lozinka nisu tačni"
        e is IllegalStateException -> e.message
        // Funkcije na serveru vraćaju poruku za korisnika samo uz ove greške
        e is FirebaseFunctionsException && e.code in listOf(
            FirebaseFunctionsException.Code.ALREADY_EXISTS,
            FirebaseFunctionsException.Code.INVALID_ARGUMENT
        ) -> e.message
        else -> null
    } ?: fallback

    fun signOut() {
        viewModelScope.launch {
            stopSharingLocation()
            forgetUser()
        }
    }

    /** Server briše nalog i sve o igraču. Mesta koja je dodao ostaju, bez njegovog imena. */
    fun deleteAccount() {
        if (_isDeletingAccount.value) return
        _isDeletingAccount.value = true
        viewModelScope.launch {
            try {
                stopSharingLocation() // da telefon ne upiše lokaciju ponovo pošto je server obriše
                repo.deleteAccount()
                forgetUser()
                Toast.makeText(context, "Nalog je obrisan", Toast.LENGTH_LONG).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting account", e)
                _messages.send("Nalog nije obrisan. Proverite internet i pokušajte ponovo.")
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    // Lokacija mora da se obriše pre odjave, posle nje više nemamo pravo upisa
    private suspend fun stopSharingLocation() {
        if (!shareLocation.value) return
        repo.userPrefs.setShareLocation(false)
        removeMyLocation()
    }

    private suspend fun forgetUser() {
        auth.signOut()
        runCatching { google.forgetAccount() }
            .onFailure { Log.e(TAG, "Failed to forget the Google account", it) }
        repo.clearPrefs()
        NotificationHelper.forgetNotified(context)
    }

    private suspend fun removeMyLocation() {
        val uid = auth.currentUser?.uid ?: return
        withTimeoutOrNull(3000) {
            runCatching {
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("user_locations").document(uid).delete().await()
            }.onFailure { Log.e(TAG, "Failed to remove user location from Firestore", it) }
        }
    }

    fun resetPassword(email: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                auth.sendPasswordResetEmail(email).await()
                onResult(true, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error resetting password", e)
                onResult(false, errorText(e, "Email nije poslat. Pokušajte ponovo."))
            }
        }
    }

    // Location methods
    fun onLocationPermissionResult(granted: Boolean) {
        _hasLocationPermission.value = granted
        if (granted) startLocationUpdates()
    }

    /** GPS troši bateriju, pa radi samo dok je aplikacija na ekranu. */
    fun stopLocationUpdates() {
        locationJob?.cancel()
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
                } catch (e: CancellationException) {
                    throw e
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
        updateLocationWork()
        if (granted) startProximityChecks()
    }

    private fun updateLocationWork() {
        if (currentUid.value == null || !_hasLocationPermission.value || !_hasNotificationPermission.value) {
            workManager.cancelUniqueWork(LOCATION_WORK_NAME)
            return
        }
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
                    val uid = currentUid.value
                    if (location != null && uid != null) {
                        NotificationHelper.notifyNearby(context, uid, location, pois.orEmpty())
                    }
                }
        }
    }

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
                val (imageUrl, imagePreview) = try {
                    imageUri?.let { repo.uploadPoiImage(uid, it) } ?: ("" to "")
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
                    imageUrl = imageUrl,
                    imagePreview = imagePreview
                )
                repo.addPoi(poi, quizAnswer = answer.trim())

                onResult(true, null)
            } catch (e: Exception) {
                Log.e(TAG, "Error adding POI", e)
                onResult(false, errorText(e, "Mesto nije dodato. Proverite internet i pokušajte ponovo."))
            }
        }
    }

    /** Funkcija koja dugo nije korišćena odgovara tek posle 2 do 3 sekunde, pa je budimo dok korisnik još kuca. */
    fun wakeUp(function: ServerFunction) {
        viewModelScope.launch { repo.wakeUp(function) }
    }

    fun answerQuiz(firestoreId: String, answer: String, onResult: (QuizResult) -> Unit) {
        viewModelScope.launch {
            onResult(repo.answerQuiz(firestoreId, answer))
        }
    }

    /** Izmena se vidi odmah, a server je prima u pozadini. Ako je odbije, vraća se staro i stiže poruka. */
    fun updateProfile(details: PrivateProfile, photoUri: Uri?) {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                repo.updateDetails(uid, details)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error updating profile", e)
                _messages.send("Izmene profila nisu sačuvane")
            }
        }
        if (photoUri != null) viewModelScope.launch { uploadProfilePhoto(uid, photoUri) }
    }

    private suspend fun uploadProfilePhoto(uid: String, photoUri: Uri) {
        _newPhoto.value = photoUri
        try {
            repo.updatePhoto(uid, photoUri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error uploading user photo", e)
            _newPhoto.value = null
            _messages.send("Fotografija nije poslata, dodajte je ponovo u profilu")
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
