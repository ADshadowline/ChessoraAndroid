package org.chessora.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import org.chessora.app.BuildConfig
import org.chessora.app.R
import org.chessora.app.data.local.ClubPreferences
import org.chessora.app.ui.common.chessoraViewModel
import org.chessora.app.ui.language.AppLanguage
import org.chessora.app.ui.language.LanguagePickerDialog
import org.chessora.app.ui.language.currentAppLanguageTag
import org.chessora.app.ui.language.setAppLanguage

/**
 * "La mia foto" è stata spostata qui da ui/more/MoreScreen.kt su richiesta esplicita.
 * Le immagini di sfondo (apertura app/desktop) sono scelte una volta e restano solo sul
 * dispositivo (mai inviate al server) - vedi ClubPreferences.splashBackgroundUri/
 * desktopBackgroundUri, applicate con scrim automatico in SplashScreen.kt/HomeScreen.kt.
 */
@Composable
fun SettingsScreen(
    club: String?,
    identifiedPlayerName: String?,
    onChangeClub: () -> Unit,
    onLogout: () -> Unit,
    onAccountDeleted: () -> Unit,
    onResetSettings: () -> Unit,
    onOpenProfilePhoto: () -> Unit,
    onOpenIconSettings: () -> Unit,
    onOpenVideoChannelSettings: () -> Unit,
) {
    val viewModel = chessoraViewModel { app -> SettingsViewModel(app.repository, app.clubPreferences) }
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val splashBackgroundUri by viewModel.splashBackgroundUri.collectAsState()
    val desktopBackgroundUri by viewModel.desktopBackgroundUri.collectAsState()
    val hideReadReceipts by viewModel.hideReadReceipts.collectAsState()
    val lichessUsername by viewModel.lichessUsername.collectAsState()
    val chessComUsername by viewModel.chessComUsername.collectAsState()
    val useGraphicIcons by viewModel.useGraphicIcons.collectAsState()
    val context = LocalContext.current
    var showResetConfirmation by remember { mutableStateOf(false) }
    var showDeleteAccountConfirmation by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    val deletingAccount by viewModel.deletingAccount.collectAsState()
    val deleteAccountError by viewModel.deleteAccountError.collectAsState()

    LaunchedEffect(identifiedPlayerName) {
        viewModel.loadHideReadReceipts()
        viewModel.loadOnlineChessUsernames()
    }

    val splashPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            persistUriPermission(context, uri)
            viewModel.setSplashBackgroundUri(uri.toString())
        }
    }
    val desktopPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            persistUriPermission(context, uri)
            viewModel.setDesktopBackgroundUri(uri.toString())
        }
    }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)

        // Lingua spostata qui dalla Home desktop (richiesta esplicita) - stesso dialog del
        // selettore al primo avvio, vedi ui/language/LanguagePicker.kt.
        val currentLanguage = AppLanguage.entries.firstOrNull { it.tag == currentAppLanguageTag() }
        OutlinedButton(onClick = { showLanguageDialog = true }, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Text(
                stringResource(R.string.language_tile_label) + ": " +
                    (currentLanguage?.let { "${it.flag}  " + stringResource(it.labelRes) } ?: ""),
            )
        }

        OutlinedButton(onClick = onChangeClub, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.settings_change_club))
        }

        identifiedPlayerName?.let {
            Text(
                text = stringResource(R.string.settings_identity_as, it),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
        OutlinedButton(onClick = onOpenProfilePhoto, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.settings_my_photo))
        }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.settings_logout))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.settings_notifications), style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = notificationsEnabled,
                onCheckedChange = { viewModel.setNotificationsEnabled(it, club) },
            )
        }

        // "Usa grafica": icone illustrate a colori nella Home a icone al posto di quelle
        // vettoriali (vedi GRAPHIC_ICONS in ui/home/HomeScreen.kt).
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.settings_use_graphic_icons), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(
                checked = useGraphicIcons,
                onCheckedChange = { viewModel.setUseGraphicIcons(it) },
            )
        }
        Text(
            stringResource(R.string.settings_use_graphic_icons_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Voce del commento alle partite analizzate (maschile/femminile, espressività…).
        org.chessora.app.ui.analysis.VoiceSettingsCard(modifier = Modifier.padding(top = 20.dp))

        if (identifiedPlayerName != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_hide_read_receipts), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = hideReadReceipts,
                    onCheckedChange = { viewModel.setHideReadReceipts(it) },
                )
            }
            Text(
                stringResource(R.string.settings_hide_read_receipts_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onOpenVideoChannelSettings, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Text(stringResource(R.string.video_settings_title))
            }

            var lichessInput by remember(lichessUsername) { mutableStateOf(lichessUsername ?: "") }
            Text(
                stringResource(R.string.settings_lichess_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                stringResource(R.string.settings_lichess_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
            OutlinedTextField(
                value = lichessInput,
                onValueChange = { lichessInput = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.settings_lichess_placeholder)) },
                singleLine = true,
            )
            // Salva attivo solo se l'username è nuovo o diverso da quello salvato.
            OutlinedButton(
                onClick = { viewModel.setLichessUsername(lichessInput) },
                enabled = lichessInput.trim() != (lichessUsername ?: "").trim(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.settings_lichess_save))
            }

            var chessComInput by remember(chessComUsername) { mutableStateOf(chessComUsername ?: "") }
            Text(
                stringResource(R.string.settings_chesscom_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                stringResource(R.string.settings_chesscom_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
            OutlinedTextField(
                value = chessComInput,
                onValueChange = { chessComInput = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.settings_chesscom_placeholder)) },
                singleLine = true,
            )
            OutlinedButton(
                onClick = { viewModel.setChessComUsername(chessComInput) },
                enabled = chessComInput.trim() != (chessComUsername ?: "").trim(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.settings_lichess_save))
            }
        }

        Text(
            stringResource(R.string.settings_display_mode),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 28.dp),
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DisplayModeOption(
                label = stringResource(R.string.settings_display_mode_classic),
                selected = displayMode == ClubPreferences.DISPLAY_MODE_CLASSIC,
                onClick = { viewModel.setDisplayMode(ClubPreferences.DISPLAY_MODE_CLASSIC) },
                modifier = Modifier.weight(1f),
            )
            DisplayModeOption(
                label = stringResource(R.string.settings_display_mode_desktop),
                selected = displayMode == ClubPreferences.DISPLAY_MODE_DESKTOP,
                onClick = { viewModel.setDisplayMode(ClubPreferences.DISPLAY_MODE_DESKTOP) },
                modifier = Modifier.weight(1f),
            )
        }
        if (displayMode == ClubPreferences.DISPLAY_MODE_DESKTOP) {
            OutlinedButton(onClick = onOpenIconSettings, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(stringResource(R.string.settings_icon_settings_button))
            }
        }

        BackgroundImagePicker(
            title = stringResource(R.string.settings_splash_background),
            uri = splashBackgroundUri,
            onPick = { splashPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemove = { viewModel.setSplashBackgroundUri(null) },
        )
        BackgroundImagePicker(
            title = stringResource(R.string.settings_desktop_background),
            uri = desktopBackgroundUri,
            onPick = { desktopPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemove = { viewModel.setDesktopBackgroundUri(null) },
        )

        TextButton(
            onClick = { showResetConfirmation = true },
            modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        ) {
            Text(stringResource(R.string.settings_reset_button), color = MaterialTheme.colorScheme.error)
        }
        // Obbligatorio per il Play Store (app con creazione di account): cancella account e
        // dati sul server, poi azzera la sessione locale come "Reimposta impostazioni".
        TextButton(
            onClick = { showDeleteAccountConfirmation = true },
            enabled = !deletingAccount,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.settings_delete_account_button), color = MaterialTheme.colorScheme.error)
        }

        Text(
            "${stringResource(R.string.settings_about)}: Chessora ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
        // Attribuzione richiesta dalla licenza CC BY-SA 3.0 del set di pezzi
        // "cburnett" (Colin M.L. Burnett, Wikimedia Commons) usato nella scacchiera di
        // Scacchi Online - vedi ui/chessboard/ChessBoardView.kt.
        Text(
            stringResource(R.string.settings_piece_set_credit),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            onSelect = { tag -> setAppLanguage(tag); showLanguageDialog = false },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showResetConfirmation) {
        AlertDialog(
            onDismissRequest = { showResetConfirmation = false },
            title = { Text(stringResource(R.string.settings_reset_title)) },
            text = { Text(stringResource(R.string.settings_reset_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirmation = false
                    onResetSettings()
                }) { Text(stringResource(R.string.settings_reset_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmation = false }) { Text(stringResource(R.string.settings_reset_cancel)) }
            },
        )
    }

    if (showDeleteAccountConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirmation = false },
            title = { Text(stringResource(R.string.settings_delete_account_title)) },
            text = { Text(stringResource(R.string.settings_delete_account_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAccountConfirmation = false
                    viewModel.deleteAccount(onDeleted = onAccountDeleted)
                }) { Text(stringResource(R.string.settings_delete_account_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountConfirmation = false }) { Text(stringResource(R.string.settings_reset_cancel)) }
            },
        )
    }

    deleteAccountError?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.clearDeleteAccountError() },
            title = { Text(stringResource(R.string.settings_delete_account_title)) },
            text = { Text(message.ifBlank { stringResource(R.string.settings_delete_account_failed) }) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearDeleteAccountError() }) { Text("OK") }
            },
        )
    }
}

