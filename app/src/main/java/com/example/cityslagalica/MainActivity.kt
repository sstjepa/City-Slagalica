package com.example.cityslagalica

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import com.example.cityslagalica.notification.NotificationHelper
import com.example.cityslagalica.ui.AppNavHost
import com.example.cityslagalica.ui.theme.CityTheme
import com.example.cityslagalica.viewmodel.AppViewModel
import com.example.cityslagalica.viewmodel.AppViewModelFactory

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

            // Trajno odbijena dozvola: sistem više ne prikazuje dijalog, ostaju samo podešavanja
            val missing = granted.filterValues { !it }.keys - Manifest.permission.ACCESS_FINE_LOCATION
            if (missing.isNotEmpty() && !couldExplainBeforeRequest && missing.none(::shouldShowRequestPermissionRationale)) {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                )
            }
        }

    private var couldExplainBeforeRequest = false

    // I posle povratka iz podešavanja, gde korisnik može da promeni dozvole
    override fun onResume() {
        super.onResume()
        val hasLocation = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ).any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
        viewModel.onLocationPermissionResult(hasLocation)
        viewModel.onNotificationPermissionResult(NotificationHelper.hasNotificationPermission(this))
    }

    override fun onStop() {
        super.onStop()
        viewModel.stopLocationUpdates()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // The app always uses the dark color scheme, so system bar icons must stay light.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        NotificationHelper.createNotificationChannel(this)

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
                                couldExplainBeforeRequest = permissions.any(::shouldShowRequestPermissionRationale)
                                requestPermissionLauncher.launch(permissions.toTypedArray())
                            }
                        )
                    }
                }
            }
        }
    }
}
