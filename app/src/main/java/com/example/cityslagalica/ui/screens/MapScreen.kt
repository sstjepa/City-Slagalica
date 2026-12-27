// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cityslagalica.R
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.data.UserLocationEntity
import com.example.cityslagalica.ui.components.CircleButton
import com.example.cityslagalica.ui.components.ContentMaxWidth
import com.example.cityslagalica.ui.components.DialogButton
import com.example.cityslagalica.ui.components.FilterSheet
import com.example.cityslagalica.ui.components.FullScreenMessage
import com.example.cityslagalica.ui.components.PlaceDetails
import com.example.cityslagalica.ui.components.PlaceSearchField
import com.example.cityslagalica.ui.components.PrimaryButton
import com.example.cityslagalica.ui.components.QuizSheet
import com.example.cityslagalica.ui.components.ScreenInsets
import com.example.cityslagalica.ui.components.ScreenMargin
import com.example.cityslagalica.ui.theme.softShadow
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.viewmodel.AppViewModel
import com.example.cityslagalica.viewmodel.Session
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.clustering.ClusterManager
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.clustering.Clustering
import com.google.maps.android.compose.currentCameraPositionState
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun MapScreen(
    viewModel: AppViewModel,
    askLocationPermission: () -> Unit,
    isVisible: Boolean,
    placesAdded: Int,
    bottomPadding: Dp
) {
    val hasPermission by viewModel.hasLocationPermission.collectAsState()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsState()
    var showPermissionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(hasPermission, hasNotificationPermission, isVisible) {
        if (isVisible && hasPermission && !hasNotificationPermission && !viewModel.notificationPromptShown) {
            viewModel.notificationPromptShown = true
            showPermissionDialog = true
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("Obaveštenja u blizini mesta") },
            text = {
                Text("Telefon će vam javiti kad priđete mestu čije pitanje još niste rešili.", style = MaterialTheme.typography.bodyLarge)
            },
            confirmButton = {
                DialogButton("Uključi", onClick = {
                    showPermissionDialog = false
                    askLocationPermission()
                })
            },
            dismissButton = { DialogButton("Ne sada", onClick = { showPermissionDialog = false }) }
        )
    }

    if (hasPermission) {
        PlacesMap(viewModel, isVisible, placesAdded, bottomPadding)
    } else {
        FullScreenMessage(
            "Gde se nalazite?",
            "Mapa prikazuje mesta oko vas, a pitanje se otključava kad do mesta dođete.",
            bottomPadding
        ) {
            PrimaryButton("Dozvoli lokaciju", askLocationPermission)
        }
    }
}

