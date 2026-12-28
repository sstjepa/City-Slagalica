// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.data.PlaceState
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.ui.components.ContentMaxWidth
import com.example.cityslagalica.ui.components.EmptyMessage
import com.example.cityslagalica.ui.components.Hairline
import com.example.cityslagalica.ui.components.PieceMark
import com.example.cityslagalica.ui.components.PlaceDetails
import com.example.cityslagalica.ui.components.PlacePhoto
import com.example.cityslagalica.ui.components.PlaceSearchField
import com.example.cityslagalica.ui.components.ScreenMargin
import com.example.cityslagalica.ui.components.ScreenSurface
import com.example.cityslagalica.ui.components.Skeleton
import com.example.cityslagalica.ui.components.SkeletonRows
import com.example.cityslagalica.ui.components.TextLink
import com.example.cityslagalica.ui.components.staggered
import com.example.cityslagalica.ui.theme.tabular
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.PoiFilter
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.viewmodel.AppViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PoiListScreen(viewModel: AppViewModel, bottomPadding: Dp, onAddPlace: () -> Unit) {
    val places by viewModel.nearbyPlaces.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val uid by viewModel.currentUid.collectAsState()
    var showFilters by remember { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var quizId by rememberSaveable { mutableStateOf<String?>(null) }

    // Redovi ulaze jedan za drugim samo kad se lista čekala
    var isEntering by remember { mutableStateOf(places == null) }
    if (places != null) LaunchedEffect(Unit) {
        delay(800)
        isEntering = false
    }

    ScreenSurface {
        LazyColumn(
            Modifier.widthIn(max = ContentMaxWidth).fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            item {
                Text(
                    "Mesta",
                    Modifier.padding(start = ScreenMargin, top = 24.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.headlineLarge
                )
            }
            stickyHeader {
                Box(Modifier.background(MaterialTheme.colorScheme.background).padding(horizontal = ScreenMargin, vertical = 8.dp)) {
                    PlaceSearchField(
                        filter = filter,
                        onFilterChange = viewModel::updateFilter,
                        onOpenFilters = { showFilters = true },
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (places == null) item {
                Skeleton { SkeletonRows(6, PHOTO_SIZE, MaterialTheme.shapes.small, ROW_HEIGHT, ScreenMargin) }
            }
            itemsIndexed(places.orEmpty(), key = { _, place -> place.poi.firestoreId }) { index, (poi, distance) ->
                PlaceRow(
                    poi, distance,
                    state = poi.stateFor(uid),
                    onClick = { openId = poi.firestoreId },
                    modifier = Modifier.staggered(index, isEntering).animateItem()
                )
            }
            if (places?.isEmpty() == true) item {
                if (filter.isActive) {
                    EmptyMessage("Nema takvog mesta", "Nijedno mesto ne odgovara pretrazi i filterima.") {
                        TextLink("Obriši filtere", onClick = { viewModel.updateFilter(PoiFilter()) })
                    }
                } else {
                    EmptyMessage("Još nema mesta", "Ovde će biti sva mesta u gradu koja kriju pitanje.") {
                        TextLink("Dodaj prvo mesto", onAddPlace)
                    }
                }
            }
        }
    }

    if (showFilters) PlaceFilters(viewModel, places.orEmpty().size, onDismiss = { showFilters = false })

    places?.find { it.poi.firestoreId == openId }?.poi?.let { poi ->
        val myLocation by viewModel.myLocation.collectAsState()
        val distance = myLocation?.let { distanceMeters(GeoPoint(it.latitude, it.longitude), GeoPoint(poi.lat, poi.lng)) }
        ModalBottomSheet(
            onDismissRequest = { openId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            PlaceDetails(
                poi = poi,
                distance = distance,
                state = poi.stateFor(uid),
                onUnlocked = { viewModel.wakeUp(ServerFunction.ANSWER_QUIZ) },
                onAnswer = {
                    openId = null
                    quizId = poi.firestoreId
                },
                onClose = { openId = null },
                modifier = Modifier.padding(horizontal = ScreenMargin).navigationBarsPadding().padding(bottom = 16.dp)
            )
        }
    }
    quizId?.let { PlaceQuiz(viewModel, it, onDismiss = { quizId = null }) }
}

private val PHOTO_SIZE = 60.dp
private val ROW_HEIGHT = 80.dp

@Composable
private fun PlaceRow(poi: PoiEntity, distance: String?, state: PlaceState, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier.clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(horizontal = ScreenMargin, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlacePhoto(
                poi, Modifier.size(PHOTO_SIZE).clip(MaterialTheme.shapes.small),
                description = "Fotografija".takeIf { poi.imageUrl.isNotBlank() }
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(poi.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(poi.category.replaceFirstChar(Char::uppercase), distance).joinToString(),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PieceMark(state)
        }
        Hairline(Modifier.padding(start = ScreenMargin + PHOTO_SIZE + 14.dp, end = ScreenMargin)) // ispod teksta i ikone
    }
}
