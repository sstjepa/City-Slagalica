package com.example.cityslagalica.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.cityslagalica.viewmodel.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPoiScreen(
    viewModel: AppViewModel,
    onPoiAdded: () -> Unit = {}
) {
    val myLocation by viewModel.myLocation.collectAsState()
    val username by viewModel.username.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var quizQuestion by remember { mutableStateOf("") }
    var quizAnswer by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var showImageSourceDialog by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        android.util.Log.d("AddPoiScreen", "Gallery selected: $uri")
        selectedImageUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        android.util.Log.d("AddPoiScreen", "Camera result: success=$success, tempUri=$tempCameraUri")
        if (success && tempCameraUri != null) {
            selectedImageUri = tempCameraUri
            android.util.Log.d("AddPoiScreen", "Photo captured successfully: $selectedImageUri")
        } else {
            android.util.Log.e("AddPoiScreen", "Photo capture failed")
            tempCameraUri = null
        }
    }

    fun createTempImageUri(): Uri? {
        return try {
            val timeStamp = System.currentTimeMillis()
            val imageFileName = "poi_photo_$timeStamp.jpg"
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, imageFileName)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CitySlagalica/POI")
                }
            }
            val uri = context.contentResolver.insert(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
            android.util.Log.d("AddPoiScreen", "Created temp URI: $uri")
            uri
        } catch (e: Exception) {
            android.util.Log.e("AddPoiScreen", "Error creating temp URI", e)
            null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dodaj novu lokaciju") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Icon(Icons.Default.Info, contentDescription = null)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Dodajte interesantnu lokaciju na trenutnoj poziciji. Dodajte fotografiju, opis i kreirajte kviz pitanje za druge korisnike!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            myLocation?.let { loc ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Place, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Trenutna lokacija", style = MaterialTheme.typography.labelSmall)
                            Text(
                                "Lat: ${loc.latitude.format(5)}, Lng: ${loc.longitude.format(5)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            } ?: run {
                Text(
                    "Čeka se GPS signal...",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Naziv lokacije *") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Edit, null) },
                singleLine = true
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Kategorija (npr. spomenik, muzej, park)") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Star, null) },
                singleLine = true
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Opis lokacije *") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                minLines = 6,
                maxLines = 6,
                textStyle = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(16.dp))

            Text(
                "FOTOGRAFIJA",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                onClick = { showImageSourceDialog = true }
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedImageUri != null) {
                        Image(
                            painter = rememberAsyncImagePainter(selectedImageUri),
                            contentDescription = "Selected image",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp)
                            )
                            Text("Dodaj fotografiju")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                "KVIZ PITANJE",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = quizQuestion,
                onValueChange = { quizQuestion = it },
                label = { Text("Pitanje za kviz *") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 3,
                placeholder = { Text("Npr: Kada je ovaj spomenik podignut?") }
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = quizAnswer,
                onValueChange = { quizAnswer = it },
                label = { Text("Tačan odgovor *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Npr: 1892") }
            )

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (myLocation != null && username != null) {
                        isSubmitting = true
                        viewModel.addPoi(
                            title = title,
                            description = description,
                            lat = myLocation!!.latitude,
                            lng = myLocation!!.longitude,
                            author = username!!,
                            category = category.ifBlank { "opšte" },
                            question = quizQuestion,
                            answer = quizAnswer,
                            imageUri = selectedImageUri,
                            onResult = { success, error ->
                                isSubmitting = false
                                if (success) {
                                    showSuccessDialog = true
                                } else {
                                    android.util.Log.e("AddPoiScreen", "Error: $error")
                                }
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting &&
                        title.isNotBlank() &&
                        description.isNotBlank() &&
                        quizQuestion.isNotBlank() &&
                        quizAnswer.isNotBlank() &&
                        myLocation != null
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Dodaj lokaciju")
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "* Obavezna polja",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }

    if (showImageSourceDialog) {
        AlertDialog(
            onDismissRequest = { showImageSourceDialog = false },
            title = { Text("Izaberite izvor fotografije") },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            showImageSourceDialog = false
                            val uri = createTempImageUri()
                            if (uri != null) {
                                tempCameraUri = uri
                                cameraLauncher.launch(uri)
                            } else {
                                android.util.Log.e("AddPoiScreen", "Failed to create temp URI for camera")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AccountBox, null, modifier = Modifier.padding(end = 8.dp))
                        Text("Snimi fotografiju")
                    }
                    TextButton(
                        onClick = {
                            showImageSourceDialog = false
                            imagePickerLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.List, null, modifier = Modifier.padding(end = 8.dp))
                        Text("Izaberi iz galerije")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImageSourceDialog = false }) {
                    Text("Zatvori")
                }
            }
        )
    }

    if (showSuccessDialog) {
        AlertDialog(
            onDismissRequest = {
                showSuccessDialog = false
                title = ""
                description = ""
                category = ""
                quizQuestion = ""
                quizAnswer = ""
                selectedImageUri = null
                onPoiAdded()
            },
            icon = { Icon(Icons.Default.Check, contentDescription = null) },
            title = { Text("Uspešno dodato!") },
            text = { Text("Vaša lokacija je dodata na mapu. Osvojili ste 5 poena!") },
            confirmButton = {
                Button(onClick = {
                    showSuccessDialog = false
                    title = ""
                    description = ""
                    category = ""
                    quizQuestion = ""
                    quizAnswer = ""
                    selectedImageUri = null
                    onPoiAdded()
                }) {
                    Text("U redu")
                }
            }
        )
    }
}

private fun Double.format(decimals: Int) = "%.${decimals}f".format(this)
