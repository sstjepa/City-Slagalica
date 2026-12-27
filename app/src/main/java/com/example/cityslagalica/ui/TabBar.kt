// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.ui.components.OneLineText
import com.example.cityslagalica.ui.components.ScreenMargin
import com.example.cityslagalica.ui.theme.fadeInto
import com.example.cityslagalica.ui.theme.pressHighlight
import com.example.cityslagalica.ui.theme.softShadow

private val Tabs = Screen.entries - Screen.AddPoi
private val BarHeight = 64.dp

/** Traka lebdi iznad sadržaja, a dodavanje mesta stoji odvojeno, kao deo slagalice koji tek dolazi. */
@Composable
fun TabBar(current: Screen, onSelect: (Screen) -> Unit) {
    // Mapa se vidi oko trake, a ostali ekrani se ispod nje postepeno gube
    val fade = MaterialTheme.colorScheme.background.takeIf { current != Screen.Map } ?: Color.Transparent
    Box(
        Modifier
            .fillMaxWidth()
            .fadeInto(fade)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
            .padding(start = ScreenMargin, end = ScreenMargin, top = 16.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier.widthIn(max = 480.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.weight(1f).height(BarHeight).floating().padding(4.dp)) {
                SelectionPill(Tabs.indexOf(current))
                Row {
                    Tabs.forEach { screen ->
                        Tab(screen, isSelected = screen == current, onSelect = { onSelect(screen) }, Modifier.weight(1f))
                    }
                }
            }
            AddButton(isSelected = current == Screen.AddPoi, onSelect = { onSelect(Screen.AddPoi) })
        }
    }
}

/** Podloga izabrane kartice, koja klizi od jedne do druge. */
@Composable
private fun SelectionPill(index: Int) {
    var lastIndex by remember { mutableIntStateOf(index.coerceAtLeast(0)) }
    if (index >= 0) lastIndex = index
    val position by animateFloatAsState(
        lastIndex.toFloat(), spring(stiffness = 500f), label = "position" // opruga nastavlja i kad se kartica promeni usput
    )
    val visibility by animateFloatAsState(if (index >= 0) 1f else 0f, tween(160), label = "visibility")
    Box(
        Modifier
            .fillMaxHeight()
            .fillMaxWidth(1f / Tabs.size)
            .graphicsLayer {
                translationX = size.width * position
                alpha = visibility
            }
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
    )
}

@Composable
private fun Tab(screen: Screen, isSelected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .selectable(isSelected, interactionSource = null, indication = pressHighlight(CircleShape), role = Role.Tab, onClick = onSelect),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Icon(
            painterResource(if (isSelected) screen.selectedIcon else screen.icon),
            contentDescription = null, Modifier.size(24.dp), color
        )
        OneLineText(screen.title, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun AddButton(isSelected: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (isSelected) colors.surfaceVariant else colors.primaryContainer, tween(160), label = "fill")
    Box(
        Modifier
            .size(BarHeight)
            .floating(tint = colors.primaryContainer) // senka je u boji dugmeta
            .padding(if (isSelected) 4.dp else 0.dp)
            .clip(CircleShape)
            .background(fill)
            .selectable(isSelected, interactionSource = null, indication = pressHighlight(CircleShape), role = Role.Tab, onClick = onSelect),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(Screen.AddPoi.icon), Screen.AddPoi.title,
            Modifier.size(28.dp), if (isSelected) colors.primary else colors.onPrimaryContainer
        )
    }
}

@Composable
private fun Modifier.floating(tint: Color? = null) = this
    .then(if (tint == null) Modifier.softShadow(CircleShape) else Modifier.softShadow(CircleShape, tint))
    .background(MaterialTheme.colorScheme.surface, CircleShape)
    .border(.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
