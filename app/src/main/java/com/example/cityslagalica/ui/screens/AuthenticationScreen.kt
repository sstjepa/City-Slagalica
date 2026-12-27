package com.example.cityslagalica.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.cityslagalica.data.PrivateProfile
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.util.createCameraImageUri
import com.example.cityslagalica.util.isValidUsername
import com.example.cityslagalica.util.missingPasswordRules
import com.example.cityslagalica.viewmodel.AppViewModel

@Composable
fun AuthenticationScreen(viewModel: AppViewModel, needsProfile: Boolean) {
    var isLogin by rememberSaveable { mutableStateOf(true) }
    val showProfileFields = needsProfile || !isLogin
    val googleName = if (needsProfile) viewModel.googleName else null
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var tempCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPhotoOptions by remember { mutableStateOf(false) }

    // Samo pri registraciji: stari nalozi mogu da imaju slabiju lozinku i moraju i dalje da se prijave
    val missingPassword = if (isLogin || needsProfile) emptyList() else missingPasswordRules(password)

    LaunchedEffect(showProfileFields) {
        if (showProfileFields) viewModel.wakeUp(ServerFunction.CREATE_PROFILE)
    }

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
        if (uri != null) photoUri = uri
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
            text = when {
                needsProfile -> "Dovršite profil"
                isLogin -> "Prijavite se"
                else -> "Registrujte se"
            },
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(24.dp))

        if (showProfileFields) {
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
                        AsyncImage(
                            model = photoUri,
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

            if (googleName == null) Row(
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

            if (googleName == null) OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = { Text("Broj telefona (neobavezno)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                leadingIcon = { Icon(Icons.Default.Phone, null) }
            )
            Spacer(Modifier.height(12.dp))
        }

        if (!needsProfile) {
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
                },
                supportingText = if (missingPassword.isEmpty()) null else {
                    { Text("Još treba: ${missingPassword.joinToString()}") }
                }
            )
        }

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
                if (!showProfileFields) {
                    viewModel.signIn(email.trim(), password) { success, error ->
                        isLoading = false
                        if (!success) errorMessage = error
                    }
                } else {
                    when {
                        !isValidUsername(username.trim()) -> {
                            errorMessage = "Korisničko ime mora imati 3 do 20 slova, brojeva, crtica ili donjih crta"
                            isLoading = false
                        }
                        googleName == null && firstName.isBlank() -> {
                            errorMessage = "Unesite ime"
                            isLoading = false
                        }
                        googleName == null && lastName.isBlank() -> {
                            errorMessage = "Unesite prezime"
                            isLoading = false
                        }
                        missingPassword.isNotEmpty() -> {
                            errorMessage = "Lozinka ne ispunjava sve uslove"
                            isLoading = false
                        }
                        else -> {
                            val details = if (googleName != null) {
                                PrivateProfile(
                                    firstName = googleName.substringBefore(' ').take(50),
                                    lastName = googleName.substringAfter(' ', "").trim().take(50)
                                )
                            } else {
                                PrivateProfile(firstName.trim(), lastName.trim(), phoneNumber.trim())
                            }
                            val onResult = { success: Boolean, error: String? ->
                                isLoading = false
                                if (!success) errorMessage = error
                            }
                            if (needsProfile) {
                                viewModel.createProfile(username.trim(), details, photoUri, onResult)
                            } else {
                                viewModel.signUp(email.trim(), password, username.trim(), details, photoUri, onResult)
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && (needsProfile || email.isNotBlank() && password.isNotBlank())
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(
                    when {
                        needsProfile -> "Sačuvaj"
                        isLogin -> "Prijavi se"
                        else -> "Registruj se"
                    }
                )
            }
        }

        if (!needsProfile) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    isLoading = true
                    errorMessage = null
                    viewModel.signInWithGoogle(context) { success, error ->
                        isLoading = false
                        if (!success) errorMessage = error
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            ) {
                Text("Nastavi sa Google nalogom")
            }
        }

        Spacer(Modifier.height(16.dp))

        TextButton(onClick = {
            if (needsProfile) viewModel.signOut() else isLogin = !isLogin
            errorMessage = null
        }) {
            Text(
                when {
                    needsProfile -> "Odjavi se"
                    isLogin -> "Nemate nalog? Registrujte se"
                    else -> "Već imate nalog? Prijavite se"
                }
            )
        }

        if (!showProfileFields) {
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
                            val uri = createCameraImageUri(context)
                            tempCameraUri = uri
                            cameraLauncher.launch(uri)
                            showPhotoOptions = false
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
