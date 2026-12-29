// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.cityslagalica.data.PlaceState
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.util.decodePreview
import kotlinx.coroutines.delay

/** Ivice jednog dela: 1 je ispupčenje, -1 udubljenje, 0 ravna ivica. */
data class PieceEdges(val top: Int, val right: Int, val bottom: Int, val left: Int)

/** Deo slagalice koji stoji sam: oznaka na mapi, znak u listi, ikonica aplikacije. */
val SinglePiece = PieceEdges(top = 1, right = 1, bottom = -1, left = -1)

/** Koliko ispupčenje viri iz kvadrata, kao deo njegove stranice. */
private const val TAB = 0.18f

fun Path.addPiece(x: Float, y: Float, size: Float, edges: PieceEdges) {
    // Svaka ivica je ista kriva, samo zarotirana oko kvadrata
    fun edge(tab: Int, at: (Float, Float) -> Offset) {
        fun point(along: Float, out: Float) = at(along, out * tab).let { Offset(x + it.x * size, y + it.y * size) }
        fun curve(a: Offset, b: Offset, c: Offset) = cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)
        if (tab != 0) {
            point(.36f, 0f).let { lineTo(it.x, it.y) }
            curve(point(.42f, 0f), point(.42f, .04f), point(.40f, .08f))
            curve(point(.34f, .21f), point(.66f, .21f), point(.60f, .08f))
            curve(point(.58f, .04f), point(.58f, 0f), point(.64f, 0f))
        }
        point(1f, 0f).let { lineTo(it.x, it.y) }
    }
    moveTo(x, y)
    edge(edges.top) { along, out -> Offset(along, -out) }
    edge(edges.right) { along, out -> Offset(1 + out, along) }
    edge(edges.bottom) { along, out -> Offset(1 - along, 1 + out) }
    edge(edges.left) { along, out -> Offset(-out, 1 - along) }
    close()
}

/** Oblik dela slagalice, sa mestom za ispupčenje na sve četiri strane. */
data class PieceShape(val edges: PieceEdges = SinglePiece) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val body = size.minDimension / (1 + 2 * TAB)
        return Outline.Generic(Path().apply { addPiece(TAB * body, TAB * body, body, edges) })
    }
}

