// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.R
import com.example.cityslagalica.data.PlaceState
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.ui.theme.tabular
import com.example.cityslagalica.util.QUIZ_UNLOCK_METERS
import com.example.cityslagalica.util.formatDistance
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Sve o jednom mestu, isto na mapi i u listi. [distance] je null dok nema GPS signala. */
@Composable
fun PlaceDetails(
    poi: PoiEntity,
    distance: Double?,
    state: PlaceState,
    onUnlocked: () -> Unit,
    onAnswer: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAll by remember(poi.firestoreId) { mutableStateOf(false) }
    var isCut by remember(poi.firestoreId) { mutableStateOf(false) }

    // Na niskom ekranu fotografija se smanjuje, a kad je telefon položen za nju nema mesta
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

    Column(modifier) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            if (poi.imageUrl.isNotBlank() && windowHeight > 480.dp) {
                PlacePhoto(
                    place = poi,
                    description = "Fotografija mesta: ${poi.title}",
                    modifier = Modifier
                        .padding(bottom = 16.dp)
                        .fillMaxWidth()
                        .height(minOf(168.dp, windowHeight * .2f))
                        .clip(MaterialTheme.shapes.medium)
                )
            }
            Row {
                Column(Modifier.weight(1f)) {
                    Text(poi.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOfNotNull(
                            poi.category.replaceFirstChar(Char::uppercase),
                            distance?.let { "${formatDistance(it)} od vas" }
                        ).joinToString(),
                        Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CircleButton(
                    R.drawable.ic_close, "Zatvori", onClose,
                    Modifier.padding(start = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    size = 40.dp
                )
            }
            Text(
                poi.description,
                Modifier.padding(top = 12.dp).animateContentSize(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (showAll) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!showAll) isCut = it.hasVisualOverflow }
            )
            if (isCut && !showAll) TextLink("Ceo opis", onClick = { showAll = true })
            Text(
                "${poi.author}, ${formatDate(poi.createdAt)}",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val action = Modifier.padding(top = 16.dp)
        when {
            state == PlaceState.SOLVED -> Row(
                action.height(50.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PieceMark(state)
                Text("Pitanje je rešeno", style = MaterialTheme.typography.titleMedium)
            }
            state == PlaceState.UNSOLVED && distance != null && distance <= QUIZ_UNLOCK_METERS -> {
                LaunchedEffect(poi.firestoreId) { onUnlocked() }
                PrimaryButton("Odgovori na pitanje", onAnswer, action)
            }
            else -> Text(
                when {
                    state == PlaceState.OWN -> "Vaše mesto, pitanje je za druge igrače"
                    distance == null -> "Čeka se GPS signal"
                    else -> "Pitanje se otključava na ${QUIZ_UNLOCK_METERS.toInt()}\u00A0m od mesta"
                },
                action.padding(bottom = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("d. M. yyyy.", Locale.ROOT).format(Date(timestamp))