@Composable
private fun PlacesMap(viewModel: AppViewModel, isVisible: Boolean, placesAdded: Int, bottomPadding: Dp) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val myLocation by viewModel.myLocation.collectAsState()
    val allPois = viewModel.allPois.collectAsState().value.orEmpty()
    val filteredPois = viewModel.filteredPois.collectAsState().value.orEmpty()
    val filter by viewModel.filter.collectAsState()
    val userLocations by viewModel.userLocations.collectAsStateWithLifecycle()
    val uid by viewModel.currentUid.collectAsState()
    val isDark = isSystemInDarkTheme()

    var selectedId by remember { mutableStateOf<String?>(null) }
    var showQuiz by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    val selected = allPois.find { it.firestoreId == selectedId }

    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(44.8125, 20.4612), 13f) // Beograd
    }
    var returnToUser by remember { mutableStateOf(true) }
    val isLookingAround = selected != null || filter.query.isNotBlank()
    FollowUser(viewModel, camera, returnToUser, isVisible, isLookingAround) { returnToUser = it }

    // Novo mesto je tamo gde je korisnik
    LaunchedEffect(placesAdded) {
        if (placesAdded > 0) returnToUser = true
    }

    val icons = MaterialTheme.colorScheme.let { colors ->
        remember(colors.primary) { MarkerIcons(context, colors.primary, colors.surface) }
    }
    val topPadding = ScreenInsets.asPaddingValues().calculateTopPadding() + 64.dp // ispod pretrage
    val window = LocalWindowInfo.current.containerSize
    val windowHeight = with(density) { window.height.toDp() }
    var cardOrigin by remember { mutableStateOf(TransformOrigin(.5f, 0f)) }
    var cardHeight by remember { mutableIntStateOf(0) }
    BackHandler(enabled = isVisible && selected != null) { selectedId = null }

    // Kad pretraga ne nađe ništa u vidljivom delu grada, pokaži najbliži rezultat
    LaunchedEffect(filter, filteredPois) {
        if (!filter.isActive || filteredPois.isEmpty()) return@LaunchedEffect
        delay(400) // dok korisnik kuca
        val visible = camera.projection?.visibleRegion?.latLngBounds ?: return@LaunchedEffect
        if (filteredPois.any { LatLng(it.lat, it.lng) in visible }) return@LaunchedEffect
        val center = camera.position.target.let { GeoPoint(it.latitude, it.longitude) }
        val nearest = filteredPois.minBy { distanceMeters(center, GeoPoint(it.lat, it.lng)) }
        camera.animate(CameraUpdateFactory.newLatLng(LatLng(nearest.lat, nearest.lng)), 600)
    }

    // Tek kad se zna visina kartice, zna se i gde je sredina slobodnog dela mape
    LaunchedEffect(selected?.firestoreId, cardHeight) {
        if (selected != null && cardHeight > 0) {
            camera.animate(CameraUpdateFactory.newLatLng(LatLng(selected.lat, selected.lng)), 300)
        }
    }

    Box(Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            contentDescription = "Mapa sa mestima",
            cameraPositionState = camera,
            contentPadding = PaddingValues(
                top = topPadding,
                bottom = bottomPadding + if (selected == null) 0.dp else with(density) { cardHeight.toDp() }
            ),
            properties = remember(isDark) {
                MapProperties(
                    isMyLocationEnabled = true,
                    isBuildingEnabled = false,
                    mapStyleOptions = MapStyleOptions(if (isDark) DARK_MAP else QUIET_MAP)
                )
            },
            uiSettings = remember {
                MapUiSettings(
                    myLocationButtonEnabled = false,
                    zoomControlsEnabled = false,
                    mapToolbarEnabled = false,
                    compassEnabled = false,
                    indoorLevelPickerEnabled = false,
                    tiltGesturesEnabled = false
                )
            },
            onMapClick = { selectedId = null }
        ) {
            PlaceMarkers(
                items = remember(filteredPois, uid) { filteredPois.map { PlaceItem(it, isSolved = uid in it.answeredBy) } },
                icons = icons,
                onPlaceClick = { place ->
                    camera.projection?.toScreenLocation(place.position)?.let {
                        cardOrigin = TransformOrigin((it.x.toFloat() / window.width).coerceIn(0f, 1f), 0f)
                    }
                    selectedId = place.poi.firestoreId
                },
                onGroupClick = { position ->
                    scope.launch { camera.animate(CameraUpdateFactory.newLatLngZoom(position, camera.position.zoom + 2), 300) }
                }
            )
            PlayerMarkers(userLocations.filter { it.userId != uid }, icons)
        }

        Row(
            Modifier
                .windowInsetsPadding(ScreenInsets)
                .padding(horizontal = ScreenMargin, vertical = 8.dp)
                .widthIn(max = ContentMaxWidth)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlaceSearchField(
                filter = filter,
                onFilterChange = viewModel::updateFilter,
                onOpenFilters = { showFilters = true },
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.weight(1f).softShadow(CircleShape)
            )
            CircleButton(R.drawable.ic_locate, "Moja lokacija", isFloating = true, onClick = {
                selectedId = null
                returnToUser = true
            })
        }

        // Kartica pamti poslednje mesto dok izlazi sa ekrana
        var shown by remember { mutableStateOf(selected) }
        if (selected != null) shown = selected
        AnimatedVisibility(
            visible = selected != null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding - 16.dp),
            // Kartica se širi od oznake koja je dodirnuta, i može da se vrati na pola puta
            enter = scaleIn(spring(stiffness = Spring.StiffnessMediumLow), initialScale = .88f, transformOrigin = cardOrigin) + fadeIn(tween(140)),
            exit = scaleOut(spring(stiffness = Spring.StiffnessMedium), targetScale = .92f, transformOrigin = cardOrigin) + fadeOut(tween(120))
        ) {
            shown?.let { poi ->
                Surface(
                    Modifier
                        .onSizeChanged { cardHeight = it.height }
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(8.dp)
                        .widthIn(max = ContentMaxWidth)
                        .fillMaxWidth()
                        .softShadow(MaterialTheme.shapes.extraLarge)
                        .heightIn(max = minOf(windowHeight * .62f, windowHeight - topPadding - bottomPadding)),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    PlaceDetails(
                        poi = poi,
                        distance = myLocation?.let {
                            distanceMeters(GeoPoint(it.latitude, it.longitude), GeoPoint(poi.lat, poi.lng))
                        },
                        isSolved = uid in poi.answeredBy,
                        onUnlocked = { viewModel.wakeUp(ServerFunction.ANSWER_QUIZ) },
                        onAnswer = { showQuiz = true },
                        onClose = { selectedId = null },
                        modifier = Modifier.padding(horizontal = ScreenMargin - 8.dp, vertical = 12.dp) // sadržaj na istoj liniji kao pretraga
                    )
                }
            }
        }
    }

    if (showFilters) PlaceFilters(viewModel, filteredPois.size, onDismiss = { showFilters = false })
    if (showQuiz && selected != null) {
        PlaceQuiz(viewModel, selected.firestoreId, onDismiss = { showQuiz = false })
    }
}

