@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.cityslagalica.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.cityslagalica.ui.screens.AuthenticationScreen
import com.example.cityslagalica.ui.screens.MapScreen
import com.example.cityslagalica.ui.screens.AddPoiScreen
import com.example.cityslagalica.ui.screens.LeaderboardScreen
import com.example.cityslagalica.ui.screens.ProfileScreen
import com.example.cityslagalica.ui.screens.PoiListScreen
import com.example.cityslagalica.viewmodel.AppViewModel
import com.example.cityslagalica.viewmodel.Session
import kotlinx.coroutines.delay

sealed class Screen(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Map : Screen("map", "Mapa", Icons.Default.Place)
    object PoiList : Screen("poi_list", "Lista", Icons.Default.List)
    object AddPoi : Screen("add_poi", "Dodaj", Icons.Default.Add)
    object Leaderboard : Screen("leaderboard", "Rang", Icons.Default.Star)
    object Profile : Screen("profile", "Profil", Icons.Default.Person)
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
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0), // each screen handles the status bar itself
            bottomBar = {
                NavigationBar {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentDestination = navBackStackEntry?.destination

                    listOf(Screen.Map, Screen.PoiList, Screen.AddPoi, Screen.Leaderboard, Screen.Profile).forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title) },
                            selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            val backStackEntry by navController.currentBackStackEntryAsState()
            val isMapVisible = backStackEntry?.destination?.route.let { it == null || it == Screen.Map.route }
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
                            onPoiAdded = {
                                placesAdded++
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
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            CircularProgressIndicator()
            Text("Profil se ne učitava. Proverite internet.")
            TextButton(onClick = onSignOut) { Text("Odjavi se") }
        }
    }
}
