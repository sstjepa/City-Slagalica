// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.QuizResult
import com.example.cityslagalica.ui.theme.EaseOut
import com.example.cityslagalica.ui.theme.focusRing
import com.example.cityslagalica.ui.theme.softShadow
import com.example.cityslagalica.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizSheet(
    poi: PoiEntity,
    solvedCount: Int,
    points: Int,
    checkAnswer: (String, (QuizResult) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var answer by rememberSaveable { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var isCorrect by rememberSaveable { mutableStateOf(false) }
    val pointsBefore = rememberSaveable { points }
    val haptics = LocalHapticFeedback.current

    fun check() {
        if (answer.isBlank() || isChecking) return
        isChecking = true
        error = null
        checkAnswer(answer) { result ->
            isChecking = false
            when (result) {
                QuizResult.CORRECT -> {
                    isCorrect = true
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                }
                QuizResult.WRONG -> {
                    error = "Nije tačno, pokušajte ponovo"
                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                }
                QuizResult.ALREADY_ANSWERED -> error = "Ovo pitanje ste već rešili"
                QuizResult.ERROR -> error = "Provera nije uspela. Proverite internet i pokušajte ponovo."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        AnimatedContent(
            targetState = isCorrect,
            // Pitanje prvo nestane celo, pa tek onda dolazi rezultat, da se ne vide jedno kroz drugo
            transitionSpec = { fadeIn(tween(200, delayMillis = 100)) togetherWith fadeOut(tween(100)) },
            label = "quiz"
        ) { correct ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenMargin)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 16.dp)
            ) {
                if (correct) {
                    // Poeni stižu sa servera odmah posle odgovora, ali ne u istom trenutku
                    CorrectAnswer(poi, solvedCount, maxOf(points, pointsBefore + poi.scoreValue))
                    PrimaryButton("Zatvori", onDismiss, Modifier.padding(top = 32.dp))
                } else {
                    val focus = remember { FocusRequester() }
                    val source = remember { MutableInteractionSource() }
                    val isFocused by source.collectIsFocusedAsState()
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    Text(
                        poi.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        poi.quizQuestion,
                        Modifier.padding(top = 4.dp, bottom = 20.dp),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        "Vaš odgovor",
                        Modifier.padding(bottom = 6.dp).clearAndSetSemantics { }, // čita se uz samo polje
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PlainTextField(
                        value = answer,
                        onValueChange = {
                            answer = it
                            error = null
                        },
                        label = "Vaš odgovor",
                        placeholder = "",
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRing(isFocused, MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
                            .focusRequester(focus)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions { check() },
                        interactionSource = source
                    )
                    MessageSlot(error)
                    PrimaryButton(
                        "Proveri odgovor", ::check,
                        enabled = answer.isNotBlank(),
                        pendingText = "Proverava se",
                        isPending = isChecking
                    )
                }
            }
        }
    }
}

/** Jedini veliki trenutak u aplikaciji: mesto postaje deo slagalice. */
@Composable
private fun CorrectAnswer(poi: PoiEntity, solvedCount: Int, points: Int) {
    val drop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drop.animateTo(1f, tween(450, easing = EaseOut)) }
    val shape = PieceShape()

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .graphicsLayer {
                    val rest = 1 - drop.value
                    translationY = -48.dp.toPx() * rest
                    rotationZ = -14f * rest
                    scaleX = 1 + .15f * rest
                    scaleY = scaleX
                    alpha = (drop.value * 2).coerceAtMost(1f)
                }
                .size(232.dp)
                .softShadow(shape)
                .clip(shape)
                .background(MaterialTheme.colorScheme.onSurface)
        ) {
            if (poi.imageUrl.isNotBlank()) PlacePhoto(poi, Modifier.size(232.dp), "Fotografija mesta: ${poi.title}")
        }
        Text("Tačno", style = MaterialTheme.typography.headlineLarge)
        Text(
            "${poi.title} je vaš $solvedCount.\u00A0deo slagalice",
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Text("+${poi.scoreValue}", style = MaterialTheme.typography.displayLarge.tabular())
        Text(
            "ukupno $points\u00A0poena",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
