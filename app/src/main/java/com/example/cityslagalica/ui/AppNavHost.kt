// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.cityslagalica.R
import com.example.cityslagalica.ui.components.FullScreenMessage
import com.example.cityslagalica.ui.components.TextLink
import com.example.cityslagalica.ui.screens.AddPoiScreen
import com.example.cityslagalica.ui.screens.AuthenticationScreen
import com.example.cityslagalica.ui.screens.LeaderboardScreen
import com.example.cityslagalica.ui.screens.MapScreen
import com.example.cityslagalica.ui.screens.PoiListScreen
import com.example.cityslagalica.ui.screens.ProfileScreen
import com.example.cityslagalica.viewmodel.AppViewModel
import com.example.cityslagalica.viewmodel.Session
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen(val title: String, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int = icon) {
    Map("Mapa", R.drawable.ic_map, R.drawable.ic_map_filled),
    PoiList("Lista", R.drawable.ic_list, R.drawable.ic_list_filled),
    AddPoi("Dodaj mesto", R.drawable.ic_add),
    Leaderboard("Rang", R.drawable.ic_trophy, R.drawable.ic_trophy_filled),
    Profile("Profil", R.drawable.ic_person, R.drawable.ic_person_filled)
}

@Composable
fun AppNavHost(viewModel: AppViewModel, askPermissions: () -> Unit) {
    val navController = rememberNavController()
    val session by viewModel.session.collectAsState()

    if (session is Session.SignedOut || session is Session.NeedsProfile) {
        AuthenticationScreen(viewModel, needsProfile = session is Session.NeedsProfile)
    } else {
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        LaunchedEffect(Unit) { for (message in viewModel.messages) snackbar.showSnackbar(message) }
        val backStackEntry by navController.currentBackStackEntryAsState()
        val current = Screen.entries.find { it.name == backStackEntry?.destination?.route } ?: Screen.Map
        val open = { screen: Screen ->
            navController.navigate(screen.name) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0), // each screen handles the status bar itself
            snackbarHost = { SnackbarHost(snackbar) { Snackbar(it, shape = CircleShape) } },
            bottomBar = { TabBar(current, onSelect = open) }
        ) { innerPadding ->
            val isMapVisible = current == Screen.Map
            // Sadržaj ide i ispod trake, a svaki ekran ostavlja toliko mesta na kraju
            val barHeight = innerPadding.calculateBottomPadding()
            var placesAdded by remember { mutableIntStateOf(0) }

            Box {
                // Pravljenje mape traje oko sekunde, pa ona ostaje spremna ispod drugih ekrana, ali tada miruje
                CompositionLocalProvider(
                    LocalLifecycleOwner provides rememberLifecycleOwner(
                        maxLifecycle = if (isMapVisible) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
                    )
                ) {
                    // Dok je pokrivena, fokus sa tastature ne sme da završi na njoj
                    Box(Modifier.focusProperties { canFocus = isMapVisible }) {
                        MapScreen(viewModel, askPermissions, isMapVisible, placesAdded, barHeight)
                    }
                }
                NavHost(
                    navController = navController,
                    startDestination = Screen.Map.name,
                    enterTransition = { EnterTransition.None },
                    // Ekran sa kog se odlazi stoji ispod dok se „Novo mesto" ne raširi iz dugmeta
                    exitTransition = {
                        if (targetState.destination.route == Screen.AddPoi.name) ExitTransition.KeepUntilTransitionsFinished
                        else ExitTransition.None
                    }
                ) {
                    composable(Screen.Map.name) { /* mapa je ispod */ }
                    composable(Screen.PoiList.name) {
                        PoiListScreen(viewModel, barHeight, onAddPlace = { open(Screen.AddPoi) })
                    }
                    composable(Screen.AddPoi.name, enterTransition = { FromAddButton }) {
                        AddPoiScreen(viewModel, barHeight, onPoiAdded = { title ->
                            placesAdded++
                            scope.launch { snackbar.showSnackbar("$title je na mapi, +5\u00A0poena") }
                            navController.popBackStack(Screen.Map.name, inclusive = false)
                        })
                    }
                    composable(Screen.Leaderboard.name) { LeaderboardScreen(viewModel, barHeight) }
                    composable(Screen.Profile.name) { ProfileScreen(viewModel, barHeight) }
                }
                if (session is Session.Loading) SlowProfileNotice(barHeight, onSignOut = viewModel::signOut)
            }
        }
    }
}

/** Ekran se širi iz dugmeta „+", dole desno. */
private val FromAddButton = fadeIn(tween(120)) + scaleIn(
    spring(stiffness = Spring.StiffnessMedium), initialScale = .9f, transformOrigin = TransformOrigin(.9f, .95f)
)

@Composable
private fun SlowProfileNotice(bottomPadding: Dp, onSignOut: () -> Unit) {
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(5000)
        isSlow = true
    }
    if (!isSlow) return
    FullScreenMessage("Profil se ne učitava", "Čim se internet vrati, nastaviće se samo.", bottomPadding) {
        TextLink("Odjavi se", onSignOut)
    }
}
