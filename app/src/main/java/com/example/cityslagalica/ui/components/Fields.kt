// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.ui.theme.focusRing

/** Naziv je uvek iznad vrednosti, na istoj levoj liniji. [example] je samo pomoć dok je polje prazno. */
@Composable
fun FieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    example: String = "",
    minLines: Int = 1,
    singleLine: Boolean = minLines == 1,
    contentType: ContentType? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    val focus = remember { FocusRequester() }
    val source = remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .focusRing(isFocused)
            .clickable(interactionSource = null, indication = null) { focus.requestFocus() }
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = if (trailing == null) 16.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(
                label,
                Modifier.clearAndSetSemantics { }, // čita se uz samo polje
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PlainTextField(
                value, onValueChange, label, example,
                Modifier.fillMaxWidth().focusRequester(focus),
                contentType, keyboardOptions, keyboardActions, visualTransformation, singleLine, minLines, source
            )
        }
        trailing?.invoke()
    }
}

/** Može da se ukuca bilo šta, a ispod polja su [options] koje već postoje i sadrže ukucani tekst. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComboFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    options: List<String>,
    example: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    var isOpen by remember { mutableStateOf(false) }
    val matching = options.filter { it.contains(value.trim(), ignoreCase = true) && !it.equals(value.trim(), ignoreCase = true) }
    ExposedDropdownMenuBox(expanded = isOpen && matching.isNotEmpty(), onExpandedChange = { isOpen = it }) {
        Box(Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)) {
            FieldRow(
                label, value,
                onValueChange = {
                    onValueChange(it)
                    isOpen = true
                },
                example = example,
                keyboardOptions = keyboardOptions
            )
        }
        ExposedDropdownMenu(
            expanded = isOpen && matching.isNotEmpty(),
            onDismissRequest = { isOpen = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium
        ) {
            matching.take(6).forEach { option ->
                DropdownMenuItem(
                    text = {
                        OneLineText(
                            option.replaceFirstChar(Char::uppercase),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = {
                        onValueChange(option)
                        isOpen = false
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp) // u liniji sa tekstom polja
                )
            }
        }
    }
}

@Composable
fun PlainTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    contentType: ContentType? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null
) {
    // Dok se kuca, redovi ne smeju da se prelamaju iznova kao u gotovom pasusu
    val style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Simple)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics {
            contentDescription = label
            if (contentType != null) this.contentType = contentType
        },
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        minLines = minLines,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
    ) { field ->
        Box {
            if (value.isEmpty()) {
                Text(
                    placeholder, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (singleLine) 1 else Int.MAX_VALUE
                )
            }
            field()
        }
    }
}
