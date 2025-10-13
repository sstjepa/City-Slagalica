package com.example.cityslagalica.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
    val filterAuthor by viewModel.filterAuthor.collectAsState()
    val filterCategory by viewModel.filterCategory.collectAsState()
    val radiusMeters by viewModel.radiusMeters.collectAsState()
    val filterByLastInteraction by viewModel.filterByLastInteraction.collectAsState()

    var showFilterDialog by remember { mutableStateOf(false) }
    var selectedPoi by remember { mutableStateOf<PoiEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lista Objekata (${filteredPois.size})") },
                actions = {
                    IconButton(onClick = { showFilterDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Filteri")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (filterAuthor.isNotBlank() || filterCategory.isNotBlank() || radiusMeters <= 1000) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filterAuthor.isNotBlank()) {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateFilterAuthor("") },
                            label = { Text("Autor: $filterAuthor") },
                            trailingIcon = {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Ukloni filter",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    if (filterCategory.isNotBlank()) {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateFilterCategory("") },
                            label = { Text("Kategorija: $filterCategory") },
                            trailingIcon = {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Ukloni filter",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    if (radiusMeters <= 1000) {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateRadius(10000.0) },
                            label = { Text("Radius: ${radiusMeters.toInt()}m") },
                            trailingIcon = {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Ukloni filter",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }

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
    }

    if (showFilterDialog) {
        FilterDialog(
            viewModel = viewModel,
            onDismiss = { showFilterDialog = false }
        )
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
            // Fotografija POI-a ako postoji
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
                Divider()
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
fun FilterDialog(
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val filterAuthor by viewModel.filterAuthor.collectAsState()
    val filterCategory by viewModel.filterCategory.collectAsState()
    val radiusMeters by viewModel.radiusMeters.collectAsState()
    val filterByLastInteraction by viewModel.filterByLastInteraction.collectAsState()
    val allPois by viewModel.allPois.collectAsState()

    var localAuthor by remember { mutableStateOf(filterAuthor) }
    var localCategory by remember { mutableStateOf(filterCategory) }
    var localRadius by remember { mutableStateOf(radiusMeters) }

    val uniqueAuthors = remember(allPois) {
        allPois.map { it.author }.distinct().sorted()
    }
    val uniqueCategories = remember(allPois) {
        allPois.map { it.category }.distinct().sorted()
    }

    var authorMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filteri") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = authorMenuExpanded,
                    onExpandedChange = { authorMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = localAuthor,
                        onValueChange = { localAuthor = it },
                        label = { Text("Autor") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = authorMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                    )

                    ExposedDropdownMenu(
                        expanded = authorMenuExpanded,
                        onDismissRequest = { authorMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Svi autori") },
                            onClick = {
                                localAuthor = ""
                                authorMenuExpanded = false
                            }
                        )
                        uniqueAuthors.forEach { author ->
                            DropdownMenuItem(
                                text = { Text(author) },
                                onClick = {
                                    localAuthor = author
                                    authorMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = categoryMenuExpanded,
                    onExpandedChange = { categoryMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = localCategory,
                        onValueChange = { localCategory = it },
                        label = { Text("Kategorija") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                    )

                    ExposedDropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Sve kategorije") },
                            onClick = {
                                localCategory = ""
                                categoryMenuExpanded = false
                            }
                        )
                        uniqueCategories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category) },
                                onClick = {
                                    localCategory = category
                                    categoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Column {
                    Text(
                        "Radius: ${localRadius.toInt()}m",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = localRadius.toFloat(),
                        onValueChange = { localRadius = it.toDouble() },
                        valueRange = 10f..1000f,
                        steps = 99
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filtriraj po poslednjoj interakciji")
                    Switch(
                        checked = filterByLastInteraction,
                        onCheckedChange = { viewModel.toggleFilterByLastInteraction() }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                viewModel.updateFilterAuthor(localAuthor)
                viewModel.updateFilterCategory(localCategory)
                viewModel.updateRadius(localRadius)
                onDismiss()
            }) {
                Text("Primeni")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                viewModel.updateFilterAuthor("")
                viewModel.updateFilterCategory("")
                viewModel.updateRadius(1000.0)
                viewModel.updateFilterDateFrom(null)
                viewModel.updateFilterDateTo(null)
                onDismiss()
            }) {
                Text("Resetuj")
            }
        }
    )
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

                Divider()

                DetailRow(icon = Icons.Default.Info, label = "Kategorija", value = poi.category)
                DetailRow(icon = Icons.Default.Person, label = "Autor", value = poi.author)
                DetailRow(icon = Icons.Default.DateRange, label = "Kreiran", value = formatDate(poi.createdAt))
                DetailRow(icon = Icons.Default.Refresh, label = "Poslednja interakcija", value = formatDate(poi.lastInteractionAt))
                DetailRow(icon = Icons.Default.Star, label = "Vrednost", value = "${poi.scoreValue} poena")

                Divider()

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
