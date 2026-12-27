// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** Ista kriva za sve što ulazi na ekran. */
val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private val ShadowTint = Color(0xFF1B0F28)

/** Tri mala sloja, od dodira sa podlogom do širokog i mekog. Boja je vrlo tamna ljubičasta, ne crna. */
fun Modifier.softShadow(shape: Shape, tint: Color = ShadowTint) = this
    .dropShadow(shape, Shadow(radius = 2.dp, color = tint.copy(alpha = .10f), offset = DpOffset(0.dp, 1.dp)))
    .dropShadow(shape, Shadow(radius = 8.dp, color = tint.copy(alpha = .08f), offset = DpOffset(0.dp, 3.dp)))
    .dropShadow(shape, Shadow(radius = 22.dp, color = tint.copy(alpha = .12f), offset = DpOffset(0.dp, 8.dp)))

/** Sadržaj se ka dnu postepeno gubi u [color]. Prelaz počinje i završava blago, pa mu se ne vidi ivica. */
fun Modifier.fadeInto(color: Color): Modifier {
    val stops = (0..8).map { step ->
        val x = step / 8f
        x * .6f to color.copy(alpha = color.alpha * x * x * (3 - 2 * x))
    }
    return background(Brush.verticalGradient(*stops.toTypedArray()))
}
