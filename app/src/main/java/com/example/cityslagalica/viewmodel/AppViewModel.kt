// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.viewmodel

import android.app.Application
import android.content.Context
import android.location.Location
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cityslagalica.data.GoogleSignIn
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.PrivateProfile
import com.example.cityslagalica.data.QuizResult
import com.example.cityslagalica.data.Repository
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.data.UserLocationEntity
import com.example.cityslagalica.data.UserPrefs
import com.example.cityslagalica.data.UserScoreEntity
import com.example.cityslagalica.location.observeLocation
import com.example.cityslagalica.notification.NotificationHelper
import com.example.cityslagalica.util.PoiFilter
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.util.formatDistance
import com.example.cityslagalica.util.point
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.Eagerly
import kotlinx.coroutines.flow.SharingStarted.Companion.Lazily
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AppViewModel"

sealed interface Session {
    val user: UserScoreEntity? get() = null

    /** Korisnik je prijavljen od ranije, a profil još nije učitan. */
    data object Loading : Session
    data object SignedOut : Session
    /** Nalog postoji, ali registracija nije završena. */
    data object NeedsProfile : Session
    data class Ready(override val user: UserScoreEntity) : Session
}

/** Red u listi mesta. [distance] je tekst, pa se red menja tek kad se promeni ono što piše u njemu. */
@Immutable
data class NearbyPlace(val poi: PoiEntity, val distance: String?)

/** Greška čiji je tekst napisan za korisnika. */
private class UserMessage(text: String) : Exception(text)