@Composable
fun PlaceFilters(viewModel: AppViewModel, resultCount: Int, onDismiss: () -> Unit) {
    val filter by viewModel.filter.collectAsState()
    val categories by viewModel.uniqueCategories.collectAsState()
    val authors by viewModel.uniqueAuthors.collectAsState()
    FilterSheet(filter, viewModel::updateFilter, categories, authors, resultCount, onDismiss)
}

@Composable
fun PlaceQuiz(viewModel: AppViewModel, placeId: String, onDismiss: () -> Unit) {
    val pois = viewModel.allPois.collectAsState().value.orEmpty()
    val uid by viewModel.currentUid.collectAsState()
    val session by viewModel.session.collectAsState()
    val poi = pois.find { it.firestoreId == placeId } ?: return
    QuizSheet(
        poi = poi,
        // Server je možda već upisao odgovor, a lista još nije stigla
        solvedCount = pois.count { uid in it.answeredBy || it.firestoreId == placeId },
        points = (session as? Session.Ready)?.user?.points ?: 0,
        checkAnswer = { answer, onResult -> viewModel.answerQuiz(placeId, answer, onResult) },
        onDismiss = onDismiss
    )
}

/** Drži mapu na korisniku: pri otvaranju, na dugme i 20 sekundi pošto prestane da pomera mapu. */
@Composable
private fun FollowUser(
    viewModel: AppViewModel,
    camera: CameraPositionState,
    returnToUser: Boolean,
    isVisible: Boolean,
    isLookingAround: Boolean,
    onReturnChange: (Boolean) -> Unit
) {
    val myLocation by viewModel.myLocation.collectAsState()
    val shouldReturn by rememberUpdatedState(returnToUser)

    // Dok nema GPS signala prikaži poslednju sačuvanu lokaciju
    LaunchedEffect(Unit) {
        val (lat, lng) = viewModel.getLastSavedLocation() ?: return@LaunchedEffect
        if (shouldReturn && myLocation == null) {
            camera.position = CameraPosition.fromLatLngZoom(LatLng(lat, lng), 15f)
        }
    }

    LaunchedEffect(returnToUser) {
        if (!returnToUser) return@LaunchedEffect
        val location = snapshotFlow { myLocation }.filterNotNull().first()
        val target = LatLng(location.latitude, location.longitude)
        try {
            if (camera.cameraMoveStartedReason == CameraMoveStartedReason.NO_MOVEMENT_YET) {
                // Mapa se tek otvara. Animacija bi krenula sa prikaza celog sveta, a njen kraj se ne bi
                // registrovao, pa bi oznake ostale grupisane i van ekrana dok korisnik ne pomeri mapu
                camera.position = CameraPosition.fromLatLngZoom(target, 17f)
            } else {
                camera.animate(CameraUpdateFactory.newLatLngZoom(target, 17f), 600)
            }
        } finally {
            onReturnChange(false) // i kad korisnik prekine animaciju pomeranjem mape
        }
    }

    LaunchedEffect(camera.isMoving, isVisible, isLookingAround) {
        val wasMoved = camera.cameraMoveStartedReason in
            setOf(CameraMoveStartedReason.GESTURE, CameraMoveStartedReason.API_ANIMATION)
        if (isVisible && !isLookingAround && !camera.isMoving && wasMoved) {
            delay(20_000)
            onReturnChange(true)
        }
    }
}

