// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.screens

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.R
import com.example.cityslagalica.data.PrivateProfile
import com.example.cityslagalica.data.ServerFunction
import com.example.cityslagalica.ui.components.Avatar
import com.example.cityslagalica.ui.components.FieldRow
import com.example.cityslagalica.ui.components.GoogleButton
import com.example.cityslagalica.ui.components.Group
import com.example.cityslagalica.ui.components.Hairline
import com.example.cityslagalica.ui.components.LegalSheet
import com.example.cityslagalica.ui.components.MessageSlot
import com.example.cityslagalica.ui.components.PrimaryButton
import com.example.cityslagalica.ui.components.RowDivider
import com.example.cityslagalica.ui.components.ScreenMargin
import com.example.cityslagalica.ui.components.TextLink
import com.example.cityslagalica.ui.components.linkStyle
import com.example.cityslagalica.ui.components.rememberPhotoPicker
import com.example.cityslagalica.ui.theme.pressHighlight
import com.example.cityslagalica.util.LegalDocument
import com.example.cityslagalica.util.isValidUsername
import com.example.cityslagalica.util.missingPasswordRules
import com.example.cityslagalica.viewmodel.AppViewModel

private enum class Pending { Form, Google }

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
    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pending by remember { mutableStateOf<Pending?>(null) } // dugme koje čeka odgovor servera
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val pickPhoto = rememberPhotoPicker(canRemove = photo != null) { photo = it }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    // Samo pri registraciji: stari nalozi mogu da imaju slabiju lozinku i moraju i dalje da se prijave
    val missingPassword = if (isLogin || needsProfile) emptyList() else missingPasswordRules(password)

    LaunchedEffect(showProfileFields) {
        if (showProfileFields) viewModel.wakeUp(ServerFunction.CREATE_PROFILE)
    }

    val onResult = { success: Boolean, message: String? ->
        pending = null
        if (!success) error = message
    }

    fun submit() {
        if (pending != null) return
        focusManager.clearFocus()
        notice = null
        error = when {
            !needsProfile && (email.isBlank() || password.isBlank()) -> "Unesite email i lozinku"
            !showProfileFields -> null
            !isValidUsername(username.trim()) -> "Korisničko ime mora imati 3 do 20 slova, brojeva, crtica ili donjih crta"
            googleName == null && firstName.isBlank() -> "Unesite ime"
            missingPassword.isNotEmpty() -> "Lozinka ne ispunjava sve uslove"
            else -> null
        }
        if (error != null) return
        pending = Pending.Form
        if (!showProfileFields) {
            viewModel.signIn(email.trim(), password, onResult)
            return
        }
        val details = if (googleName != null) {
            PrivateProfile(
                firstName = googleName.substringBefore(' ').take(50),
                lastName = googleName.substringAfter(' ', "").trim().take(50)
            )
        } else {
            PrivateProfile(firstName.trim(), lastName.trim(), phoneNumber.trim())
        }
        if (needsProfile) {
            viewModel.createProfile(username.trim(), details, photo, onResult)
        } else {
            viewModel.signUp(email.trim(), password, username.trim(), details, photo, onResult)
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenMargin, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (!showProfileFields) {
                Image(painterResource(R.drawable.logo), "Logo: slagalica kojoj se pridružuje novi deo", Modifier.padding(top = 24.dp).size(88.dp))
            }
            Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        needsProfile -> "Još samo ime"
                        isLogin -> "Gradska Slagalica"
                        else -> "Novi nalog"
                    },
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    when {
                        needsProfile -> "Drugi igrači vas vide pod korisničkim imenom"
                        isLogin -> "Pronađite mesto u gradu, dođite do njega i odgovorite na pitanje"
                        else -> "Napravite ga preko Google naloga ili emaila"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!needsProfile) {
                GoogleButton(
                    onClick = {
                        if (pending == null) {
                            pending = Pending.Google
                            error = null
                            viewModel.signInWithGoogle(context, onResult)
                        }
                    },
                    isPending = pending == Pending.Google
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Hairline(Modifier.weight(1f))
                    Text("ili", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Hairline(Modifier.weight(1f))
                }
            }

            if (showProfileFields) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(photo?.toString().orEmpty(), username, 60.dp)
                    TextLink(if (photo == null) "Dodaj fotografiju" else "Promeni fotografiju", pickPhoto)
                }
            }

            val next = KeyboardOptions(imeAction = ImeAction.Next)
            Column {
                Group {
                    if (showProfileFields) {
                        FieldRow(
                            "Korisničko ime", username, { username = it },
                            keyboardOptions = if (googleName != null) KeyboardOptions(imeAction = ImeAction.Done) else next,
                            keyboardActions = KeyboardActions(onDone = { submit() })
                        )
                    }
                    if (showProfileFields && googleName == null) {
                        val names = next.copy(capitalization = KeyboardCapitalization.Words)
                        RowDivider()
                        FieldRow("Ime", firstName, { firstName = it }, contentType = ContentType.PersonFirstName, keyboardOptions = names)
                        RowDivider()
                        FieldRow("Prezime (neobavezno)", lastName, { lastName = it }, contentType = ContentType.PersonLastName, keyboardOptions = names)
                        RowDivider()
                        FieldRow(
                            "Telefon (neobavezno)", phoneNumber, { phoneNumber = it },
                            contentType = ContentType.PhoneNumber,
                            keyboardOptions = next.copy(keyboardType = KeyboardType.Phone)
                        )
                    }
                    if (!needsProfile) {
                        if (showProfileFields) RowDivider()
                        FieldRow(
                            "Email", email, { email = it },
                            contentType = ContentType.EmailAddress,
                            keyboardOptions = next.copy(keyboardType = KeyboardType.Email)
                        )
                        RowDivider()
                        PasswordRow(password, { password = it }, isNew = !isLogin, onDone = ::submit)
                    }
                }

                val passwordHint = "Lozinki još treba: ${missingPassword.joinToString()}"
                    .takeIf { missingPassword.isNotEmpty() && password.isNotEmpty() }
                MessageSlot(error ?: notice ?: passwordHint, isError = error != null)

                PrimaryButton(
                    text = when {
                        needsProfile -> "Počni"
                        isLogin -> "Prijavi se"
                        else -> "Napravi nalog"
                    },
                    onClick = ::submit,
                    pendingText = when {
                        needsProfile -> "Čuva se"
                        isLogin -> "Prijavljivanje"
                        else -> "Pravi se nalog"
                    },
                    isPending = pending == Pending.Form
                )
                if (showProfileFields) Consent(Modifier.padding(top = 16.dp))
            }

            // Kad ne stanu u jedan red, druga veza prelazi ispod prve
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextLink(
                    when {
                        needsProfile -> "Odjavi se"
                        isLogin -> "Napravi nalog"
                        else -> "Već imam nalog"
                    },
                    onClick = {
                        if (needsProfile) viewModel.signOut() else isLogin = !isLogin
                        error = null
                        notice = null
                    }
                )
                if (!showProfileFields) TextLink("Zaboravljena lozinka", onClick = {
                    notice = null
                    error = if (email.isBlank()) "Unesite email, pa dodirnite ponovo" else null
                    if (email.isNotBlank()) viewModel.resetPassword(email.trim()) { success, message ->
                        if (success) notice = "Poslali smo vam email za novu lozinku" else error = message
                    }
                })
            }
        }
    }
}

