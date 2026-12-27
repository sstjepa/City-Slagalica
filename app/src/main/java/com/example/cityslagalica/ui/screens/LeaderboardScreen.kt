// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.data.UserScoreEntity
import com.example.cityslagalica.ui.components.Avatar
import com.example.cityslagalica.ui.components.ContentMaxWidth
import com.example.cityslagalica.ui.components.Hairline
import com.example.cityslagalica.ui.components.ScreenMargin
import com.example.cityslagalica.ui.components.ScreenSurface
import com.example.cityslagalica.ui.components.Skeleton
import com.example.cityslagalica.ui.components.SkeletonRows
import com.example.cityslagalica.ui.components.staggered
import com.example.cityslagalica.ui.theme.tabular
import com.example.cityslagalica.viewmodel.AppViewModel
import kotlinx.coroutines.delay

@Composable
fun LeaderboardScreen(viewModel: AppViewModel, bottomPadding: Dp) {
    val leaderboard by viewModel.leaderboard.collectAsState()
    val uid by viewModel.currentUid.collectAsState()

    var isEntering by remember { mutableStateOf(leaderboard == null) }
    if (leaderboard != null) LaunchedEffect(Unit) {
        delay(800)
        isEntering = false
    }

    ScreenSurface {
        LazyColumn(
            Modifier.widthIn(max = ContentMaxWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, top = 24.dp, bottom = bottomPadding)
        ) {
            item {
                Column(Modifier.padding(bottom = 20.dp)) {
                    Text("Rang lista", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Prvih 20\u00A0igrača po poenima",
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (leaderboard == null) item {
                Skeleton { SkeletonRows(6, PHOTO_SIZE, CircleShape, ROW_HEIGHT, 48.dp) }
            }
            val players = leaderboard.orEmpty()
            itemsIndexed(players, key = { _, player -> player.uid }) { index, player ->
                // Svi redovi zajedno čine jednu površinu, zaobljenu samo gore i dole
                val large = MaterialTheme.shapes.large
                val none = CornerSize(0.dp)
                val shape = large.copy(
                    topStart = if (index == 0) large.topStart else none,
                    topEnd = if (index == 0) large.topEnd else none,
                    bottomStart = if (index == players.lastIndex) large.bottomStart else none,
                    bottomEnd = if (index == players.lastIndex) large.bottomEnd else none
                )
                PlayerRow(
                    rank = index + 1,
                    player = player,
                    isMe = player.uid == uid,
                    hasDivider = index < players.lastIndex,
                    modifier = Modifier.staggered(index, isEntering).animateItem().clip(shape)
                )
            }
            if (leaderboard?.isEmpty() == true) item {
                Text("Još nema igrača", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Lista se popunjava kad neko osvoji prve poene.",
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val PHOTO_SIZE = 38.dp
private val ROW_HEIGHT = 62.dp

@Composable
private fun PlayerRow(rank: Int, player: UserScoreEntity, isMe: Boolean, hasDivider: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.background(if (isMe) colors.secondaryContainer else colors.surface)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "$rank",
                Modifier.widthIn(min = 20.dp),
                style = MaterialTheme.typography.bodyLarge.tabular(),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.End
            )
            Avatar(player.photoUrl, player.username, PHOTO_SIZE, "Fotografija igrača".takeIf { player.photoUrl.isNotBlank() })
            Text(
                if (isMe) "${player.username} (vi)" else player.username,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("${player.points}", style = MaterialTheme.typography.bodyLarge.tabular(), textAlign = TextAlign.End)
        }
        if (hasDivider) Hairline(Modifier.padding(start = 98.dp)) // od početka imena
    }
}
