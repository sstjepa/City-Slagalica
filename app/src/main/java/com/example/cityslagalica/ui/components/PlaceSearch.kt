// © 2026 sstjepa. Sva prava zadržana.

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.cityslagalica.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.R
import com.example.cityslagalica.ui.theme.focusRing
import com.example.cityslagalica.ui.theme.pressHighlight
import com.example.cityslagalica.ui.theme.tabular
import com.example.cityslagalica.util.PoiFilter
import com.example.cityslagalica.util.formatDistance

/** Polje za pretragu sa dugmetom za filtere, isto na mapi i u listi. */
@Composable
fun PlaceSearchField(
    filter: PoiFilter,
    onFilterChange: (PoiFilter) -> Unit,
    onOpenFilters: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val source = remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    Row(
        modifier.focusRing(isFocused, CircleShape).background(color, CircleShape).heightIn(min = 48.dp).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(R.drawable.ic_search), contentDescription = null,
            Modifier.padding(end = 10.dp).size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant
        )
        PlainTextField(
            value = filter.query,
            onValueChange = { onFilterChange(filter.copy(query = it)) },
            label = "Pretraga",
            placeholder = "Pretraga",
            modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions { focusManager.clearFocus() },
            interactionSource = source
        )
        if (filter.query.isNotEmpty()) {
            IconTarget(R.drawable.ic_close, "Obriši pretragu") { onFilterChange(filter.copy(query = "")) }
        }
        val isFiltered = filter.copy(query = "").isActive
        IconTarget(R.drawable.ic_filters, if (isFiltered) "Filteri su uključeni" else "Filteri", isFiltered, onOpenFilters)
    }
}

@Composable
private fun IconTarget(icon: Int, description: String, isOn: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(interactionSource = null, indication = pressHighlight(CircleShape), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (isOn) Box(Modifier.size(38.dp).background(colors.primaryContainer, CircleShape))
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), if (isOn) colors.onPrimaryContainer else colors.primary)
    }
}

private const val MAX_RADIUS = 1000f

@Composable
fun FilterSheet(
    filter: PoiFilter,
    onFilterChange: (PoiFilter) -> Unit,
    categories: List<String>,
    authors: List<String>,
    resultCount: Int,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenMargin)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filteri", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                if (filter.copy(query = "").isActive) {
                    TextLink("Obriši sve", onClick = { onFilterChange(PoiFilter(query = filter.query)) })
                }
            }
            Choice("Kategorija", categories, filter.category) { onFilterChange(filter.copy(category = it)) }
            Choice("Autor", authors, filter.author) { onFilterChange(filter.copy(author = it)) }

            val isNearby = filter.radiusMeters <= MAX_RADIUS
            // Vrednost se pamti ovde, da klizač prati prst i kad je lista mesta duga
            var radius by remember { mutableFloatStateOf(if (isNearby) filter.radiusMeters.toFloat() else 500f) }
            Row(
                Modifier
                    .padding(top = 20.dp)
                    .fillMaxWidth()
                    .toggleable(isNearby, role = Role.Switch) {
                        onFilterChange(filter.copy(radiusMeters = if (it) radius.toDouble() else PoiFilter().radiusMeters))
                    }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isNearby) "Najviše ${formatDistance(radius.toDouble())} od mene" else "Samo blizu mene",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.tabular()
                )
                AccentSwitch(isNearby)
            }
            if (isNearby) {
                Slider(
                    value = radius,
                    onValueChange = {
                        radius = it
                        onFilterChange(filter.copy(radiusMeters = it.toDouble()))
                    },
                    valueRange = 100f..MAX_RADIUS,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
            PrimaryButton("Prikaži mesta ($resultCount)", onDismiss, Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
fun AccentSwitch(checked: Boolean) = Switch(
    checked = checked,
    onCheckedChange = null,
    colors = SwitchDefaults.colors(
        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
        checkedThumbColor = Color.White,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
        uncheckedBorderColor = MaterialTheme.colorScheme.outline
    )
)

@Composable
private fun Choice(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Text(title, Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf("") + options).forEach { option ->
            val isSelected = option == selected
            val colors = MaterialTheme.colorScheme
            Surface(
                Modifier.minimumInteractiveComponentSize(),
                shape = CircleShape,
                color = if (isSelected) colors.primaryContainer else Color.Transparent,
                contentColor = if (isSelected) colors.onPrimaryContainer else colors.primary,
                border = if (isSelected) null else BorderStroke(1.dp, colors.outline)
            ) {
                OneLineText(
                    option.ifEmpty { "Sve" }.replaceFirstChar(Char::uppercase).takeIf { title == "Kategorija" } ?: option.ifEmpty { "Svi" },
                    Modifier
                        .selectable(
                            isSelected, interactionSource = null, indication = pressHighlight(CircleShape), role = Role.RadioButton
                        ) { onSelect(option) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
