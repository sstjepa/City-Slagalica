package com.example.cityslagalica.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.data.UserScoreEntity
import com.example.cityslagalica.viewmodel.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(viewModel: AppViewModel) {
    val leaderboard by viewModel.leaderboard.collectAsState()
    val filteredLeaderboard by viewModel.filteredLeaderboard.collectAsState()
    val currentUsername by viewModel.username.collectAsState()
    var showFilters by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rang Lista") },
                actions = {
                    IconButton(onClick = { showFilters = true }) {
                        Icon(Icons.Default.Search, contentDescription = "Filteri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Takmičite se sa drugim istraživačima!",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Prikazano: ${filteredLeaderboard.size} od ${leaderboard.size} korisnika",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (filteredLeaderboard.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                if (leaderboard.isEmpty()) "Rang lista je prazna" else "Nema korisnika koji zadovoljavaju filtere",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            Text(
                                if (leaderboard.isEmpty()) "Budite prvi!" else "Promenite filtere",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        itemsIndexed(filteredLeaderboard) { index, user ->
                            LeaderboardItem(
                                rank = index + 1,
                                user = user,
                                isCurrentUser = user.username == currentUsername
                            )
                            if (index < filteredLeaderboard.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            }
                        }
                    }
                }
            }

            if (showFilters) {
                LeaderboardFilterPanel(
                    viewModel = viewModel,
                    filteredCount = filteredLeaderboard.size,
                    totalCount = leaderboard.size,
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

@Composable
fun LeaderboardItem(rank: Int, user: UserScoreEntity, isCurrentUser: Boolean) {
    val backgroundColor = when (rank) {
        1 -> Color(0xFFFFD700).copy(alpha = 0.2f)
        2 -> Color(0xFFC0C0C0).copy(alpha = 0.2f)
        3 -> Color(0xFFCD7F32).copy(alpha = 0.2f)
        else -> if (isCurrentUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        else Color.Transparent
    }

    val rankIcon = when (rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> "$rank."
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Rank
                Text(
                    text = rankIcon,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.width(50.dp)
                )

                Spacer(Modifier.width(12.dp))

                // User info
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.username,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (isCurrentUser) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    "Vi",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Points
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${user.points}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Default.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardFilterPanel(
    viewModel: AppViewModel,
    filteredCount: Int,
    totalCount: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filterUsername by viewModel.filterUsername.collectAsState()
    val filterMinPoints by viewModel.filterMinPoints.collectAsState()
    val leaderboardRadiusMeters by viewModel.leaderboardRadiusMeters.collectAsState()

    var showAllRadius by remember { mutableStateOf(leaderboardRadiusMeters > 1000.0) }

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
                    "Filteri",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Zatvori")
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "Prikazano: $filteredCount od $totalCount korisnika",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(16.dp))

            // Pretraga po username-u
            OutlinedTextField(
                value = filterUsername,
                onValueChange = { viewModel.updateFilterUsername(it) },
                label = { Text("Pretraži po korisničkom imenu") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) }
            )

            Spacer(Modifier.height(16.dp))

            // Filter za minimalne poene
            Text(
                "Minimalni broj poena: $filterMinPoints",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = filterMinPoints.toFloat(),
                onValueChange = { viewModel.updateFilterMinPoints(it.toInt()) },
                valueRange = 0f..100f,
                steps = 19,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0", style = MaterialTheme.typography.bodySmall)
                Text("100", style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(16.dp))

            // Radius filter (kao na mapi)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (showAllRadius) "Radijus: Prikaži sve" else "Radijus: ${leaderboardRadiusMeters.toInt()}m",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Prikaži sve", style = MaterialTheme.typography.bodySmall)
                    Checkbox(
                        checked = showAllRadius,
                        onCheckedChange = { checked ->
                            showAllRadius = checked
                            if (checked) {
                                viewModel.updateLeaderboardRadius(10000.0)
                            } else {
                                viewModel.updateLeaderboardRadius(500.0)
                            }
                        }
                    )
                }
            }

            if (!showAllRadius) {
                Slider(
                    value = leaderboardRadiusMeters.toFloat(),
                    onValueChange = { viewModel.updateLeaderboardRadius(it.toDouble()) },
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

            Spacer(Modifier.height(8.dp))

            Text(
                "* Radius filter će biti aktivan kada se doda praćenje lokacija korisnika",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.updateFilterUsername("")
                        viewModel.updateFilterMinPoints(0)
                        viewModel.updateLeaderboardRadius(10000.0)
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
