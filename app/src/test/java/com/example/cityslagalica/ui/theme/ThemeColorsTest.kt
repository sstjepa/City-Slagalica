// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2

class ThemeColorsTest {
    private val themes = mapOf("light" to LightColors, "dark" to DarkColors)

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun check(theme: String, name: String, a: Color, b: Color, atLeast: Float) =
        contrast(a, b).let { assertTrue("$theme: $name is $it, needs $atLeast", it >= atLeast) }

    private fun surfaces(colors: ColorScheme) = with(colors) {
        mapOf("background" to background, "surface" to surface, "surfaceVariant" to surfaceVariant, "highlight" to secondaryContainer)
    }

    @Test
    fun `text is readable on every surface`() = themes.forEach { (theme, colors) ->
        surfaces(colors).forEach { (name, surface) ->
            check(theme, "text on $name", colors.onSurface, surface, 4.5f)
            check(theme, "secondary text on $name", colors.onSurfaceVariant, surface, 4.5f)
            check(theme, "accent on $name", colors.primary, surface, 4.5f)
            check(theme, "error on $name", colors.error, surface, 4.5f)
        }
        check(theme, "button text", colors.onPrimaryContainer, colors.primaryContainer, 4.5f)
        check(theme, "delete button text", colors.onErrorContainer, colors.errorContainer, 4.5f)
        check(theme, "snackbar text", colors.inverseOnSurface, colors.inverseSurface, 4.5f)
    }

    @Test
    fun `edges of controls are visible`() = themes.forEach { (theme, colors) ->
        listOf(colors.background, colors.surface, colors.surfaceVariant).forEach { check(theme, "outline", colors.outline, it, 3f) }
    }

    @Test
    fun `purples and grays share one hue`() = themes.forEach { (theme, colors) ->
        val accentHue = colors.primary.hue()
        with(colors) {
            listOf(primaryContainer, secondaryContainer, background, surface, onSurface, surfaceVariant, onSurfaceVariant, outline, outlineVariant)
        }.filter { it != Color.White && it != Color.Black }.forEach {
            // Eight bits per channel can't hold the exact hue of an almost gray color
            assertTrue("$theme: $it has hue ${it.hue()}, accent $accentHue", abs(it.hue() - accentHue) < 8)
        }
    }

    private fun Color.hue(): Double {
        val lab = convert(ColorSpaces.Oklab)
        return (Math.toDegrees(atan2(lab.blue.toDouble(), lab.green.toDouble())) + 360) % 360
    }
}
