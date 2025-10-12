package com.example.cityslagalica.viewmodel

import android.content.Context
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.Repository
import com.example.cityslagalica.data.UserScoreEntity
import com.example.cityslagalica.location.LocationTracker
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.withinRadius
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UserStats(
    val points: Int = 0,
    val poisAdded: Int = 0,
    val quizzesCompleted: Int = 0
)

class AppViewModel(private val context: Context) : ViewModel() {
    private val repo = Repository.get(context)
    private val auth = FirebaseAuth.getInstance()

    // Authentication state
    private val _isAuthenticated = MutableStateFlow(auth.currentUser != null)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    // Location permission
    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    // User location
    private val _myLocation = MutableStateFlow<Location?>(null)
    val myLocation: StateFlow<Location?> = _myLocation.asStateFlow()

    // Filters
    private val _radiusMeters = MutableStateFlow(1000.0)
    val radiusMeters: StateFlow<Double> = _radiusMeters.asStateFlow()

    private val _filterAuthor = MutableStateFlow("")
    val filterAuthor: StateFlow<String> = _filterAuthor.asStateFlow()

    // Username from DataStore
    val username: StateFlow<String?> = repo.observeUsername().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    // All POIs from Room
    val allPois: StateFlow<List<PoiEntity>> = repo.observePois().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    // Filtered POIs based on location and radius
    val filteredPois: StateFlow<List<PoiEntity>> = combine(allPois, myLocation, radiusMeters, filterAuthor) { pois, loc, radius, author ->
        val center = loc?.let { GeoPoint(it.latitude, it.longitude) }
        pois.filter { poi ->
            val byAuthor = author.isBlank() || poi.author.contains(author, ignoreCase = true)
            val inRadius = center?.let { withinRadius(it, GeoPoint(poi.lat, poi.lng), radius) } ?: true
            byAuthor && inRadius
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Leaderboard from Room
    val leaderboard: StateFlow<List<UserScoreEntity>> = repo.observeLeaderboard().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    // User statistics
    val userStats: StateFlow<UserStats?> = username.flatMapLatest { user ->
        if (user != null) {
            combine(
                repo.observeLeaderboard(),
                allPois
            ) { scores, pois ->
                val userScore = scores.find { it.username == user }
                val poisByUser = pois.count { it.author == user }
                UserStats(
                    points = userScore?.points ?: 0,
                    poisAdded = poisByUser,
                    quizzesCompleted = (userScore?.points ?: 0) / 10 // Approximate
                )
            }
        } else {
            flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Listen for auth state changes
        auth.addAuthStateListener { firebaseAuth ->
            _isAuthenticated.value = firebaseAuth.currentUser != null
            if (firebaseAuth.currentUser != null) {
                // Sync username if needed
                viewModelScope.launch {
                    if (repo.currentUsername() == null) {
                        firebaseAuth.currentUser?.displayName?.let { name ->
                            repo.setUsername(name)
                        }
                    }
                }
            }
        }
    }

    // Authentication methods
    fun signIn(email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    viewModelScope.launch {
                        auth.currentUser?.displayName?.let { repo.setUsername(it) }
                    }
                    onResult(true, null)
                } else {
                    onResult(false, task.exception?.message ?: "Greška pri prijavljivanju")
                }
            }
    }

    fun signUp(email: String, password: String, username: String, onResult: (Boolean, String?) -> Unit) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // Update profile with username
                    val user = auth.currentUser
                    val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(username)
                        .build()

                    user?.updateProfile(profileUpdates)?.addOnCompleteListener { profileTask ->
                        if (profileTask.isSuccessful) {
                            viewModelScope.launch {
                                repo.setUsername(username)
                                repo.createUserIfMissing(username)
                            }
                            onResult(true, null)
                        } else {
                            onResult(false, profileTask.exception?.message)
                        }
                    }
                } else {
                    onResult(false, task.exception?.message ?: "Greška pri registraciji")
                }
            }
    }

    fun signOut() {
        auth.signOut()
        viewModelScope.launch {
            repo.setUsername("")
        }
    }

    fun resetPassword(email: String, onResult: (Boolean, String?) -> Unit) {
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, null)
                } else {
                    onResult(false, task.exception?.message ?: "Greška pri slanju emaila")
                }
            }
    }

    // Location methods
    fun onLocationPermissionResult(granted: Boolean) {
        _hasLocationPermission.value = granted
        if (granted) startLocationUpdates()
    }

    private fun startLocationUpdates() {
        val tracker = LocationTracker(context)
        viewModelScope.launch {
            tracker.observe().collect { _myLocation.value = it }
        }
    }

    // Filter methods
    fun updateRadius(radius: Double) { _radiusMeters.value = radius }
    fun updateFilterAuthor(author: String) { _filterAuthor.value = author }

    // POI methods
    fun addPoi(
        title: String,
        description: String,
        lat: Double,
        lng: Double,
        author: String,
        category: String,
        question: String,
        answer: String
    ) {
        viewModelScope.launch {
            repo.addPoi(
                PoiEntity(
                    title = title.trim(),
                    description = description.trim(),
                    lat = lat,
                    lng = lng,
                    author = author.trim(),
                    category = category.trim().ifBlank { "opšte" },
                    quizQuestion = question.trim(),
                    quizAnswer = answer.trim()
                )
            )
        }
    }

    fun answerQuiz(poiId: Long, username: String, answer: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repo.answerQuiz(poiId, username, answer)
            onResult(ok)
        }
    }
}

class AppViewModelFactory(private val appContext: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return AppViewModel(appContext) as T
    }
}
