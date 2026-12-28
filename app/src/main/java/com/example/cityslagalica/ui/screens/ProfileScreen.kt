// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.screens

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cityslagalica.BuildConfig
import com.example.cityslagalica.R
import com.example.cityslagalica.data.PlaceState
import com.example.cityslagalica.data.PrivateProfile
import com.example.cityslagalica.ui.components.AccentSwitch
import com.example.cityslagalica.ui.components.Avatar
import com.example.cityslagalica.ui.components.ContentMaxWidth
import com.example.cityslagalica.ui.components.DeleteButton
import com.example.cityslagalica.ui.components.DialogButton
import com.example.cityslagalica.ui.components.FieldRow
import com.example.cityslagalica.ui.components.Group
import com.example.cityslagalica.ui.components.LegalSheet
import com.example.cityslagalica.ui.components.PrimaryButton
import com.example.cityslagalica.ui.components.PuzzleBoard
import com.example.cityslagalica.ui.components.RowDivider
import com.example.cityslagalica.ui.components.ScreenMargin
import com.example.cityslagalica.ui.components.ScreenSurface
import com.example.cityslagalica.ui.components.Skeleton
import com.example.cityslagalica.ui.components.SkeletonBlock
import com.example.cityslagalica.ui.components.SkeletonRows
import com.example.cityslagalica.ui.components.TextLink
import com.example.cityslagalica.ui.components.rememberPhotoPicker
import com.example.cityslagalica.ui.theme.tabular
import com.example.cityslagalica.util.LegalDocument
import com.example.cityslagalica.viewmodel.AppViewModel
import com.example.cityslagalica.viewmodel.Session

