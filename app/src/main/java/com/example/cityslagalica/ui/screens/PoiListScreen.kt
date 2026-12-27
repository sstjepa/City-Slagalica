package com.example.cityslagalica.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.viewmodel.AppViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoiListScreen(viewModel: AppViewModel) {
    val filteredPois by viewModel.filteredPois.collectAsState()
    val allPois by viewModel.allPois.collectAsState()
    var showFilters by remember { mutableStateOf(false) }
    var selectedPoi by remember { mutableStateOf<PoiEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lista Objekata (${filteredPois.size})") },
                actions = {
                    IconButton(onClick = { showFilters = !showFilters }) {
                        Icon(
                            if (showFilters) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (showFilters) "Zatvori filtere" else "Otvori filtere"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (filteredPois.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Nema objekata koji odgovaraju filterima",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredPois, key = { it.firestoreId }) { poi ->
                            PoiListItem(
                                poi = poi,
                                onClick = { selectedPoi = poi }
                            )
                        }
                    }
                }
            }

            if (showFilters) {
                PoiFilterPanel(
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

    selectedPoi?.let { poi ->
        PoiDetailsDialog(
            poi = poi,
            onDismiss = { selectedPoi = null }
        )
    }
}

@Composable
fun PoiListItem(
    poi: PoiEntity,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            if (poi.imageUrl.isNotBlank()) {
                androidx.compose.foundation.Image(
                    painter = coil.compose.rememberAsyncImagePainter(poi.imageUrl),
                    contentDescription = "POI fotografija",
                    modifier = Modifier
                        .size(80.dp)
                        .padding(end = 12.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = poi.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = poi.description,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2
                        )
                    }

                    AssistChip(
                        onClick = { },
                        label = { Text(poi.category) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = poi.author,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = formatDate(poi.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${poi.scoreValue}p",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoiFilterPanel(
    viewModel: AppViewModel,
    filteredCount: Int,
    totalCount: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                .verticalScroll(rememberScrollState())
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
                        viewModel.updateFilterCategory("")
                        viewModel.updateFilterAuthor("")
                        viewModel.updateRadius(10000.0)
                        showAllRadius = true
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

@Composable
fun PoiDetailsDialog(
    poi: PoiEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(poi.title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (poi.imageUrl.isNotBlank()) {
                    androidx.compose.foundation.Image(
                        painter = coil.compose.rememberAsyncImagePainter(poi.imageUrl),
                        contentDescription = "POI fotografija",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                    Spacer(Modifier.height(8.dp))
                }

                Text(
                    text = poi.description,
                    style = MaterialTheme.typography.bodyMedium
                )

                HorizontalDivider()

                DetailRow(icon = Icons.Default.Info, label = "Kategorija", value = poi.category)
                DetailRow(icon = Icons.Default.Person, label = "Autor", value = poi.author)
                DetailRow(icon = Icons.Default.DateRange, label = "Kreiran", value = formatDate(poi.createdAt))
                DetailRow(icon = Icons.Default.Refresh, label = "Poslednja interakcija", value = formatDate(poi.lastInteractionAt))
                DetailRow(icon = Icons.Default.Star, label = "Vrednost", value = "${poi.scoreValue} poena")

                HorizontalDivider()

                Text(
                    text = "Kviz pitanje:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = poi.quizQuestion,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Zatvori")
            }
        }
    )
}

@Composable
fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
