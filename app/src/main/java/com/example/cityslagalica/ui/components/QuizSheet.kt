package com.example.cityslagalica.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.data.QuizResult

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
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
            label = "quiz"
        ) { correct ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 16.dp)
            ) {
                if (correct) {
                    CorrectAnswer(poi, solvedCount, points)
                    PrimaryButton("Nastavi", onDismiss, Modifier.padding(top = 32.dp))
                } else {
                    val focus = remember { FocusRequester() }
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
                    PlainTextField(
                        value = answer,
                        onValueChange = {
                            answer = it
                            error = null
                        },
                        label = "Vaš odgovor",
                        placeholder = "Vaš odgovor",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .focusRequester(focus)
                            .padding(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions { check() }
                    )
                    error?.let {
                        Text(
                            it,
                            Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    PrimaryButton(
                        "Potvrdi", ::check, Modifier.padding(top = 20.dp),
                        enabled = answer.isNotBlank(),
                        isLoading = isChecking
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
    LaunchedEffect(Unit) { drop.animateTo(1f, tween(450, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) }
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
                .dropShadow(shape, Shadow(radius = 24.dp, color = Color.Black.copy(alpha = .22f), offset = DpOffset(3.dp, 5.dp)))
                .clip(shape)
                .background(MaterialTheme.colorScheme.onSurface)
        ) {
            if (poi.imageUrl.isNotBlank()) PlacePhoto(poi.imageUrl, Modifier.size(232.dp))
        }
        Text("Tačno", style = MaterialTheme.typography.headlineLarge)
        Text(
            "${poi.title} je vaš $solvedCount. deo slagalice",
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Text("+${poi.scoreValue}", style = MaterialTheme.typography.displayLarge)
        Text(
            "ukupno $points poena",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
