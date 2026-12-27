// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Element potamni istog trenutka kad ga prst dodirne, bez animacije koja se širi. Dok je izabran
 * tastaturom, oko njega stoji okvir u dve boje, [ring] i [gap], pa se vidi na svakoj podlozi.
 */
data class PressHighlight(
    private val ring: Color,
    private val gap: Color,
    private val shape: Shape = RectangleShape
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource)

    private inner class Node(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private var isPressed = false
        private var isFocused = false

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> isPressed = true
                        is PressInteraction.Release, is PressInteraction.Cancel -> isPressed = false
                        is FocusInteraction.Focus -> isFocused = true
                        is FocusInteraction.Unfocus -> isFocused = false
                        else -> return@collect
                    }
                    invalidateDraw()
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (isPressed) drawOutline(shape.createOutline(size, layoutDirection, this), Color.Gray, alpha = 0.16f)
            if (isFocused) drawFocusRing(ring, gap, if (shape == RectangleShape) RowRing else shape)
        }
    }
}

/** Za dugmad i kontrole koje nisu pravougaone. */
@Composable
fun pressHighlight(shape: Shape) =
    PressHighlight(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface, shape)

/** Okvir oko polja u koje se trenutno kuca. */
@Composable
fun Modifier.focusRing(isFocused: Boolean, shape: Shape = RowRing): Modifier {
    if (!isFocused) return this
    val colors = MaterialTheme.colorScheme
    return drawWithContent {
        drawContent()
        drawFocusRing(colors.primary, colors.surface, shape)
    }
}

private val RowRing = RoundedCornerShape(16.dp)

private fun DrawScope.drawFocusRing(ring: Color, gap: Color, shape: Shape) {
    val width = 2.dp.toPx()
    listOf(ring to width / 2, gap to width * 1.5f).forEach { (color, distance) ->
        inset(distance) {
            drawOutline(shape.createOutline(Size(size.width, size.height), layoutDirection, this), color, style = Stroke(width))
        }
    }
}