/** Javlja da li je uspelo, a ako nije, i šta da piše na ekranu. */
typealias OnResult = (success: Boolean, message: String?) -> Unit

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val prefs = UserPrefs(app)
    private val google = GoogleSignIn(app)
    private val auth = FirebaseAuth.getInstance()

    val currentUid: StateFlow<String?>
        field = MutableStateFlow(auth.currentUser?.uid)

    val isDeletingAccount: StateFlow<Boolean>
        field = MutableStateFlow(false)

    val hasLocationPermission: StateFlow<Boolean>
        field = MutableStateFlow(false)

    val hasNotificationPermission: StateFlow<Boolean>
        field = MutableStateFlow(false)

    val myLocation: StateFlow<Location?>
        field = MutableStateFlow<Location?>(null)

    val filter: StateFlow<PoiFilter>
        field = MutableStateFlow(PoiFilter())

    /** Nova slika profila sa telefona, dok ne stigne na server. */
    val newPhoto: StateFlow<Uri?>
        field = MutableStateFlow<Uri?>(null)

    /** Poruke o onome što nije uspelo u pozadini, kad je ekran sa kog je krenulo već zatvoren. */
    val messages: ReceiveChannel<String>
        field = Channel<String>(Channel.BUFFERED)

    // Dijalog za notifikacije prikazujemo samo jednom po pokretanju
    var notificationPromptShown = false

    private var locationJob: Job? = null

    // Posle prijave ostaje SignedOut dok se ne sazna da li profil postoji, da ekran za prijavu ne bi treperio
    val session: StateFlow<Session> = currentUid
        .flatMapLatest { uid ->
            if (uid == null) flowOf(Session.SignedOut)
            else repo.observeUser(uid).mapNotNull { user ->
                when {
                    user != null -> Session.Ready(user)
                    isDeletingAccount.value -> null // profil je već obrisan, a nalog još nije
                    else -> Session.NeedsProfile
                }
            }
        }
        .stateIn(viewModelScope, Eagerly, if (auth.currentUser == null) Session.SignedOut else Session.Loading)

    val shareLocation: StateFlow<Boolean> = prefs.shareLocation.stateIn(viewModelScope, Eagerly, false)

    // Firestore gasi listener kad se korisnik odjavi, pa ga pri svakoj prijavi pokrećemo ponovo
    private fun <T> whileSignedIn(source: (uid: String) -> Flow<T?>): Flow<T?> =
        currentUid.flatMapLatest { uid -> if (uid == null) flowOf(null) else source(uid) }

    // Dok se ne učita, sve ispod je null. Učitava se odmah, da nijedan ekran ne bi čekao server
    val privateProfile: StateFlow<PrivateProfile?> = whileSignedIn(repo::observePrivateProfile).stateIn(viewModelScope, Eagerly, null)

    val leaderboard: StateFlow<List<UserScoreEntity>?> = whileSignedIn { repo.observeLeaderboard() }.stateIn(viewModelScope, Eagerly, null)

    val allPois: StateFlow<List<PoiEntity>?> = whileSignedIn { repo.observePois() }.stateIn(viewModelScope, Eagerly, null)

    // Samo dok je mapa otvorena
    val userLocations: StateFlow<List<UserLocationEntity>> = whileSignedIn { repo.observeLocations() }
        .map { it.orEmpty() }
        .stateIn(viewModelScope, WhileSubscribed(5000), emptyList())

    val authors = allValuesOf { it.author }
    val categories = allValuesOf { it.category }

    private fun allValuesOf(field: (PoiEntity) -> String): StateFlow<List<String>> = allPois
        .map { pois -> pois.orEmpty().map(field).distinct().sorted() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, Lazily, emptyList())

    val filteredPois: StateFlow<List<PoiEntity>?> =
        combine(allPois, myLocation, filter) { pois, location, filter -> pois?.let { filter.apply(it, location?.point) } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, Eagerly, null)

    /** Najbliže mesto je prvo, a bez GPS-a najnovije. */
    val nearbyPlaces: StateFlow<List<NearbyPlace>?> = combine(filteredPois, myLocation) { pois, location ->
        if (location == null) pois?.map { NearbyPlace(it, null) }
        else pois?.map { it to distanceMeters(location.point, it.point) }
            ?.sortedBy { (_, meters) -> meters }
            ?.map { (poi, meters) -> NearbyPlace(poi, formatDistance(meters)) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, Eagerly, null)

    init {
        auth.addAuthStateListener {
            val uid = it.currentUser?.uid
            if (uid == currentUid.value) return@addAuthStateListener
            currentUid.value = uid
            newPhoto.value = null
        }

        // Ako je korisnik uključio deljenje, šalji lokaciju kad se pomeri ili na 2 minuta (starije od 5 se ne prikazuju)
        viewModelScope.launch {
            var sent: Location? = null
            combine(myLocation, session, shareLocation) { location, session, share ->
                location.takeIf { share && session is Session.Ready }
            }.collect { location ->
                val last = sent
                val isNews = location == null || last == null ||
                    location.distanceTo(last) >= 25 || location.time - last.time >= 2 * 60 * 1000
                if (!isNews) return@collect
                sent = location
                session.value.user?.let { user -> if (location != null) repo.shareLocation(user, location) }
            }
        }

        // Obaveštenja o mestima u blizini, najviše jednom u 2 sekunde
        viewModelScope.launch(Dispatchers.Default) {
            combine(myLocation, allPois, currentUid, ::Triple).debounce(2000).collect { (location, pois, uid) ->
                if (location != null && uid != null) NotificationHelper.notifyNearby(app, uid, location, pois.orEmpty())
            }
        }
    }

    fun updateFilter(newFilter: PoiFilter) {
        filter.value = newFilter
    }

    /** Radi [action] u pozadini, a u [onResult] stiže ishod. Tekst greške je [fallback] kad se ne zna šta je tačno pošlo naopako. */
    private fun attempt(fallback: String, onResult: OnResult, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                onResult(true, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, fallback, e)
                onResult(false, errorText(e, fallback))
            }
        }
    }

    private fun errorText(e: Exception, fallback: String): String? = when (e) {
        is UserMessage -> e.message
        is GetCredentialCancellationException -> null // korisnik je zatvorio Google prozor
        is NoCredentialException -> "Na telefonu nema Google naloga. Dodajte ga u podešavanjima telefona."
        is FirebaseNetworkException -> "Nema interneta. Proverite vezu i pokušajte ponovo."
        is FirebaseTooManyRequestsException -> "Previše pokušaja. Sačekajte malo, pa probajte ponovo."
        is FirebaseAuthUserCollisionException -> "Nalog sa ovim emailom već postoji. Prijavite se."
        is FirebaseAuthInvalidUserException -> "Email ili lozinka nisu tačni"
        is FirebaseAuthInvalidCredentialsException ->
            if (e.errorCode == "ERROR_INVALID_EMAIL") "Email adresa nije ispravna" else "Email ili lozinka nisu tačni"
        // Funkcije na serveru vraćaju poruku za korisnika samo uz ove greške
        is FirebaseFunctionsException -> when (e.code) {
            FirebaseFunctionsException.Code.ALREADY_EXISTS, FirebaseFunctionsException.Code.INVALID_ARGUMENT -> e.message
            else -> fallback
        }
        else -> fallback
    }

    private suspend fun awaitSession(condition: (Session) -> Boolean) {
        withTimeoutOrNull(15_000) { session.first(condition) }
            ?: throw UserMessage("Profil se ne učitava. Proverite internet i pokušajte ponovo.")
    }

    fun signIn(email: String, password: String, onResult: OnResult) =
        attempt("Prijava nije uspela. Pokušajte ponovo.", onResult) {
            auth.signInWithEmailAndPassword(email, password).await()
            awaitSession { it is Session.Ready || it is Session.NeedsProfile }
        }

    fun signInWithGoogle(activity: Context, onResult: OnResult) =
        attempt("Prijava nije uspela. Proverite internet i pokušajte ponovo.", onResult) {
            val token = google.requestIdToken(activity)
            auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            awaitSession { it is Session.Ready || it is Session.NeedsProfile }
        }

    /** Ime sa Google naloga, da ga korisnik ne bi kucao ponovo. */
    val googleName: String?
        get() = auth.currentUser?.providerData
            ?.find { it.providerId == GoogleAuthProvider.PROVIDER_ID }?.displayName?.takeIf { it.isNotBlank() }

    fun signUp(email: String, password: String, username: String, details: PrivateProfile, photo: Uri?, onResult: OnResult) = attempt(
        "Nalog nije napravljen. Pokušajte ponovo.",
        { success, message -> if (success) createProfile(username, details, photo, onResult) else onResult(false, message) }
    ) { auth.createUserWithEmailAndPassword(email, password).await() }

    /** Ako ne uspe (npr. ime je zauzeto), nalog ostaje i korisnik pokušava ponovo na ekranu za dovršavanje profila. */
    fun createProfile(username: String, details: PrivateProfile, photo: Uri?, onResult: OnResult) = attempt(
        "Profil nije sačuvan. Proverite internet i pokušajte ponovo.",
        { success, message ->
            onResult(success, message)
            if (success && photo != null) uploadProfilePhoto(photo)
        }
    ) {
        repo.createProfile(username, details)
        awaitSession { it is Session.Ready }
    }

    fun resetPassword(email: String, onResult: OnResult) =
        attempt("Email nije poslat. Pokušajte ponovo.", onResult) { auth.sendPasswordResetEmail(email).await() }

    fun signOut() {
        viewModelScope.launch {
            stopSharingLocation()
            forgetUser()
        }
    }

    /** Server briše nalog i sve o igraču. Mesta koja je dodao ostaju, bez njegovog imena. */
    fun deleteAccount() {
        if (!isDeletingAccount.compareAndSet(expect = false, update = true)) return
        attempt("Nalog nije obrisan. Proverite internet i pokušajte ponovo.", { success, message ->
            isDeletingAccount.value = false
            if (success) Toast.makeText(app, "Nalog je obrisan", Toast.LENGTH_LONG).show() else messages.trySend(message.orEmpty())
        }) {
            stopSharingLocation() // da telefon ne upiše lokaciju ponovo pošto je server obriše
            repo.deleteAccount()
            forgetUser()
        }
    }

    private suspend fun forgetUser() {
        auth.signOut()
        runCatching { google.forgetAccount() }.onFailure { Log.e(TAG, "Failed to forget the Google account", it) }
        prefs.clear()
        NotificationHelper.forgetNotified(app)
    }

    fun setShareLocation(share: Boolean) {
        viewModelScope.launch {
            prefs.setShareLocation(share)
            if (!share) deleteLocation()
        }
    }

    // Lokacija mora da se obriše pre odjave, posle nje više nemamo pravo upisa
    private suspend fun stopSharingLocation() {
        if (!shareLocation.value) return
        prefs.setShareLocation(false)
        deleteLocation()
    }

    private suspend fun deleteLocation() {
        val uid = currentUid.value ?: return
        withTimeoutOrNull(3000) { runCatching { repo.deleteLocation(uid) } }
    }

    /** GPS troši bateriju, pa radi samo dok je aplikacija na ekranu. */
    fun onAppVisible(canUseLocation: Boolean, canNotify: Boolean) {
        hasLocationPermission.value = canUseLocation
        hasNotificationPermission.value = canNotify
        if (!canUseLocation || locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            observeLocation(app).catch { Log.e(TAG, "Error observing location", it) }.collect {
                myLocation.value = it
                prefs.saveLastLocation(it.latitude, it.longitude)
            }
        }
    }

    fun onAppHidden() {
        locationJob?.cancel()
    }

    suspend fun getLastSavedLocation(): Pair<Double, Double>? = prefs.getLastLocation()

    fun addPoi(poi: PoiEntity, answer: String, photo: Uri?, onResult: OnResult) {
        val uid = currentUid.value ?: return
        attempt("Mesto nije dodato. Proverite internet i pokušajte ponovo.", onResult) {
            val (imageUrl, thumbUrl, imagePreview) = try {
                photo?.let { repo.uploadPoiImage(uid, it) } ?: Triple("", "", "")
            } catch (e: Exception) {
                Log.e(TAG, "Error uploading POI image", e)
                throw UserMessage("Slanje fotografije nije uspelo. Pokušajte ponovo ili uklonite fotografiju.")
            }
            repo.addPoi(poi.copy(imageUrl = imageUrl, thumbUrl = thumbUrl, imagePreview = imagePreview), answer)
        }
    }

    /** Funkcija koja dugo nije korišćena odgovara tek posle 2 do 3 sekunde, pa je budimo dok korisnik još kuca. */
    fun wakeUp(function: ServerFunction) {
        viewModelScope.launch { repo.wakeUp(function) }
    }

    fun answerQuiz(poiId: String, answer: String, onResult: (QuizResult) -> Unit) {
        viewModelScope.launch { onResult(repo.answerQuiz(poiId, answer)) }
    }

    /** Izmena se vidi odmah, a server je prima u pozadini. Ako je odbije, vraća se staro i stiže poruka. */
    fun updateProfile(details: PrivateProfile, photo: Uri?) {
        val uid = currentUid.value ?: return
        inBackground("Izmene profila nisu sačuvane") { repo.updateDetails(uid, details) }
        if (photo != null) uploadProfilePhoto(photo)
    }

    private fun uploadProfilePhoto(photo: Uri) {
        val uid = currentUid.value ?: return
        newPhoto.value = photo
        inBackground("Fotografija nije poslata, dodajte je ponovo u profilu", { newPhoto.value = null }) { repo.updatePhoto(uid, photo) }
    }

    private fun inBackground(error: String, onFailure: () -> Unit = {}, action: suspend () -> Unit) =
        attempt(error, { success, _ ->
            if (!success) {
                onFailure()
                messages.trySend(error)
            }
        }, action)
}