@Composable
private fun Consent(modifier: Modifier) {
    var openDocument by rememberSaveable { mutableStateOf<LegalDocument?>(null) }
    val style = linkStyle(MaterialTheme.colorScheme.primary)
    Text(
        buildAnnotatedString {
            append("Kad napravite nalog, prihvatate ")
            withLink(LinkAnnotation.Clickable("terms", style) { openDocument = LegalDocument.TERMS }) { append("uslove korišćenja") }
            append(" i potvrđujete da imate bar 15\u00A0godina. Kako čuvamo podatke piše u ")
            withLink(LinkAnnotation.Clickable("privacy", style) { openDocument = LegalDocument.PRIVACY }) { append("politici privatnosti") }
            append(".")
        },
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    openDocument?.let { LegalSheet(it, onDismiss = { openDocument = null }) }
}

@Composable
private fun PasswordRow(password: String, onChange: (String) -> Unit, isNew: Boolean, onDone: () -> Unit) {
    var isVisible by remember { mutableStateOf(false) }
    FieldRow(
        "Lozinka", password, onChange,
        contentType = if (isNew) ContentType.NewPassword else ContentType.Password,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation()
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(interactionSource = null, indication = pressHighlight(CircleShape), role = Role.Button) { isVisible = !isVisible }
                .semantics { contentDescription = if (isVisible) "Sakrij lozinku" else "Prikaži lozinku" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(if (isVisible) R.drawable.ic_hide else R.drawable.ic_show), null,
                Modifier.size(22.dp), MaterialTheme.colorScheme.primary
            )
        }
    }
}
