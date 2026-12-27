// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.R
import com.example.cityslagalica.util.BlockType
import com.example.cityslagalica.util.LegalDocument
import com.example.cityslagalica.util.TextBlock
import com.example.cityslagalica.util.parseDocument

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalSheet(document: LegalDocument, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val blocks = remember(document) {
        document.files.flatMap { file ->
            parseDocument(context.assets.open("legal/$file").bufferedReader().use { it.readText() })
        }.filter { it.type != BlockType.TITLE } // naslov stoji iznad teksta i ne pomera se sa njim
    }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Row(
            Modifier.fillMaxWidth().padding(start = ScreenMargin, end = 14.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(document.title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            CircleButton(R.drawable.ic_close, "Zatvori", onDismiss)
        }
        LazyColumn(
            contentPadding = PaddingValues(
                start = ScreenMargin,
                end = ScreenMargin,
                bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            )
        ) {
            items(blocks) { Block(it) }
        }
    }
}

@Composable
private fun Block(block: TextBlock) {
    val color = MaterialTheme.colorScheme.primary
    val text = remember(block, color) { withLinks(block.text, color) }
    val body = MaterialTheme.typography.bodyLarge
    when (block.type) {
        BlockType.TITLE, BlockType.HEADING ->
            Text(text, Modifier.padding(top = 24.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        BlockType.ITEM -> Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("\u2022", style = body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text, style = body)
        }
        BlockType.PARAGRAPH -> Text(text, Modifier.padding(bottom = 12.dp), style = body)
    }
}

private val WebAddress = Regex("https?://[^\\s)]*[^\\s).,]")

private fun withLinks(text: String, color: Color): AnnotatedString = buildAnnotatedString {
    var end = 0
    for (match in WebAddress.findAll(text)) {
        append(text, end, match.range.first)
        withLink(LinkAnnotation.Url(match.value, linkStyle(color))) { append(match.value.substringAfter("://")) }
        end = match.range.last + 1
    }
    append(text, end, text.length)
}

fun linkStyle(color: Color) = TextLinkStyles(SpanStyle(color = color))
