package com.example.cityslagalica.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import com.google.maps.android.compose.clustering.Clustering
import com.google.maps.android.compose.clustering.rememberClusterManager
import com.google.maps.android.compose.clustering.rememberClusterRenderer
import kotlin.compareTo
import kotlin.div
import kotlin.inc

// Cluster item za POI
data class PoiClusterItem(
    val poi: PoiEntity,
    val itemPosition: LatLng,
    val itemTitle: String,
    val itemSnippet: String
) : com.google.maps.android.clustering.ClusterItem {
    override val position: LatLng = itemPosition
    override val title: String = itemTitle
    override val snippet: String = itemSnippet
    override val zIndex: Float = 0f
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: AppViewModel,
    askLocationPermission: () -> Unit
) {
    val hasPermission by viewModel.hasLocationPermission.collectAsState()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsState()
    val myLocation by viewModel.myLocation.collectAsState()
    val allPois by viewModel.allPois.collectAsState()
    val filteredPois by viewModel.filteredPois.collectAsState()
    val userLocations by viewModel.userLocations.collectAsState()
    val currentUid by viewModel.currentUid.collectAsState()
    var selectedPoi by remember { mutableStateOf<PoiEntity?>(null) }
    var showQuizDialog by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }

    LaunchedEffect(allPois) {
        selectedPoi?.let { currentSelectedPoi ->
            val updatedPoi = allPois.find { it.firestoreId == currentSelectedPoi.firestoreId }
            if (updatedPoi != null && updatedPoi != currentSelectedPoi) {
                selectedPoi = updatedPoi
                android.util.Log.d(
                    "MapScreen",
                    "Selected POI updated with new data: ${updatedPoi.answeredBy}"
                )
            }
        }
    }

    LaunchedEffect(hasPermission, hasNotificationPermission) {
        if (hasPermission && !hasNotificationPermission) {
            showPermissionDialog = true
        }
    }

    // Debug logging
    LaunchedEffect(allPois.size) {
        android.util.Log.d("MapScreen", "POI count: ${allPois.size}")
        allPois.forEach { poi ->
            android.util.Log.d("MapScreen", "POI: ${poi.title} at ${poi.lat}, ${poi.lng}")
        }
    }

    LaunchedEffect(myLocation, allPois) {
        myLocation?.let { loc ->
            val userPos = GeoPoint(loc.latitude, loc.longitude)
            allPois.forEach { poi ->
                val distance = distanceMeters(userPos, GeoPoint(poi.lat, poi.lng))
                android.util.Log.d("MapScreen", "Distance to ${poi.title}: ${distance.toInt()}m")

                if (distance <= 100) {
                    android.util.Log.d(
                        "MapScreen",
                        "POI ${poi.title} is nearby! Should trigger notification."
                    )
                }
            }
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("Dozvola za notifikacije") },
            text = { Text("Da biste primali obaveštenja kada ste blizu tačaka od interesa, potrebno je da odobrite notifikacije.") },
            confirmButton = {
                Button(onClick = {
                    showPermissionDialog = false
                    askLocationPermission()
                }) {
                    Text("Odobri")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text("Možda kasnije")
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        if (!hasPermission) {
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
            // Inicijalna pozicija kamere - prvo pokušaj poslednju lokaciju, pa trenutnu, pa Beograd
            var initialPosition by remember { mutableStateOf<CameraPosition?>(null) }

            // Učitaj poslednju sačuvanu lokaciju pri prvom učitavanju
            LaunchedEffect(Unit) {
                val lastLocation = viewModel.getLastSavedLocation()
                initialPosition = if (lastLocation != null) {
                    android.util.Log.d(
                        "MapScreen",
                        "Loading last saved location: ${lastLocation.first}, ${lastLocation.second}"
                    )
                    CameraPosition.fromLatLngZoom(
                        LatLng(lastLocation.first, lastLocation.second),
                        15f
                    )
                } else {
                    android.util.Log.d("MapScreen", "No saved location, using default Belgrade")
                    CameraPosition.fromLatLngZoom(LatLng(44.8125, 20.4612), 13f)
                }
            }

            val cameraPositionState = rememberCameraPositionState {
                position = initialPosition ?: myLocation?.let {
                    CameraPosition.fromLatLngZoom(LatLng(it.latitude, it.longitude), 17f)
                } ?: CameraPosition.fromLatLngZoom(LatLng(44.8125, 20.4612), 13f)
            }
            // Pametno auto-centrovanje: vraća se na tvoju lokaciju tek posle 15 sekundi neaktivnosti
            var hasAnimatedToCurrentLocation by remember { mutableStateOf(false) }
            var userInteractedWithMap by remember { mutableStateOf(false) }
            var lastInteractionTime by remember { mutableStateOf(0L) }
            var triggerAutoReturn by remember { mutableStateOf(0) }
            val autoReturnDelayMs = 20_000L

            // Animiraj kameru na trenutnu GPS lokaciju
            LaunchedEffect(myLocation, triggerAutoReturn) {
                myLocation?.let { loc ->
                    val currentTime = System.currentTimeMillis()
                    val timeSinceLastInteraction = if (lastInteractionTime > 0L) {
                        currentTime - lastInteractionTime
                    } else {
                        0L
                    }


                    val shouldAnimate = !hasAnimatedToCurrentLocation || triggerAutoReturn > 0

                    if (shouldAnimate) {
                        android.util.Log.d(
                            "MapScreen",
                            "✈️ Animating to GPS location: ${loc.latitude}, ${loc.longitude} " +
                                    "(reason: ${if (!hasAnimatedToCurrentLocation) "FIRST TIME" else "AUTO-RETURN after ${timeSinceLastInteraction/1000}s"})"
                        )
                        val newPosition = CameraPosition.fromLatLngZoom(
                            LatLng(loc.latitude, loc.longitude),
                            17f
                        )
                        cameraPositionState.animate(
                            update = com.google.android.gms.maps.CameraUpdateFactory.newCameraPosition(
                                newPosition
                            ),
                            durationMs = 1500
                        )
                        hasAnimatedToCurrentLocation = true
                        userInteractedWithMap = false // Reset interakcije
                        lastInteractionTime = 0L // Reset timer
                    }
                }
            }

            // Periodična provera da li treba vratiti kameru (svake 2 sekunde)
            LaunchedEffect(Unit) {
                while (true) {
                    kotlinx.coroutines.delay(2000) // Provera svake 2 sekunde

                    if (userInteractedWithMap && lastInteractionTime > 0L) {
                        val currentTime = System.currentTimeMillis()
                        val timeSinceLastInteraction = currentTime - lastInteractionTime

                        if (timeSinceLastInteraction > autoReturnDelayMs) {
                            android.util.Log.d(
                                "MapScreen",
                                "⏰ AUTO-RETURN TRIGGERED! User inactive for ${timeSinceLastInteraction / 1000}s"
                            )
                            triggerAutoReturn++
                        } else {
                            android.util.Log.d(
                                "MapScreen",
                                "⏱️ Waiting for auto-return: ${timeSinceLastInteraction / 1000}s / ${autoReturnDelayMs / 1000}s"
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    properties = MapProperties(
                        isMyLocationEnabled = true,
                        isBuildingEnabled = false
                    ),
                    uiSettings = MapUiSettings(
                        myLocationButtonEnabled = true,
                        zoomControlsEnabled = true,
                        mapToolbarEnabled = false,
                        compassEnabled = false,
                        indoorLevelPickerEnabled = false,
                        rotationGesturesEnabled = true,
                        scrollGesturesEnabled = true,
                        tiltGesturesEnabled = false,
                        zoomGesturesEnabled = true
                    ),
                    onMapLoaded = {
                        android.util.Log.d("MapScreen", "Map loaded successfully")
                    }
                ) {
                    // Detektuj kada se kamera pomeri (korisnik skroluje)
                    LaunchedEffect(cameraPositionState.isMoving) {
                        if (cameraPositionState.isMoving) {
                            userInteractedWithMap = true
                            lastInteractionTime = System.currentTimeMillis()
                            android.util.Log.d(
                                "MapScreen",
                                "User interacted with map - auto-return timer reset"
                            )
                        }
                    }

                    // Clustering za POI markere
                    val clusterItems = remember(filteredPois) {
                        filteredPois.map { poi ->
                            PoiClusterItem(
                                poi = poi,
                                itemPosition = LatLng(poi.lat, poi.lng),
                                itemTitle = poi.title,
                                itemSnippet = poi.description
                            )
                        }
                    }

                    Clustering(
                        items = clusterItems,
                        onClusterItemClick = { item ->
                            selectedPoi = item.poi
                            true
                        }
                    )

                    // Markeri za druge korisnike (plavi) - prikazuj samo aktivne (novije od 5 minuta)
                    val currentTime = System.currentTimeMillis()
                    val fiveMinutesAgo = currentTime - (5 * 60 * 1000) // 5 minuta u milisekundama

                    userLocations
                        .filter { userLoc ->
                            // Filtriraj: 1) nije trenutni korisnik, 2) novija lokacija od 5 min
                            (currentUid == null || userLoc.userId != currentUid) &&
                            userLoc.timestamp >= fiveMinutesAgo
                        }
                        .forEach { userLoc ->
                            // Izračunaj koliko je minuta prošlo
                            val minutesAgo = ((currentTime - userLoc.timestamp) / 1000 / 60).toInt()
                            val timeText = if (minutesAgo == 0) "upravo" else "pre $minutesAgo min"

                            key(userLoc.userId) {
                                Marker(
                                    state = MarkerState(
                                        position = LatLng(
                                            userLoc.latitude,
                                            userLoc.longitude
                                        )
                                    ),
                                    title = "Korisnik: ${userLoc.username}",
                                    snippet = "Poslednja lokacija: $timeText",
                                    icon = com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(
                                        com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE
                                    ),
                                    zIndex = 1f
                                )
                            }
                        }
                }

                selectedPoi?.let { poi ->
                    Card(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            if (poi.imageUrl.isNotBlank()) {
                                androidx.compose.foundation.Image(
                                    painter = coil.compose.rememberAsyncImagePainter(poi.imageUrl),
                                    contentDescription = "POI fotografija",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                                Spacer(Modifier.height(12.dp))
                            }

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
                                val username by viewModel.username.collectAsState()
                                val hasAlreadyAnswered =
                                    username != null && poi.answeredBy.contains(username)

                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Udaljenost: ${distance.toInt()}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (distance <= 50) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )

                                if (distance <= 50) {
                                    Spacer(Modifier.height(8.dp))

                                    if (hasAlreadyAnswered) {
                                        Card(
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Text(
                                                    "Već ste tačno odgovorili na ovaj kviz!",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = { showQuizDialog = true },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Odgovori na kviz")
                                        }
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

                if (selectedPoi == null && !showFilters) {
                    FloatingActionButton(
                        onClick = { showFilters = true },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Filteri")
                    }
                }

                if (showFilters) {
                    FilterPanel(
                        viewModel = viewModel,
                        filteredCount = filteredPois.size,
                        totalCount = allPois.size,
                        onDismiss = { showFilters = false },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }
            }
        }
    }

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
    var alreadyAnswered by remember { mutableStateOf(false) }
    val username by viewModel.username.collectAsState()

    LaunchedEffect(poi, username) {
        if (username != null) {
            alreadyAnswered = poi.answeredBy.contains(username)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kviz: ${poi.title}") },
        text = {
            Column {
                Text(poi.quizQuestion, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))

                if (alreadyAnswered && result == null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Već ste tačno odgovorili na ovaj kviz!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                } else if (result == null) {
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
            if (result == null && !alreadyAnswered) {
                Button(
                    onClick = {
                        if (username != null && userAnswer.isNotBlank()) {
                            isChecking = true
                            viewModel.answerQuiz(
                                poi.firestoreId,
                                username!!,
                                userAnswer
                            ) { correct ->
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
            if (result == null && !alreadyAnswered) {
                TextButton(onClick = onDismiss) {
                    Text("Odustani")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterPanel(
    viewModel: AppViewModel,
    filteredCount: Int,
    totalCount: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filterTitle by viewModel.filterTitle.collectAsState()
    val filterDescription by viewModel.filterDescription.collectAsState()
    val filterCategory by viewModel.filterCategory.collectAsState()
    val filterAuthor by viewModel.filterAuthor.collectAsState()
    val radiusMeters by viewModel.radiusMeters.collectAsState()
    val uniqueAuthors by viewModel.uniqueAuthors.collectAsState()
    val uniqueCategories by viewModel.uniqueCategories.collectAsState()

    var expandedAuthor by remember { mutableStateOf(false) }
    var expandedCategory by remember { mutableStateOf(false) }
    var showAllRadius by remember { mutableStateOf(radiusMeters > 1000.0) }

    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Pretraživanje i filteri",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Zatvori")
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "Prikazano: $filteredCount od $totalCount lokacija",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = filterTitle,
                onValueChange = { viewModel.updateFilterTitle(it) },
                label = { Text("Pretraži po nazivu") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = filterDescription,
                onValueChange = { viewModel.updateFilterDescription(it) },
                label = { Text("Pretraži po opisu") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(Modifier.height(8.dp))

            ExposedDropdownMenuBox(
                expanded = expandedCategory,
                onExpandedChange = { expandedCategory = it }
            ) {
                OutlinedTextField(
                    value = filterCategory,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Filtriraj po kategoriji") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCategory) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                )
                ExposedDropdownMenu(
                    expanded = expandedCategory,
                    onDismissRequest = { expandedCategory = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Sve kategorije") },
                        onClick = {
                            viewModel.updateFilterCategory("")
                            expandedCategory = false
                        }
                    )
                    uniqueCategories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category) },
                            onClick = {
                                viewModel.updateFilterCategory(category)
                                expandedCategory = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            ExposedDropdownMenuBox(
                expanded = expandedAuthor,
                onExpandedChange = { expandedAuthor = it }
            ) {
                OutlinedTextField(
                    value = filterAuthor,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Filtriraj po autoru") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedAuthor) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                )
                ExposedDropdownMenu(
                    expanded = expandedAuthor,
                    onDismissRequest = { expandedAuthor = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Svi autori") },
                        onClick = {
                            viewModel.updateFilterAuthor("")
                            expandedAuthor = false
                        }
                    )
                    uniqueAuthors.forEach { author ->
                        DropdownMenuItem(
                            text = { Text(author) },
                            onClick = {
                                viewModel.updateFilterAuthor(author)
                                expandedAuthor = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (showAllRadius) "Radijus: Prikaži sve" else "Radijus: ${radiusMeters.toInt()}m",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Prikaži sve", style = MaterialTheme.typography.bodySmall)
                    Checkbox(
                        checked = showAllRadius,
                        onCheckedChange = { checked ->
                            showAllRadius = checked
                            if (checked) {
                                viewModel.updateRadius(10000.0)
                            } else {
                                viewModel.updateRadius(500.0)
                            }
                        }
                    )
                }
            }

            if (!showAllRadius) {
                Slider(
                    value = radiusMeters.toFloat(),
                    onValueChange = { viewModel.updateRadius(it.toDouble()) },
                    valueRange = 100f..1000f,
                    steps = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("100m", style = MaterialTheme.typography.bodySmall)
                    Text("1000m", style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.updateFilterTitle("")
                        viewModel.updateFilterDescription("")
                        viewModel.updateFilterCategory("")
                        viewModel.updateFilterAuthor("")
                        viewModel.updateRadius(1000.0)
                        showAllRadius = false
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Obriši filtere")
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Primeni")
                }
            }
        }
    }
}
