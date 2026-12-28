// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.cityslagalica.R
import com.example.cityslagalica.ui.theme.pressHighlight
import com.example.cityslagalica.ui.theme.softShadow

/** Na širokim ekranima sadržaj ostaje čitljive širine. */
val ContentMaxWidth = 600.dp

/** Jedna leva i desna linija za naslove, tekst, grupe, pretragu i traku. */
val ScreenMargin = 20.dp

/** Podloga ide do ivica ekrana, a sadržaj ostaje izvan sistemskih traka i isečka za kameru. */
@Composable
fun ScreenSurface(content: @Composable BoxScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.windowInsetsPadding(ScreenInsets), contentAlignment = Alignment.TopCenter, content = content)
    }
}

/** Bez donje ivice, jer je tamo traka sa karticama. */
val ScreenInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@Composable
private fun Modifier.pressScale(isDown: Boolean): Modifier {
    // Opruga nastavlja od trenutne veličine i brzine, pa brzi dodiri ne prave skok
    val scale by animateFloatAsState(if (isDown) 0.97f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Sporedan tekst, tiši od glavnog. */
@Composable
fun QuietText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    textAlign: TextAlign? = null
) = Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, textAlign = textAlign, style = style)

/** Tekst koji nikad ne prelazi u drugi red. Kad ne može da stane, smanji se. */
@Composable
fun OneLineText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge,
    color: Color = LocalContentColor.current
) = BasicText(
    text, modifier, style.copy(color = color),
    softWrap = false, maxLines = 1,
    autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp)
)

/**
 * Dok server ne odgovori dugme ostaje pritisnuto, a umesto [text] piše [pendingText].
 * Tako se vidi da je dodir primljen, i ništa se ne pomera.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pendingText: String = text,
    isPending: Boolean = false
) = Capsule(
    onClick, isPending, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer,
    modifier.fillMaxWidth(), enabled
) { OneLineText(if (isPending) pendingText else text) }

/** Crveno dugme, samo za ono što trajno briše. */
@Composable
fun DeleteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pendingText: String = text,
    isPending: Boolean = false
) = Capsule(
    onClick, isPending, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, modifier
) { OneLineText(if (isPending) pendingText else text) }

@Composable
fun GoogleButton(onClick: () -> Unit, isPending: Boolean) = with(MaterialTheme.colorScheme) {
    Capsule(
        onClick, isPending, if (isPending) surfaceVariant else surface, onSurface, Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, outline),
        contentPadding = PaddingValues(start = 21.dp, end = 24.dp) // ikonica je lakša od teksta, pa joj treba manje mesta
    ) {
        Icon(painterResource(R.drawable.ic_google), contentDescription = null, Modifier.size(20.dp), tint = Color.Unspecified)
        OneLineText(if (isPending) "Otvara se Google prijava" else "Nastavi sa Google nalogom", Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun Capsule(
    onClick: () -> Unit,
    isPending: Boolean,
    color: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    Button(
        onClick = { if (!isPending) onClick() },
        modifier = modifier
            .heightIn(min = 50.dp)
            .pressScale(isPressed || isPending)
            .indication(source, pressHighlight(CircleShape))
            .semantics { if (isPending) liveRegion = LiveRegionMode.Polite },
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content
    )
}

/** Podloga pri dodiru izlazi [extra] levo i desno od teksta, a sam tekst ostaje na liniji poravnanja. */
private fun Modifier.bleed(extra: Dp) = layout { measurable, constraints ->
    val sides = 2 * extra.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = sides))
    val width = constraints.constrainWidth(placeable.width - sides)
    layout(width, constraints.constrainHeight(placeable.height)) { placeable.place(-sides / 2, 0) }
}

private val LinkBleed = 14.dp

/** Tekst koji može da se dodirne, sa metom od 48 dp. */
@Composable
fun TextLink(text: String, onClick: () -> Unit) = LinkTarget(text, onClick, Modifier.bleed(LinkBleed))

/** Isto u dijalogu, gde su dve veze jedna do druge i svaka zadržava svoj prostor. */
@Composable
fun DialogButton(text: String, onClick: () -> Unit) = LinkTarget(text, onClick, Modifier)

