package com.example.cityslagalica.viewmodel

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.*
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.Repository
import com.example.cityslagalica.data.UserScoreEntity
import com.example.cityslagalica.location.LocationTracker
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.withinRadius
import com.example.cityslagalica.worker.LocationTrackingWorker
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class UserStats(
    val points: Int = 0,
    val poisAdded: Int = 0,
    val quizzesCompleted: Int = 0
)

class AppViewModel(private val context: Context) : ViewModel() {
    private val repo = Repository.get(context)
    private val auth = FirebaseAuth.getInstance()
    private val workManager = WorkManager.getInstance(context)

    companion object {
        private const val TAG = "AppViewModel"
        private const val LOCATION_WORK_NAME = "location_tracking_work"
    }

    // Authentication state
    private val _isAuthenticated = MutableStateFlow(auth.currentUser != null)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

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

    // Username from DataStore
    val username: StateFlow<String?> = repo.observeUsername()
        .catch { e ->
            Log.e(TAG, "Error observing username", e)
            emit(null)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = null
        )

    // All POIs from Firestore
    val allPois: StateFlow<List<PoiEntity>> = repo.observePois()
        .catch { e ->
            Log.e(TAG, "Error observing POIs", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // User locations from Firestore
    val userLocations: StateFlow<List<com.example.cityslagalica.data.UserLocationEntity>> = repo.observeUserLocations()
        .catch { e ->
            Log.e(TAG, "Error observing user locations", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Unique authors from all POIs
    val uniqueAuthors: StateFlow<List<String>> = allPois.map { pois ->
        pois.map { it.author }.distinct().sorted()
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Unique categories from all POIs
    val uniqueCategories: StateFlow<List<String>> = allPois.map { pois ->
        pois.map { it.category }.distinct().sorted()
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Filtered POIs based on all filters
    val filteredPois: StateFlow<List<PoiEntity>> = allPois.combine(myLocation) { pois, loc ->
        pois to loc
    }.combine(radiusMeters) { (pois, loc), radius ->
        Triple(pois, loc, radius)
    }.combine(filterAuthor) { (pois, loc, radius), author ->
        listOf(pois, loc, radius, author)
    }.combine(filterCategory) { prev, category ->
        prev + category
    }.combine(filterTitle) { prev, title ->
        prev + title
    }.combine(filterDescription) { prev, description ->
        prev + description
    }.combine(filterDateFrom) { prev, dateFrom ->
        prev + dateFrom
    }.combine(filterDateTo) { prev, dateTo ->
        prev + dateTo
    }.combine(filterByLastInteraction) { prev, byLastInteraction ->
        @Suppress("UNCHECKED_CAST")
        val pois = prev[0] as List<PoiEntity>
        val loc = prev[1] as Location?
        val radius = prev[2] as Double
        val author = prev[3] as String
        val category = prev[4] as String
        val title = prev[5] as String
        val description = prev[6] as String
        val dateFrom = prev[7] as Long?
        val dateTo = prev[8] as Long?

        try {
            val center = loc?.let { GeoPoint(it.latitude, it.longitude) }
            pois.filter { poi ->
                // Filter by author
                val byAuthor = author.isBlank() || poi.author.contains(author, ignoreCase = true)

                val inRadius = if (radius <= 1000.0 && center != null) {
                    withinRadius(center, GeoPoint(poi.lat, poi.lng), radius)
                } else {
                    true
                }

                // Filter by category
                val byCategory = category.isBlank() || poi.category.contains(category, ignoreCase = true)

                // Filter by title
                val byTitle = title.isBlank() || poi.title.contains(title, ignoreCase = true)

                // Filter by description
                val byDescription = description.isBlank() || poi.description.contains(description, ignoreCase = true)

                // Filter by date range (created or last interaction)
                val dateToCheck = if (byLastInteraction) poi.lastInteractionAt else poi.createdAt
                val inDateRange = when {
                    dateFrom != null && dateTo != null -> dateToCheck in dateFrom..dateTo
                    dateFrom != null -> dateToCheck >= dateFrom
                    dateTo != null -> dateToCheck <= dateTo
                    else -> true
                }

                byAuthor && inRadius && byCategory && byTitle && byDescription && inDateRange
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error filtering POIs", e)
            pois
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Leaderboard from Firestore
    val leaderboard: StateFlow<List<UserScoreEntity>> = repo.observeLeaderboard()
        .catch { e ->
            Log.e(TAG, "Error observing leaderboard", e)
            emit(emptyList())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Filtered leaderboard based on filters
    val filteredLeaderboard: StateFlow<List<UserScoreEntity>> = leaderboard.combine(myLocation) { users, loc ->
        users to loc
    }.combine(leaderboardRadiusMeters) { (users, loc), radius ->
        Triple(users, loc, radius)
    }.combine(filterUsername) { (users, loc, radius), username ->
        listOf(users, loc, radius, username)
    }.combine(filterMinPoints) { prev, minPoints ->
        @Suppress("UNCHECKED_CAST")
        val users = prev[0] as List<UserScoreEntity>
        val loc = prev[1] as android.location.Location?
        val radius = prev[2] as Double
        val username = prev[3] as String

        try {
            users.filter { user ->
                // Filter by username
                val byUsername = username.isBlank() || user.username.contains(username, ignoreCase = true)

                // Filter by minimum points
                val byPoints = user.points >= minPoints

                byUsername && byPoints
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error filtering leaderboard", e)
            users
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // User statistics
    val userStats: StateFlow<UserStats?> = username.flatMapLatest { user ->
        if (user != null) {
            combine(
                repo.observeLeaderboard(),
                allPois
            ) { scores, pois ->
                try {
                    val userScore = scores.find { it.username == user }
                    val poisByUser = pois.count { it.author == user }
                    UserStats(
                        points = userScore?.points ?: 0,
                        poisAdded = poisByUser,
                        quizzesCompleted = (userScore?.points ?: 0) / 10 // Approximate
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Error calculating user stats", e)
                    UserStats()
                }
            }
        } else {
            flowOf(null)
        }
    }.catch { e ->
        Log.e(TAG, "Error in userStats flow", e)
        emit(null)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    init {
        // Listen for auth state changes
        try {
            auth.addAuthStateListener { firebaseAuth ->
                _isAuthenticated.value = firebaseAuth.currentUser != null
                if (firebaseAuth.currentUser != null) {
                    // Sync username if needed
                    viewModelScope.launch {
                        try {
                            if (repo.currentUsername() == null) {
                                firebaseAuth.currentUser?.displayName?.let { name ->
                                    repo.setUsername(name)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error syncing username", e)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error setting up auth listener", e)
        }
    }

    // Authentication methods
    fun signIn(email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        try {
            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        viewModelScope.launch {
                            try {
                                auth.currentUser?.displayName?.let { repo.setUsername(it) }
                                onResult(true, null)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error after sign in", e)
                                onResult(true, null) // Still successful login
                            }
                        }
                    } else {
                        onResult(false, task.exception?.message ?: "Greška pri prijavljivanju")
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error signing in", e)
            onResult(false, e.message ?: "Greška pri prijavljivanju")
        }
    }

    fun signUp(
        email: String,
        password: String,
        username: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        photoUri: android.net.Uri?,
        onResult: (Boolean, String?) -> Unit
    ) {
        try {
            Log.d(TAG, "Starting sign up for: $username, email: $email, photoUri: $photoUri")
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d(TAG, "Firebase auth account created successfully")
                        // Update profile with username
                        val user = auth.currentUser
                        val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                            .setDisplayName(username)
                            .build()

                        user?.updateProfile(profileUpdates)?.addOnCompleteListener { profileTask ->
                            viewModelScope.launch {
                                try {
                                    if (profileTask.isSuccessful) {
                                        Log.d(TAG, "Profile updated, now creating user in Firestore")
                                        repo.setUsername(username)
                                        // Kreiraj korisnika sa svim podacima
                                        Log.d(TAG, "Calling createUser with photoUri: $photoUri")
                                        val success = repo.createUser(username, firstName, lastName, phoneNumber, photoUri)
                                        Log.d(TAG, "createUser result: $success")
                                        if (success) {
                                            Log.d(TAG, "Registration completed successfully!")
                                            onResult(true, null)
                                        } else {
                                            Log.e(TAG, "Failed to create user profile in Firestore")
                                            onResult(false, "Greška pri kreiranju korisničkog profila")
                                        }
                                    } else {
                                        Log.e(TAG, "Failed to update Firebase profile", profileTask.exception)
                                        onResult(false, profileTask.exception?.message)
                                    }
                                } catch (e: Exception) {
                                    Log.e(TAG, "Error after sign up", e)
                                    onResult(false, e.message)
                                }
                            }
                        }
                    } else {
                        Log.e(TAG, "Firebase auth account creation failed", task.exception)
                        onResult(false, task.exception?.message ?: "Greška pri registraciji")
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error signing up", e)
            onResult(false, e.message ?: "Greška pri registraciji")
        }
    }

    fun signOut() {
        try {
            auth.signOut()
            viewModelScope.launch {
                try {
                    repo.setUsername("")
                } catch (e: Exception) {
                    Log.e(TAG, "Error clearing username on sign out", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error signing out", e)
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
        try {
            val tracker = LocationTracker(context)
            viewModelScope.launch {
                try {
                    tracker.observe()
                        .catch { e ->
                            Log.e(TAG, "Error observing location", e)
                        }
                        .collect { _myLocation.value = it }
                } catch (e: Exception) {
                    Log.e(TAG, "Error in location updates", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting location updates", e)
        }
    }

    // Notification methods
    fun onNotificationPermissionResult(granted: Boolean) {
        _hasNotificationPermission.value = granted
        if (granted) {
            // Schedule periodic work for location tracking
            val workRequest = PeriodicWorkRequestBuilder<LocationTrackingWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            workManager.enqueueUniquePeriodicWork(
                LOCATION_WORK_NAME,
                ExistingPeriodicWorkPolicy.REPLACE,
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
        viewModelScope.launch {
            combine(myLocation, allPois) { location, pois ->
                location to pois
            }.collect { (location, pois) ->
                if (location != null && _hasNotificationPermission.value) {
                    checkProximityAndNotify(location, pois)
                }
            }
        }
    }

    private fun checkProximityAndNotify(location: Location, pois: List<PoiEntity>) {
        try {
            val userPos = GeoPoint(location.latitude, location.longitude)

            pois.forEach { poi ->
                val poiPos = GeoPoint(poi.lat, poi.lng)
                val distance = com.example.cityslagalica.util.distanceMeters(userPos, poiPos)

                Log.d(TAG, "Checking POI '${poi.title}': ${distance.toInt()}m away")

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

                    // Dodaj u listu notifikovanih
                    notifiedPois.add(poi.firestoreId)
                }

                // Ako se korisnik udaljio, ukloni iz notifikovanih (hysteresis 150m)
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
        author: String,
        category: String,
        question: String,
        answer: String,
        imageUri: android.net.Uri? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            try {
                // Ako postoji slika, prvo je upload-uj
                var imageUrl = ""
                if (imageUri != null) {
                    Log.d(TAG, "Uploading POI image: $imageUri")
                    val poiImageId = System.currentTimeMillis().toString()
                    imageUrl = repo.uploadPoiImage(imageUri, poiImageId) ?: ""
                    Log.d(TAG, "Image uploaded, URL: $imageUrl")
                }

                // Kreiraj POI sa URL-om slike (ako postoji)
                val poi = PoiEntity(
                    title = title.trim(),
                    description = description.trim(),
                    lat = lat,
                    lng = lng,
                    author = author.trim(),
                    category = category.trim().ifBlank { "opšte" },
                    quizQuestion = question.trim(),
                    quizAnswer = answer.trim(),
                    imageUrl = imageUrl
                )

                // Dodaj POI u Firestore
                repo.addPoi(poi)
                Log.d(TAG, "POI added successfully with image URL: $imageUrl")

                onResult(true, null)
            } catch (e: Exception) {
                Log.e(TAG, "Error adding POI", e)
                onResult(false, e.message)
            }
        }
    }

    fun answerQuiz(firestoreId: String, username: String, answer: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val ok = repo.answerQuiz(firestoreId, username, answer)
                onResult(ok)
            } catch (e: Exception) {
                Log.e(TAG, "Error answering quiz", e)
                onResult(false)
            }
        }
    }

    fun getUserData(username: String, onResult: (UserScoreEntity?) -> Unit) {
        viewModelScope.launch {
            try {
                val userData = repo.getUserData(username)
                onResult(userData)
            } catch (e: Exception) {
                Log.e(TAG, "Error getting user data", e)
                onResult(null)
            }
        }
    }

    fun updateUserProfile(
        username: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        photoUri: android.net.Uri?,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                Log.d(TAG, "Updating profile for: $username")
                val success = repo.updateUserProfile(username, firstName, lastName, phoneNumber, photoUri)
                if (success) {
                    Log.d(TAG, "Profile updated successfully")
                    onResult(true, null)
                } else {
                    Log.e(TAG, "Failed to update profile")
                    onResult(false, "Greška pri ažuriranju profila")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error updating profile", e)
                onResult(false, e.message ?: "Greška pri ažuriranju profila")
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