@Composable
fun ProfileScreen(viewModel: AppViewModel, bottomPadding: Dp) {
    val session by viewModel.session.collectAsState()
    val user = (session as? Session.Ready)?.user
    val details by viewModel.privateProfile.collectAsState()
    val pois by viewModel.allPois.collectAsState()
    val leaderboard by viewModel.leaderboard.collectAsState()
    val shareLocation by viewModel.shareLocation.collectAsState()
    val newPhoto by viewModel.newPhoto.collectAsState()
    val isDeleting by viewModel.isDeletingAccount.collectAsState()
    var showSignOut by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var openDocument by rememberSaveable { mutableStateOf<LegalDocument?>(null) }
    var showEdit by rememberSaveable { mutableStateOf(false) }

    ScreenSurface {
        if (user == null) {
            ProfileSkeleton()
        } else {
            Column(
                Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = ScreenMargin, end = ScreenMargin, top = 24.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    val photo = newPhoto?.toString() ?: user.photoUrl
                    Avatar(photo, user.username, AVATAR_SIZE, "Vaša fotografija".takeIf { photo.isNotBlank() })
                    Column(Modifier.weight(1f)) {
                        Text(
                            user.username,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        val rank = leaderboard.orEmpty().indexOfFirst { it.uid == user.uid } + 1
                        val name = details?.run { "$firstName $lastName".trim() }.orEmpty()
                        Text(
                            listOfNotNull(name.takeIf { it.isNotEmpty() }, "$rank. na rang listi".takeIf { rank > 0 }).joinToString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextLink("Izmeni", onClick = { showEdit = true })
                }

                val places = pois.orEmpty().filter { it.stateFor(user.uid) != PlaceState.OWN } // na svoja pitanja ne odgovara
                if (places.isNotEmpty()) Group {
                    Row(Modifier.padding(16.dp)) {
                        Text("Vaša slagalica", Modifier.weight(1f).alignByBaseline(), style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${places.count { user.uid in it.answeredBy }} od ${places.size}\u00A0mesta",
                            Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PuzzleBoard(places, user.uid, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
                }

                Group {
                    Stat("Poeni", user.points)
                    RowDivider()
                    Stat("Tačni odgovori", user.quizzesCompleted)
                    RowDivider()
                    Stat("Dodata mesta", user.poisAdded)
                }

                Group {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(shareLocation, role = Role.Switch, onValueChange = viewModel::setShareLocation)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Deli moju lokaciju", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Dok koristite aplikaciju, drugi igrači na mapi vide gde ste i vaše korisničko ime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AccentSwitch(shareLocation)
                    }
                }

                Group {
                    Info("Kako se dobijaju poeni", "Novo mesto donosi 5\u00A0poena, a tačan odgovor na pitanje drugog igrača 10.")
                }

                Group {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { showSignOut = true }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text("Odjavi se", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Group {
                    LegalDocument.entries.forEachIndexed { index, document ->
                        if (index > 0) RowDivider()
                        DocumentRow(document.title, onClick = { openDocument = document })
                    }
                }

                DeleteButton("Obriši nalog", onClick = { showDelete = true }, Modifier.fillMaxWidth())

                Text(
                    "Verzija ${BuildConfig.VERSION_NAME}\n© 2026 sstjepa. Sva prava zadržana.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    details?.takeIf { showEdit && user != null }?.let {
        EditProfileSheet(viewModel, newPhoto?.toString() ?: user!!.photoUrl, user!!.username, it, onDismiss = { showEdit = false })
    }

    openDocument?.let { LegalSheet(it, onDismiss = { openDocument = null }) }

    if (showSignOut) {
        AlertDialog(
            onDismissRequest = { showSignOut = false },
            title = { Text("Odjava") },
            text = { Text("Poeni i rešena mesta ostaju sačuvani na vašem nalogu.", style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                DialogButton("Odjavi se", onClick = {
                    showSignOut = false
                    viewModel.signOut()
                })
            },
            dismissButton = { DialogButton("Otkaži", onClick = { showSignOut = false }) }
        )
    }

    if (showDelete || isDeleting) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Brisanje naloga") },
            text = {
                Text(
                    "Trajno se brišu profil, poeni, rešena mesta, fotografija, lični podaci i lokacija. " +
                        "Mesta koja ste dodali ostaju na mapi, bez vašeg imena.",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                DeleteButton(
                    "Obriši nalog",
                    onClick = {
                        viewModel.deleteAccount()
                        showDelete = false
                    },
                    pendingText = "Briše se nalog",
                    isPending = isDeleting
                )
            },
            dismissButton = { if (!isDeleting) DialogButton("Otkaži", onClick = { showDelete = false }) }
        )
    }
}

private val AVATAR_SIZE = 60.dp

@Composable
private fun ProfileSkeleton() = Skeleton(Modifier.widthIn(max = ContentMaxWidth).padding(horizontal = ScreenMargin, vertical = 24.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        SkeletonRows(1, AVATAR_SIZE, CircleShape, AVATAR_SIZE, margin = 0.dp)
        SkeletonBlock(Modifier.fillMaxWidth().height(260.dp), MaterialTheme.shapes.large)
        SkeletonBlock(Modifier.fillMaxWidth().height(156.dp), MaterialTheme.shapes.large)
    }
}

@Composable
private fun Stat(label: String, value: Int) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp).semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text("$value", style = MaterialTheme.typography.titleMedium.tabular(), textAlign = TextAlign.End)
    }
}

@Composable
private fun DocumentRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Info(title: String, text: String) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    viewModel: AppViewModel,
    photoUrl: String,
    username: String,
    details: PrivateProfile,
    onDismiss: () -> Unit
) {
    var firstName by rememberSaveable { mutableStateOf(details.firstName) }
    var lastName by rememberSaveable { mutableStateOf(details.lastName) }
    var phoneNumber by rememberSaveable { mutableStateOf(details.phoneNumber) }
    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    val pickPhoto = rememberPhotoPicker(canRemove = photo != null) { photo = it }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenMargin)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text("Izmena profila", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(photo?.toString() ?: photoUrl, username, AVATAR_SIZE)
                TextLink(if (photo == null && photoUrl.isBlank()) "Dodaj fotografiju" else "Promeni fotografiju", pickPhoto)
            }
            Group {
                val next = KeyboardOptions(imeAction = ImeAction.Next)
                FieldRow("Ime", firstName, { firstName = it }, keyboardOptions = next)
                RowDivider()
                FieldRow("Prezime (neobavezno)", lastName, { lastName = it }, keyboardOptions = next)
                RowDivider()
                FieldRow(
                    "Telefon (neobavezno)", phoneNumber, { phoneNumber = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done)
                )
            }
            Text(
                "Ime, prezime i telefon vidite samo vi",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PrimaryButton(
                "Sačuvaj izmene",
                onClick = {
                    viewModel.updateProfile(PrivateProfile(firstName.trim(), lastName.trim(), phoneNumber.trim()), photo)
                    onDismiss()
                },
                enabled = firstName.isNotBlank()
            )
        }
    }
}