/** Pun deo znači da pitanje čeka, deo sa kvačicom da je rešeno, a prazan da je mesto vaše. */
fun DrawScope.drawPieceMark(state: PlaceState, accent: Color, inside: Color, stroke: Float) {
    val body = (size.minDimension - stroke) / (1 + TAB)
    val top = TAB * body + stroke / 2
    val piece = Path().apply { addPiece(stroke / 2, top, body, SinglePiece) }
    val isWaiting = state == PlaceState.UNSOLVED
    drawPath(piece, if (isWaiting) accent else inside)
    drawPath(piece, if (isWaiting) inside else accent, style = Stroke(stroke, join = StrokeJoin.Round))
    if (state == PlaceState.SOLVED) {
        val check = Path().apply {
            moveTo(stroke / 2 + .32f * body, top + .53f * body)
            lineTo(stroke / 2 + .46f * body, top + .67f * body)
            lineTo(stroke / 2 + .72f * body, top + .38f * body)
        }
        drawPath(check, accent, style = Stroke(stroke * 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun PieceMark(state: PlaceState, modifier: Modifier = Modifier, size: Dp = 26.dp) {
    val accent = MaterialTheme.colorScheme.primary
    val inside = MaterialTheme.colorScheme.background
    val description = when (state) {
        PlaceState.UNSOLVED -> "Nije rešeno"
        PlaceState.SOLVED -> "Rešeno"
        PlaceState.OWN -> "Vaše mesto"
    }
    Canvas(modifier.size(size).clearAndSetSemantics { contentDescription = description }) {
        drawPieceMark(state, accent, inside, stroke = 1.75.dp.toPx())
    }
}

private const val COLUMNS = 4
private const val MAX_PIECES = 24

/** Svako mesto je jedan deo slagalice. Fotografija se vidi tek kad je pitanje rešeno. */
@Composable
fun PuzzleBoard(places: List<PoiEntity>, uid: String?, modifier: Modifier = Modifier) {
    // Delovi se slažu jedan za drugim samo prvi put
    var isAssembled by rememberSaveable { mutableStateOf(false) }
    val assemble = remember { !isAssembled }
    LaunchedEffect(Unit) { isAssembled = true }

    val (solved, unsolved) = places.partition { uid in it.answeredBy }
    val shown = if (places.size <= MAX_PIECES) places.sortedBy { it.createdAt } else (solved + unsolved).take(MAX_PIECES)
    val rows = (shown.size + COLUMNS - 1) / COLUMNS

    // Susedni delovi dele istu ivicu: jednom je ispupčena, drugom udubljena
    fun rightTab(row: Int, column: Int) = when {
        column == COLUMNS - 1 || row * COLUMNS + column + 1 >= shown.size -> 0
        (row + column) % 2 == 0 -> 1
        else -> -1
    }
    fun bottomTab(row: Int, column: Int) = when {
        (row + 1) * COLUMNS + column >= shown.size -> 0
        (row * 2 + column) % 3 == 0 -> -1
        else -> 1
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Rešeno ${solved.size} od ${places.size} mesta" }
    ) {
        val body = maxWidth / COLUMNS
        Box(Modifier.height(body * rows)) {
            shown.forEachIndexed { index, place ->
                val row = index / COLUMNS
                val column = index % COLUMNS
                val shape = PieceShape(
                    PieceEdges(
                        top = if (row == 0) 0 else -bottomTab(row - 1, column),
                        right = rightTab(row, column),
                        bottom = bottomTab(row, column),
                        left = if (column == 0) 0 else -rightTab(row, column - 1)
                    )
                )
                val isSolved = uid in place.answeredBy
                Box(
                    Modifier
                        .staggered(index, assemble)
                        .offset(body * (column - TAB), body * (row - TAB))
                        .size(body * (1 + 2 * TAB))
                        .clip(shape)
                        .background(if (isSolved) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, shape)
                ) {
                    if (isSolved && place.imageUrl.isNotBlank()) PlacePhoto(place, Modifier.fillMaxSize(), isSmall = true)
                }
            }
        }
    }
}

/** Koliko traje prelaz sa mutnog pregleda na pravu sliku. */
const val PHOTO_FADE_MS = 220

/**
 * Fotografija mesta, a ako je nema, miran deo slagalice umesto praznine. Mesto za nju zadaje [modifier],
 * a dok ne stigne sa servera, na njemu je mutan pregled iz [PoiEntity.imagePreview]. Gde je mesto malo, [isSmall] učitava
 * umanjenu fotografiju.
 */
@Composable
fun PlacePhoto(place: PoiEntity, modifier: Modifier = Modifier, description: String? = null, isSmall: Boolean = false) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (place.imageUrl.isNotBlank()) {
            var isLoaded by remember(place.imageUrl) { mutableStateOf(false) }
            var showPreview by remember(place.imageUrl) { mutableStateOf(true) }
            val preview = remember(place.imagePreview) { decodePreview(place.imagePreview) }
            if (preview != null && showPreview) {
                Image(preview, contentDescription = null, Modifier.fillMaxSize().blur(8.dp), contentScale = ContentScale.Crop)
            }
            AsyncImage(
                model = if (isSmall) place.thumbUrl.ifBlank { place.imageUrl } else place.imageUrl,
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { isLoaded = true },
                contentScale = ContentScale.Crop
            )
            if (isLoaded) LaunchedEffect(place.imageUrl) {
                delay(PHOTO_FADE_MS + 50L) // pregled ostaje ispod dok se prava slika ne pojavi do kraja
                showPreview = false
            }
        } else {
            val color = MaterialTheme.colorScheme.outlineVariant
            Canvas(Modifier.fillMaxSize()) {
                val body = size.minDimension * .4f
                val piece = Path().apply {
                    addPiece((size.width - body * (1 + TAB)) / 2, (size.height - body * (1 - TAB)) / 2, body, SinglePiece)
                }
                drawPath(piece, color)
            }
        }
    }
}
