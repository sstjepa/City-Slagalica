package com.example.cityslagalica.viewmodel

import android.content.Context
import android.location.Location
import android.util.Log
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

    companion object {
        private const val TAG = "AppViewModel"
    }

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
    val username: StateFlow<String?> = repo.observeUsername()
        .catch { e ->
            Log.e(TAG, "Error observing username", e)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    // All POIs from Firestore
    val allPois: StateFlow<List<PoiEntity>> = repo.observePois()
        .catch { e ->
            Log.e(TAG, "Error observing POIs", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Filtered POIs based on location and radius
    val filteredPois: StateFlow<List<PoiEntity>> = combine(
        allPois,
        myLocation,
        radiusMeters,
        filterAuthor
    ) { pois, loc, radius, author ->
        try {
            val center = loc?.let { GeoPoint(it.latitude, it.longitude) }
            pois.filter { poi ->
                val byAuthor = author.isBlank() || poi.author.contains(author, ignoreCase = true)
                val inRadius = center?.let { withinRadius(it, GeoPoint(poi.lat, poi.lng), radius) } ?: true
                byAuthor && inRadius
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error filtering POIs", e)
            pois
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Leaderboard from Firestore
    val leaderboard: StateFlow<List<UserScoreEntity>> = repo.observeLeaderboard()
        .catch { e ->
            Log.e(TAG, "Error observing leaderboard", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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

    fun signUp(email: String, password: String, username: String, onResult: (Boolean, String?) -> Unit) {
        try {
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        // Update profile with username
                        val user = auth.currentUser
                        val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                            .setDisplayName(username)
                            .build()

                        user?.updateProfile(profileUpdates)?.addOnCompleteListener { profileTask ->
                            viewModelScope.launch {
                                try {
                                    if (profileTask.isSuccessful) {
                                        repo.setUsername(username)
                                        repo.createUserIfMissing(username)
                                        onResult(true, null)
                                    } else {
                                        onResult(false, profileTask.exception?.message)
                                    }
                                } catch (e: Exception) {
                                    Log.e(TAG, "Error after sign up", e)
                                    onResult(false, e.message)
                                }
                            }
                        }
                    } else {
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
            try {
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
            } catch (e: Exception) {
                Log.e(TAG, "Error adding POI", e)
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