@OptIn(MapsComposeExperimentalApi::class)
@Composable
@GoogleMapComposable
private fun PlaceMarkers(
    items: List<PlaceItem>,
    icons: MarkerIcons,
    onPlaceClick: (PlaceItem) -> Unit,
    onGroupClick: (LatLng) -> Unit
) {
    val context = LocalContext.current
    val currentOnPlaceClick by rememberUpdatedState(onPlaceClick)
    val currentOnGroupClick by rememberUpdatedState(onGroupClick)
    var manager by remember { mutableStateOf<ClusterManager<PlaceItem>?>(null) }
    MapEffect(icons) { map ->
        manager = ClusterManager<PlaceItem>(context, map).apply {
            renderer = PlaceRenderer(context, map, this, icons)
            setOnClusterItemClickListener { currentOnPlaceClick(it); true }
            setOnClusterClickListener { currentOnGroupClick(it.position); true }
        }
    }
    manager?.let { Clustering(items = items, clusterManager = it) }

    // Prvi skok kamere na korisnika biblioteka ne primeti, pa bi grupe ostale izračunate za pogrešan zum
    val camera = currentCameraPositionState
    LaunchedEffect(manager) {
        snapshotFlow { camera.isMoving to camera.position.zoom }.collect { (isMoving, _) ->
            if (!isMoving) manager?.onCameraIdle()
        }
    }
}

@Composable
@GoogleMapComposable
private fun PlayerMarkers(players: List<UserLocationEntity>, icons: MarkerIcons) {
    val now = System.currentTimeMillis()
    players.filter { now - it.timestamp < 5 * 60 * 1000 }.forEach { player ->
        key(player.userId) {
            val minutes = (now - player.timestamp) / 60_000
            Marker(
                state = rememberUpdatedMarkerState(position = LatLng(player.latitude, player.longitude)),
                contentDescription = "Igrač ${player.username}",
                title = player.username,
                snippet = if (minutes == 0L) "Ovde je sada" else "Ovde pre $minutes\u00A0min",
                icon = icons.player(player.username),
                anchor = Offset(.5f, .5f),
                zIndex = 1f
            )
        }
    }
}

// Bez prodavnica i stajališta, da se mesta iz igre odmah vide
private const val QUIET_MAP = """[
  {"featureType": "poi.business", "stylers": [{"visibility": "off"}]},
  {"featureType": "transit", "elementType": "labels.icon", "stylers": [{"visibility": "off"}]}
]"""

private const val DARK_MAP = """[
  {"elementType": "geometry", "stylers": [{"color": "#121113"}]},
  {"elementType": "labels.text.fill", "stylers": [{"color": "#A9A6AF"}]},
  {"elementType": "labels.text.stroke", "stylers": [{"color": "#121113"}]},
  {"elementType": "labels.icon", "stylers": [{"visibility": "off"}]},
  {"featureType": "road", "elementType": "geometry", "stylers": [{"color": "#302E33"}]},
  {"featureType": "poi.park", "elementType": "geometry", "stylers": [{"color": "#17211A"}]},
  {"featureType": "water", "elementType": "geometry", "stylers": [{"color": "#0E1826"}]},
  {"featureType": "poi.business", "stylers": [{"visibility": "off"}]}
]"""
