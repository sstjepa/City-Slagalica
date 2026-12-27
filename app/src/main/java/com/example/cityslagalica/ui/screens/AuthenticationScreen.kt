package com.example.cityslagalica.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.cityslagalica.viewmodel.AppViewModel

@Composable
fun AuthenticationScreen(viewModel: AppViewModel) {
    var isLogin by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPhotoOptions by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        android.util.Log.d("AuthScreen", "Camera result: success=$success, tempUri=$tempCameraUri")
        if (success && tempCameraUri != null) {
            photoUri = tempCameraUri
            android.util.Log.d("AuthScreen", "Photo captured successfully: $photoUri")
        } else {
            android.util.Log.e("AuthScreen", "Photo capture failed")
            tempCameraUri = null
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        android.util.Log.d("AuthScreen", "Gallery selected: $uri")
        photoUri = uri
    }

    fun createTempImageUri(): Uri? {
        return try {
            val timeStamp = System.currentTimeMillis()
            val imageFileName = "user_photo_$timeStamp.jpg"
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, imageFileName)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CitySlagalica")
                }
            }
            val uri = context.contentResolver.insert(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
            android.util.Log.d("AuthScreen", "Created temp URI: $uri")
            uri
        } catch (e: Exception) {
            android.util.Log.e("AuthScreen", "Error creating temp URI", e)
            null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Gradska Slagalica",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(32.dp))

        Text(
            text = if (isLogin) "Prijavite se" else "Registrujte se",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(24.dp))

        if (!isLogin) {
            Card(
                modifier = Modifier
                    .size(120.dp)
                    .padding(bottom = 16.dp),
                onClick = { showPhotoOptions = true }
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoUri != null) {
                        Image(
                            painter = rememberAsyncImagePainter(photoUri),
                            contentDescription = "User photo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Dodaj fotografiju",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("Ime") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    leadingIcon = { Icon(Icons.Default.Person, null) }
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Prezime") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    leadingIcon = { Icon(Icons.Default.Person, null) }
                )
            }
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Korisničko ime") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.AccountCircle, null) }
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = { Text("Broj telefona") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                leadingIcon = { Icon(Icons.Default.Phone, null) }
            )
            Spacer(Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            leadingIcon = { Icon(Icons.Default.Email, null) }
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Lozinka") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            leadingIcon = { Icon(Icons.Default.Lock, null) },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        if (passwordVisible) Icons.Default.Check else Icons.Default.Close,
                        contentDescription = if (passwordVisible) "Sakrij" else "Prikaži"
                    )
                }
            }
        )

        if (errorMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                isLoading = true
                errorMessage = null
                if (isLogin) {
                    viewModel.signIn(email, password) { success, error ->
                        isLoading = false
                        if (!success) errorMessage = error
                    }
                } else {
                    when {
                        username.isBlank() -> {
                            errorMessage = "Unesite korisničko ime"
                            isLoading = false
                        }
                        firstName.isBlank() -> {
                            errorMessage = "Unesite ime"
                            isLoading = false
                        }
                        lastName.isBlank() -> {
                            errorMessage = "Unesite prezime"
                            isLoading = false
                        }
                        phoneNumber.isBlank() -> {
                            errorMessage = "Unesite broj telefona"
                            isLoading = false
                        }
                        email.isBlank() -> {
                            errorMessage = "Unesite email"
                            isLoading = false
                        }
                        password.isBlank() -> {
                            errorMessage = "Unesite lozinku"
                            isLoading = false
                        }
                        else -> {
                            viewModel.signUp(email, password, username, firstName, lastName, phoneNumber, photoUri) { success, error ->
                                isLoading = false
                                if (!success) errorMessage = error
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && email.isNotBlank() && password.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(if (isLogin) "Prijavi se" else "Registruj se")
            }
        }

        Spacer(Modifier.height(16.dp))

        TextButton(onClick = {
            isLogin = !isLogin
            errorMessage = null
        }) {
            Text(
                if (isLogin) "Nemate nalog? Registrujte se"
                else "Već imate nalog? Prijavite se"
            )
        }

        if (isLogin) {
            TextButton(onClick = {
                if (email.isNotBlank()) {
                    viewModel.resetPassword(email) { success, error ->
                        errorMessage = if (success) {
                            "Email za reset lozinke je poslat"
                        } else {
                            error
                        }
                    }
                } else {
                    errorMessage = "Unesite email adresu"
                }
            }) {
                Text("Zaboravili ste lozinku?")
            }
        }
    }

    if (showPhotoOptions) {
        AlertDialog(
            onDismissRequest = { showPhotoOptions = false },
            title = { Text("Izaberite fotografiju") },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            val uri = createTempImageUri()
                            if (uri != null) {
                                tempCameraUri = uri
                                cameraLauncher.launch(uri)
                                showPhotoOptions = false
                            } else {
                                errorMessage = "Greška pri kreiranju privremenog fajla za fotografiju"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AccountBox, null, modifier = Modifier.padding(end = 8.dp))
                        Text("Snimi fotografiju")
                    }
                    TextButton(
                        onClick = {
                            galleryLauncher.launch("image/*")
                            showPhotoOptions = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.List, null, modifier = Modifier.padding(end = 8.dp))
                        Text("Izaberi iz galerije")
                    }
                    if (photoUri != null) {
                        TextButton(
                            onClick = {
                                photoUri = null
                                tempCameraUri = null
                                showPhotoOptions = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.padding(end = 8.dp))
                            Text("Ukloni fotografiju")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoOptions = false }) {
                    Text("Zatvori")
                }
            }
        )
    }
}
