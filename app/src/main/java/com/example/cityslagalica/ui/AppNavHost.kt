package com.example.cityslagalica.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.cityslagalica.R
import com.example.cityslagalica.ui.components.Hairline
import com.example.cityslagalica.ui.components.TextLink
import com.example.cityslagalica.ui.screens.AuthenticationScreen
import com.example.cityslagalica.ui.screens.MapScreen
import com.example.cityslagalica.ui.screens.AddPoiScreen
import com.example.cityslagalica.ui.screens.LeaderboardScreen
import com.example.cityslagalica.ui.screens.ProfileScreen
import com.example.cityslagalica.ui.screens.PoiListScreen
import com.example.cityslagalica.viewmodel.AppViewModel
import com.example.cityslagalica.viewmodel.Session
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen(val route: String, val title: String, @DrawableRes val icon: Int) {
    Map("map", "Mapa", R.drawable.ic_map),
    PoiList("poi_list", "Lista", R.drawable.ic_list),
    AddPoi("add_poi", "Dodaj", R.drawable.ic_add),
    Leaderboard("leaderboard", "Rang", R.drawable.ic_trophy),
    Profile("profile", "Profil", R.drawable.ic_person)
}

@Composable
fun AppNavHost(
    viewModel: AppViewModel,
    askLocationPermission: () -> Unit
) {
    val navController = rememberNavController()
    val session by viewModel.session.collectAsState()

    if (session is Session.SignedOut || session is Session.NeedsProfile) {
        // Authentication flow
        AuthenticationScreen(viewModel = viewModel, needsProfile = session is Session.NeedsProfile)
    } else {
        // Main app with bottom navigation
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val route = backStackEntry?.destination?.route ?: Screen.Map.route
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0), // each screen handles the status bar itself
            snackbarHost = {
                SnackbarHost(snackbar) { Snackbar(it, shape = CircleShape) }
            },
            bottomBar = {
                TabBar(route) { screen ->
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        ) { innerPadding ->
            val isMapVisible = route == Screen.Map.route
            var placesAdded by remember { mutableIntStateOf(0) }

            Box(
                Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                // Pravljenje mape traje oko sekunde, pa ona ostaje spremna ispod drugih ekrana, ali tada miruje
                CompositionLocalProvider(
                    LocalLifecycleOwner provides rememberLifecycleOwner(
                        maxLifecycle = if (isMapVisible) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
                    )
                ) {
                    MapScreen(
                        viewModel = viewModel,
                        askLocationPermission = askLocationPermission,
                        isVisible = isMapVisible,
                        placesAdded = placesAdded
                    )
                }
                NavHost(
                    navController = navController,
                    startDestination = Screen.Map.route,
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None }
                ) {
                    composable(Screen.Map.route) { /* mapa je ispod */ }
                    composable(Screen.PoiList.route) {
                        PoiListScreen(viewModel = viewModel)
                    }
                    composable(Screen.AddPoi.route) {
                        AddPoiScreen(
                            viewModel = viewModel,
                            onPoiAdded = { title ->
                                placesAdded++
                                scope.launch { snackbar.showSnackbar("$title je na mapi, +5 poena") }
                                // Navigate back to map after adding POI
                                navController.navigate(Screen.Map.route) {
                                    popUpTo(Screen.Map.route) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(Screen.Leaderboard.route) {
                        LeaderboardScreen(viewModel = viewModel)
                    }
                    composable(Screen.Profile.route) {
                        ProfileScreen(viewModel = viewModel)
                    }
                }
                if (session is Session.Loading) SlowProfileNotice(onSignOut = viewModel::signOut)
            }
        }
    }
}

@Composable
private fun SlowProfileNotice(onSignOut: () -> Unit) {
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(5000)
        isSlow = true
    }
    if (!isSlow) return
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Text("Profil se ne učitava", style = MaterialTheme.typography.titleLarge)
            Text("Čim se internet vrati, nastaviće se samo", style = MaterialTheme.typography.bodyLarge)
            TextLink("Odjavi se", onSignOut)
        }
    }
}

@Composable
private fun TabBar(currentRoute: String, onSelect: (Screen) -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        Hairline()
        Row(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup(), horizontalArrangement = Arrangement.Center) {
            Screen.entries.forEach { screen ->
                val isSelected = screen.route == currentRoute
                val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier
                        .weight(1f)
                        .widthIn(max = 120.dp)
                        .selectable(isSelected, interactionSource = null, indication = null, role = Role.Tab) { onSelect(screen) }
                        .padding(top = 8.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(painterResource(screen.icon), contentDescription = null, Modifier.size(25.dp), color)
                    Text(screen.title, style = MaterialTheme.typography.labelSmall, color = color)
                }
            }
        }
    }
}
