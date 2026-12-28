// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.cityslagalica.notification.NotificationHelper
import com.example.cityslagalica.ui.AppNavHost
import com.example.cityslagalica.ui.theme.CityTheme
import com.example.cityslagalica.util.hasPermission
import com.example.cityslagalica.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private var couldExplainBeforeRequest = false

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            // Trajno odbijena dozvola: sistem više ne prikazuje dijalog, ostaju samo podešavanja
            val missing = granted.filterValues { !it }.keys - ACCESS_FINE_LOCATION
            if (missing.isNotEmpty() && !couldExplainBeforeRequest && missing.none(::shouldShowRequestPermissionRationale)) {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                )
            }
        }

    private fun askPermissions() {
        val permissions = listOfNotNull(
            ACCESS_FINE_LOCATION,
            ACCESS_COARSE_LOCATION,
            POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU }
        )
        couldExplainBeforeRequest = permissions.any(::shouldShowRequestPermissionRationale)
        permissionRequest.launch(permissions.toTypedArray())
    }

    // I posle dijaloga za dozvole i povratka iz podešavanja, gde korisnik može da ih promeni
    override fun onResume() {
        super.onResume()
        viewModel.onAppVisible(
            canUseLocation = hasPermission(ACCESS_FINE_LOCATION) || hasPermission(ACCESS_COARSE_LOCATION),
            canNotify = NotificationHelper.canNotify(this)
        )
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppHidden()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false // traka sa karticama već ima svoju pozadinu
        }
        NotificationHelper.createNotificationChannel(this)

        setContent {
            CityTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavHost(viewModel, ::askPermissions)
                }
            }
        }
    }
}
