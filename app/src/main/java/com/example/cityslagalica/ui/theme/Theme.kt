// © 2026 sstjepa. Sva prava zadržana.

@file:OptIn(ExperimentalTextApi::class)

package com.example.cityslagalica.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cityslagalica.R

/*
 * Jedna akcent boja, za sve što može da se dodirne i ni za šta drugo:
 *   primary          tekst, ikonice i oznake na mapi
 *   primaryContainer popunjena dugmad (u tamnoj temi malo tamnija, da beli tekst ostane čitljiv)
 * Izuzetak je errorContainer, crveno dugme koje nešto trajno briše.
 *
 * Sve ljubičaste i sive imaju istu nijansu (OKLCH hue 305) i razlikuju se samo po svetlini i zasićenju.
 * outline je ivica kontrole i mora da se vidi (3:1), a outlineVariant je samo linija između redova.
 * Nijansu i kontrast proverava ThemeColorsTest.
 */
internal val LightColors = lightColorScheme(
    primary = Color(0xFF5B2488),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5B2488),
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFFEFE9F7),
    onSecondaryContainer = Color(0xFF1E1D1F),
    background = Color(0xFFF6F5F7),
    onBackground = Color(0xFF1E1D1F),
    surface = Color.White,
    onSurface = Color(0xFF1E1D1F),
    surfaceVariant = Color(0xFFE9E7EC),
    onSurfaceVariant = Color(0xFF616063),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE9E7EC),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF1E1D1F),
    inverseOnSurface = Color(0xFFF6F5F7),
    outline = Color(0xFF848287),
    outlineVariant = Color(0xFFE1DFE3),
    error = Color(0xFFD00014),
    onError = Color.White,
    errorContainer = Color(0xFFD00014),
    onErrorContainer = Color.White
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFBD95EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7B3CB2),
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF2B1D3A),
    onSecondaryContainer = Color(0xFFF6F5F7),
    background = Color.Black,
    onBackground = Color(0xFFF6F5F7),
    surface = Color(0xFF1D1C1E),
    onSurface = Color(0xFFF6F5F7),
    surfaceVariant = Color(0xFF2D2C2E),
    onSurfaceVariant = Color(0xFFA5A3A8),
    surfaceContainerLowest = Color(0xFF1D1C1E),
    surfaceContainerLow = Color(0xFF1D1C1E),
    surfaceContainer = Color(0xFF1D1C1E),
    surfaceContainerHigh = Color(0xFF1D1C1E),
    surfaceContainerHighest = Color(0xFF2D2C2E),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFFF6F5F7),
    inverseOnSurface = Color(0xFF1E1D1F),
    outline = Color(0xFF7A787D),
    outlineVariant = Color(0xFF39383A),
    error = Color(0xFFFF6961),
    onError = Color.Black,
    errorContainer = Color(0xFFD00014),
    onErrorContainer = Color.White
)

// Isti fajl za sve: Inter menja debljinu, a za krupne naslove ima i poseban, zbijeniji crtež (opsz)
private fun inter(opticalSize: Float) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map { weight ->
        Font(
            R.font.inter,
            weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.Setting("opsz", opticalSize)
            )
        )
    }
)

private val InterText = inter(14f)
private val InterDisplay = inter(32f)

private fun style(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Double = 0.0,
    family: FontFamily = InterText
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    // Naslovi se dele na podjednake redove, a pasus ne ostavlja jednu reč samu u poslednjem
    lineBreak = if (family == InterDisplay) LineBreak.Heading else LineBreak.Paragraph
)

private val AppTypography = Typography(
    displayLarge = style(56, 60, FontWeight.SemiBold, -0.8, InterDisplay),
    headlineLarge = style(34, 40, FontWeight.SemiBold, -0.5, InterDisplay),
    headlineMedium = style(28, 34, FontWeight.SemiBold, -0.4, InterDisplay),
    headlineSmall = style(22, 28, FontWeight.SemiBold, -0.2, InterDisplay), // naslov dijaloga
    titleLarge = style(22, 28, FontWeight.SemiBold, -0.2, InterDisplay),
    titleMedium = style(17, 22, FontWeight.SemiBold, -0.2),
    bodyLarge = style(17, 24, tracking = -0.2),
    bodyMedium = style(15, 21),
    bodySmall = style(13, 18),
    labelLarge = style(17, 22, FontWeight.SemiBold, -0.2),
    labelMedium = style(15, 21),
    labelSmall = style(11, 14, FontWeight.Medium, 0.1) // najsitniji tekst je deblji
)

/** Cifre iste širine, da brojevi u koloni stoje jedan ispod drugog. */
fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(18.dp),
            extraLarge = RoundedCornerShape(28.dp)
        )
    ) {
        CompositionLocalProvider(
            LocalIndication provides PressHighlight(colors.primary, colors.surface),
            LocalRippleConfiguration provides null,
            content = content
        )
    }
}
