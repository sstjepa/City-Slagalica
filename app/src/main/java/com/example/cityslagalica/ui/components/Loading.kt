// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.ui.theme.EaseOut
import kotlinx.coroutines.delay

/**
 * Obris sadržaja koji se učitava, na istim mestima gde će i stajati. Ceo diše kao jedna celina,
 * a prvih 150 ms se ne vidi, da ne zatreperi kad su podaci već na telefonu.
 */
@Composable
fun Skeleton(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(150)
        alpha.animateTo(1f, tween(200))
        alpha.animateTo(.45f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    }
    Box(
        modifier
            .graphicsLayer { this.alpha = alpha.value }
            .clearAndSetSemantics { contentDescription = "Učitava se" }
    ) { content() }
}

@Composable
fun SkeletonBlock(modifier: Modifier, shape: Shape = MaterialTheme.shapes.small) =
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, shape))

@Composable
fun SkeletonRows(count: Int, imageSize: Dp, imageShape: Shape, rowHeight: Dp, margin: Dp) = Column {
    repeat(count) { index ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = rowHeight).padding(horizontal = margin),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonBlock(Modifier.size(imageSize), imageShape)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(Modifier.fillMaxWidth(if (index % 2 == 0) .55f else .4f).height(14.dp))
                SkeletonBlock(Modifier.fillMaxWidth(.25f).height(11.dp))
            }
        }
    }
}

/** Tačno samo dok ulaze stavke liste koja se čekala. */
@Composable
fun isListEntering(isLoaded: Boolean): Boolean {
    var isEntering by remember { mutableStateOf(!isLoaded) }
    if (isLoaded) LaunchedEffect(Unit) {
        delay(800)
        isEntering = false
    }
    return isEntering
}

/** Stavke ulaze jedna za drugom, ali samo kad je [play]: posle čekanja na server, ne pri svakom otvaranju. */
@Composable
fun Modifier.staggered(index: Int, play: Boolean): Modifier {
    if (!play) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index.coerceAtMost(24) * 25L)
        progress.animateTo(1f, tween(260, easing = EaseOut))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1 - progress.value) * 10.dp.toPx()
    }
}
