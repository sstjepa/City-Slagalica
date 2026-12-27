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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.ui.components.ContentMaxWidth
import com.example.cityslagalica.ui.components.EmptyMessage
import com.example.cityslagalica.ui.components.Hairline
import com.example.cityslagalica.ui.components.PieceMark
import com.example.cityslagalica.ui.components.PlaceDetails
import com.example.cityslagalica.ui.components.PlacePhoto
import com.example.cityslagalica.ui.components.PlaceSearchField
import com.example.cityslagalica.ui.components.TextLink
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.PoiFilter
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.util.formatDistance
import com.example.cityslagalica.viewmodel.AppViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PoiListScreen(viewModel: AppViewModel, bottomPadding: Dp) {
    val pois by viewModel.filteredPois.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val myLocation by viewModel.myLocation.collectAsState()
    val uid by viewModel.currentUid.collectAsState()
    var showFilters by remember { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var quizId by rememberSaveable { mutableStateOf<String?>(null) }

    // Najbliže mesto je prvo, a bez GPS-a najnovije
    val places = remember(pois, myLocation) {
        val here = myLocation?.let { GeoPoint(it.latitude, it.longitude) }
        pois?.map { it to here?.let { me -> distanceMeters(me, GeoPoint(it.lat, it.lng)) } }
            ?.let { list -> if (here == null) list else list.sortedBy { it.second } }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                item {
                    Text(
                        "Mesta",
                        Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
                stickyHeader {
                    Box(Modifier.background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        PlaceSearchField(
                            filter = filter,
                            onFilterChange = viewModel::updateFilter,
                            onOpenFilters = { showFilters = true },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                items(places.orEmpty(), key = { it.first.firestoreId }) { (poi, distance) ->
                    PlaceRow(
                        poi, distance,
                        isSolved = uid in poi.answeredBy,
                        onClick = { openId = poi.firestoreId },
                        modifier = Modifier.animateItem()
                    )
                }
                if (places?.isEmpty() == true) item {
                    if (filter.isActive) {
                        EmptyMessage("Nema takvog mesta", "Promenite pretragu ili filtere") {
                            TextLink("Obriši filtere", onClick = { viewModel.updateFilter(PoiFilter()) })
                        }
                    } else {
                        EmptyMessage("Još nema mesta", "Prvo mesto dodajete na kartici Dodaj")
                    }
                }
            }
        }
    }

    if (showFilters) PlaceFilters(viewModel, pois.orEmpty().size, onDismiss = { showFilters = false })

    places?.find { it.first.firestoreId == openId }?.let { (poi, distance) ->
        ModalBottomSheet(
            onDismissRequest = { openId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            PlaceDetails(
                poi = poi,
                distance = distance,
                isSolved = uid in poi.answeredBy,
                onUnlocked = { viewModel.wakeUp(ServerFunction.ANSWER_QUIZ) },
                onAnswer = {
                    openId = null
                    quizId = poi.firestoreId
                },
                onClose = { openId = null },
                modifier = Modifier.padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 16.dp)
            )
        }
    }
    quizId?.let { PlaceQuiz(viewModel, it, onDismiss = { quizId = null }) }
}

@Composable
private fun PlaceRow(poi: PoiEntity, distance: Double?, isSolved: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier.clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlacePhoto(poi.imageUrl, Modifier.size(60.dp).clip(MaterialTheme.shapes.small))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(poi.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(poi.category.replaceFirstChar(Char::uppercase), distance?.let(::formatDistance)).joinToString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PieceMark(isSolved)
        }
        Hairline(Modifier.padding(start = 94.dp))
    }
}