@Composable
private fun LinkTarget(text: String, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .clickable(interactionSource = null, indication = pressHighlight(CircleShape), role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = LinkBleed),
        contentAlignment = Alignment.Center
    ) {
        OneLineText(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/** Okruglo dugme. Meta je uvek bar 48 dp, i kad je krug manji. */
@Composable
fun CircleButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    size: Dp = 48.dp,
    isFloating: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    Box(
        modifier
            .size(maxOf(size, 48.dp))
            .pressScale(isPressed)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(size)
                .then(if (isFloating) Modifier.softShadow(CircleShape) else Modifier)
                .indication(source, pressHighlight(CircleShape))
                .background(color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), MaterialTheme.colorScheme.primary)
        }
    }
}

/** Ikonica unutar polja, koja može da se dodirne. */
@Composable
fun IconTarget(@DrawableRes icon: Int, description: String, size: Dp = 20.dp, isOn: Boolean = false, onClick: () -> Unit) {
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
        Icon(painterResource(icon), contentDescription = null, Modifier.size(size), if (isOn) colors.onPrimaryContainer else colors.primary)
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) =
    HorizontalDivider(modifier, thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

/** Linija između redova jedne grupe, od početka teksta do ivice. */
@Composable
fun RowDivider() = Hairline(Modifier.padding(start = 16.dp))

/** Redovi koji pripadaju zajedno, na jednoj površini. */
@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface),
        content = content
    )
}

/** Poruka ispod polja. Mesto za jedan red postoji i kad je prazna, pa se dugme ispod ne pomera. */
@Composable
fun MessageSlot(text: String?, isError: Boolean = true) {
    Box(Modifier.fillMaxWidth().heightIn(min = 41.dp).padding(vertical = 10.dp)) {
        if (text != null) Text(
            text,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun Avatar(photoUrl: String, name: String, size: Dp, description: String? = null) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clearAndSetSemantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        QuietText(
            name.take(1).uppercase(),
            style = if (size > 50.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium
        )
        if (photoUrl.isNotBlank()) {
            AsyncImage(photoUrl, contentDescription = null, Modifier.size(size), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun EmptyMessage(title: String, text: String, action: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = ScreenMargin, vertical = 48.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        QuietText(text, style = MaterialTheme.typography.bodyLarge)
        action()
    }
}

/**
 * Poruka preko celog ekrana. Visina je ono što se stvarno vidi, između sistemske trake i [bottomPadding],
 * a kad je font velik ili je telefon položen, sadržaj može da se pomera.
 */
@Composable
fun FullScreenMessage(title: String, text: String, bottomPadding: Dp, action: @Composable () -> Unit) {
    ScreenSurface {
        BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = bottomPadding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .widthIn(max = 440.dp)
                    .padding(ScreenMargin),
                verticalArrangement = Arrangement.Center
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                QuietText(text, Modifier.padding(top = 8.dp, bottom = 24.dp), MaterialTheme.typography.bodyLarge)
                action()
            }
        }
    }
}

/** Pitanje sa dva odgovora, ili samo sa [confirm] kad više nema odustajanja. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    dismissText: String? = "Otkaži",
    confirm: @Composable () -> Unit
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
    confirmButton = confirm,
    dismissButton = { if (dismissText != null) DialogButton(dismissText, onDismiss) }
)

/** List koji se odmah otvara do pune visine. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullSheet(
    onDismiss: () -> Unit,
    color: Color = BottomSheetDefaults.ContainerColor,
    content: @Composable ColumnScope.() -> Unit
) = ModalBottomSheet(
    onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = color, content = content
)

/** Sadržaj lista koji može da se pomera i ostaje iznad tastature. */
@Composable
fun Modifier.sheetContent() = verticalScroll(rememberScrollState())
    .padding(horizontal = ScreenMargin)
    .navigationBarsPadding()
    .imePadding()
    .padding(bottom = 16.dp)

/** Sadržaj ekrana koji može da se pomera, sa mestom za traku na dnu. */
@Composable
fun Modifier.screenContent(bottomPadding: Dp) = widthIn(max = ContentMaxWidth)
    .fillMaxSize()
    .verticalScroll(rememberScrollState())
    .padding(start = ScreenMargin, end = ScreenMargin, top = 24.dp, bottom = bottomPadding)
