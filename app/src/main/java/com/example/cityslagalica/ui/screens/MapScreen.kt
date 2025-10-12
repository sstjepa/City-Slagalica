package com.example.cityslagalica.ui.screens

import android.location.Location
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.viewmodel.AppViewModel
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: AppViewModel,
    askLocationPermission: () -> Unit
) {
    val hasPermission by viewModel.hasLocationPermission.collectAsState()
    val myLocation by viewModel.myLocation.collectAsState()
    val allPois by viewModel.allPois.collectAsState()
    var selectedPoi by remember { mutableStateOf<PoiEntity?>(null) }
    var showQuizDialog by remember { mutableStateOf(false) }

    // Debug logging
    LaunchedEffect(allPois.size) {
        android.util.Log.d("MapScreen", "POI count: ${allPois.size}")
        allPois.forEach { poi ->
            android.util.Log.d("MapScreen", "POI: ${poi.title} at ${poi.lat}, ${poi.lng}")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!hasPermission) {
            // Permission request UI
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "Dozvola za lokaciju je potrebna",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Aplikacija koristi vašu lokaciju da prikaže obližnje tačke od interesa",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(24.dp))
                Button(onClick = askLocationPermission) {
                    Text("Odobri pristup lokaciji")
                }
            }
        } else {
            // Google Maps
            val cameraPositionState = rememberCameraPositionState {
                position = myLocation?.let {
                    CameraPosition.fromLatLngZoom(LatLng(it.latitude, it.longitude), 17f) // Povećan zoom sa 15 na 16
                } ?: CameraPosition.fromLatLngZoom(LatLng(44.8125, 20.4612), 13f) // Default Belgrade
            }

            // Automatski animiraj kameru na korisnikovu lokaciju kada se učita
            LaunchedEffect(myLocation) {
                myLocation?.let { loc ->
                    val newPosition = CameraPosition.fromLatLngZoom(
                        LatLng(loc.latitude, loc.longitude),
                        17f // Veći zoom
                    )
                    cameraPositionState.animate(
                        update = com.google.android.gms.maps.CameraUpdateFactory.newCameraPosition(newPosition),
                        durationMs = 1000
                    )
                }
            }

            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(isMyLocationEnabled = true),
                uiSettings = MapUiSettings(myLocationButtonEnabled = true, zoomControlsEnabled = false)
            ) {
                // Renderuj markere - key() osigurava da se recompose kada se lista promeni
                allPois.forEach { poi ->
                    key(poi.firestoreId) {
                        Marker(
                            state = MarkerState(position = LatLng(poi.lat, poi.lng)),
                            title = poi.title,
                            snippet = poi.description,
                            onClick = {
                                selectedPoi = poi
                                true
                            }
                        )
                    }
                }
            }

            // POI info card at bottom
            selectedPoi?.let { poi ->
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(poi.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(poi.description, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Kategorija: ${poi.category} • Autor: ${poi.author}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )

                        myLocation?.let { loc ->
                            val distance = distanceMeters(
                                GeoPoint(loc.latitude, loc.longitude),
                                GeoPoint(poi.lat, poi.lng)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Udaljenost: ${distance.toInt()}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (distance <= 50) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )

                            if (distance <= 50) {
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { showQuizDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Odgovori na kviz")
                                }
                            } else {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Morate biti u blizini (50m) da otključate kviz",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { selectedPoi = null },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Zatvori")
                        }
                    }
                }
            }
        }
    }

    // Quiz dialog
    if (showQuizDialog && selectedPoi != null) {
        QuizDialog(
            poi = selectedPoi!!,
            viewModel = viewModel,
            onDismiss = {
                showQuizDialog = false
            }
        )
    }
}

@Composable
fun QuizDialog(
    poi: PoiEntity,
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    var userAnswer by remember { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val username by viewModel.username.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kviz: ${poi.title}") },
        text = {
            Column {
                Text(poi.quizQuestion, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))

                if (result == null) {
                    OutlinedTextField(
                        value = userAnswer,
                        onValueChange = { userAnswer = it },
                        label = { Text("Vaš odgovor") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isChecking
                    )
                } else {
                    Text(
                        text = if (result == true) {
                            "✓ Tačno! Osvojili ste ${poi.scoreValue} poena!"
                        } else {
                            "✗ Netačno. Pokušajte ponovo kasnije."
                        },
                        color = if (result == true) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        },
        confirmButton = {
            if (result == null) {
                Button(
                    onClick = {
                        if (username != null && userAnswer.isNotBlank()) {
                            isChecking = true
                            // Koristi firestoreId umesto id
                            viewModel.answerQuiz(poi.firestoreId, username!!, userAnswer) { correct ->
                                isChecking = false
                                result = correct
                            }
                        }
                    },
                    enabled = !isChecking && userAnswer.isNotBlank()
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        Text("Potvrdi")
                    }
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Zatvori")
                }
            }
        },
        dismissButton = {
            if (result == null) {
                TextButton(onClick = onDismiss) {
                    Text("Odustani")
                }
            }
        }
    )
}
