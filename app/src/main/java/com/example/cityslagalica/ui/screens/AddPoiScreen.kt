package com.example.cityslagalica.ui.screens

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.cityslagalica.R
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.ui.components.ContentMaxWidth
import com.example.cityslagalica.ui.components.FieldRow
import com.example.cityslagalica.ui.components.Group
import com.example.cityslagalica.ui.components.Hairline
import com.example.cityslagalica.ui.components.MultilineField
import com.example.cityslagalica.ui.components.PrimaryButton
import com.example.cityslagalica.ui.components.rememberPhotoPicker
import com.example.cityslagalica.viewmodel.AppViewModel

@Composable
fun AddPoiScreen(viewModel: AppViewModel, bottomPadding: Dp, onPoiAdded: (String) -> Unit) {
    val myLocation by viewModel.myLocation.collectAsState()
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val pickPhoto = rememberPhotoPicker(canRemove = photo != null) { photo = it }

    LaunchedEffect(Unit) { viewModel.wakeUp(ServerFunction.ADD_POI) }

    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    val next = sentences.copy(imeAction = ImeAction.Next)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.statusBarsPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text("Novo mesto", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        myLocation?.let { "Biće dodato tamo gde stojite, uz tačnost od ${it.accuracy.toInt()} m" }
                            ?: "Čeka se GPS signal",
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Group {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(if (photo == null) 120.dp else 220.dp)
                            .clickable(role = Role.Button, onClickLabel = "Izaberi fotografiju", onClick = pickPhoto),
                        contentAlignment = Alignment.Center
                    ) {
                        if (photo != null) {
                            AsyncImage(photo, "Fotografija mesta", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(painterResource(R.drawable.ic_camera), null, Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
                                Text(
                                    "Dodaj fotografiju",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Group {
                    FieldRow("Naziv", title, { title = it }, "Fontana na trgu", keyboardOptions = next)
                    Hairline(Modifier.padding(start = 16.dp))
                    FieldRow("Kategorija", category, { category = it }, "Spomenik, park", keyboardOptions = next)
                    Hairline(Modifier.padding(start = 16.dp))
                    MultilineField("Opis", description, { description = it }, "Šta je ovde zanimljivo", minLines = 3, keyboardOptions = sentences)
                }

                Group {
                    MultilineField("Pitanje", question, { question = it }, "Koje godine je podignut spomenik", keyboardOptions = sentences)
                    Hairline(Modifier.padding(start = 16.dp))
                    FieldRow(
                        "Odgovor", answer, { answer = it }, "1892",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                    )
                }

                error?.let {
                    Text(
                        it,
                        Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                PrimaryButton(
                    text = "Dodaj mesto",
                    onClick = {
                        val location = myLocation ?: return@PrimaryButton
                        isSubmitting = true
                        error = null
                        viewModel.addPoi(
                            title = title,
                            description = description,
                            lat = location.latitude,
                            lng = location.longitude,
                            category = category,
                            question = question,
                            answer = answer,
                            imageUri = photo,
                            onResult = { success, message ->
                                isSubmitting = false
                                if (success) {
                                    val added = title.trim()
                                    title = ""
                                    description = ""
                                    category = ""
                                    question = ""
                                    answer = ""
                                    photo = null
                                    onPoiAdded(added)
                                } else {
                                    error = message
                                }
                            }
                        )
                    },
                    enabled = myLocation != null && listOf(title, description, question, answer).all { it.isNotBlank() },
                    isLoading = isSubmitting
                )
                Text(
                    "Fotografija i kategorija nisu obavezne. Novo mesto donosi 5 poena.",
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
