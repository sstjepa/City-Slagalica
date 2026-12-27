package com.example.cityslagalica

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.cityslagalica.notification.NotificationHelper
import com.example.cityslagalica.ui.AppNavHost
import com.example.cityslagalica.ui.theme.CityTheme
import com.example.cityslagalica.viewmodel.AppViewModel
import com.example.cityslagalica.viewmodel.AppViewModelFactory
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels { AppViewModelFactory(applicationContext) }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            val fine = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true
            val coarse = granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                granted[Manifest.permission.POST_NOTIFICATIONS] == true
            } else {
                true
            }

            viewModel.onLocationPermissionResult(fine || coarse)
            viewModel.onNotificationPermissionResult(notification)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // The app always uses the dark color scheme, so system bar icons must stay light.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        NotificationHelper.createNotificationChannel(this)

        val hasFineLocation = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        viewModel.onLocationPermissionResult(hasFineLocation || hasCoarseLocation)

        val hasNotificationPermission = NotificationHelper.hasNotificationPermission(this)
        viewModel.onNotificationPermissionResult(hasNotificationPermission)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val firestore = FirebaseFirestore.getInstance()
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        MemoryCacheSettings.newBuilder()
                            .build()
                    )
                    .build()
                firestore.firestoreSettings = settings
                Log.d("MainActivity", "Firestore cache configured")
            } catch (e: Exception) {
                Log.e("MainActivity", "Error configuring Firestore", e)
            }
        }

        setContent {
            CityTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        AppNavHost(viewModel = viewModel,
                            askLocationPermission = {
                                val permissions = mutableListOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                requestPermissionLauncher.launch(permissions.toTypedArray())
                            }
                        )
                    }
                }
            }
        }
    }
}