@Composable
private fun DisplayModeOption(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(label) }
    }
}

@Composable
private fun BackgroundImagePicker(title: String, uri: String?, onPick: () -> Unit, onRemove: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (uri != null) {
            Image(
                painter = rememberAsyncImagePainter(uri),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(100.dp).padding(top = 8.dp).clip(RoundedCornerShape(8.dp)),
            )
        }
        Row(modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton(onClick = onPick) { Text(stringResource(R.string.settings_choose_image)) }
            if (uri != null) {
                TextButton(onClick = onRemove, modifier = Modifier.padding(start = 8.dp)) {
                    Text(stringResource(R.string.settings_remove_image))
                }
            }
        }
    }
}

/** Le URI del Photo Picker di sistema (Android 11+ con modulo aggiornato, o 13+) non
 * supportano permessi persistenti - il picker garantisce già da sé un accesso di lunga
 * durata, e chiamare questo metodo su una di quelle URI lancia SecurityException. La
 * chiamata resta comunque utile per le URI del picker legacy (pre-Photo-Picker), quindi
 * si tenta e si ignora silenziosamente il fallimento invece di rimuoverla del tutto. */
private fun persistUriPermission(context: Context, uri: Uri) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (e: SecurityException) {
        // Atteso per le URI del Photo Picker moderno - vedi commento sopra.
    }
}
