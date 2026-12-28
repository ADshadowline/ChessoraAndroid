package org.chessora.app.ui.mygames

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.chessora.app.scoresheet.ScoresheetPgn
import org.chessora.app.ui.chessboard.ChessBoardView
import org.chessora.app.ui.common.chessoraViewModel
import org.chessora.app.ui.messaging.compressChatImage

/**
 * "Importa da fotografia" dell'archivio partite: foto del formulario (una o più pagine), lettura sul server,
 * verifica delle mosse con chesslib e revisione dei punti dubbi. "Continua" apre il modulo di inserimento
 * già compilato (vedi [ScoresheetDraft]).
 */
@Composable
fun ScoresheetImportScreen(onContinue: () -> Unit) {
    val vm = chessoraViewModel { app -> ScoresheetImportViewModel(app.repository, app.clubPreferences) }
    val step by vm.step.collectAsState()
    val notice by vm.notice.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(notice) {
        notice?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); vm.clearNotice() }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
        when (val s = step) {
            ImportStep.Pages -> PagesStep(vm)
            is ImportStep.Working -> Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Text(s.message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 20.dp))
            }
            is ImportStep.Failed -> {
                Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = { vm.read() }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Riprova") }
                OutlinedButton(onClick = { vm.backToPages() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Cambia le foto") }
            }
            is ImportStep.Review -> ReviewStep(vm, s.version, onContinue)
        }
    }
}

@Composable
private fun PagesStep(vm: ScoresheetImportViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pages by vm.pages.collectAsState()
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var preparing by remember { mutableStateOf(false) }

    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            preparing = true
            for (uri in uris) {
                val jpeg = withContext(Dispatchers.IO) { compressChatImage(context, uri, maxSide = 2576, quality = 88) }
                if (jpeg != null) vm.addPage(jpeg) else Toast.makeText(context, "Immagine non leggibile.", Toast.LENGTH_LONG).show()
            }
            preparing = false
        }
    }

    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(ScoresheetImportViewModel.MAX_PAGES),
    ) { uris -> addUris(uris.take(ScoresheetImportViewModel.MAX_PAGES - pages.size)) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri
        if (saved && uri != null) addUris(listOf(uri))
    }

    Text("Importa da fotografia", style = MaterialTheme.typography.titleLarge)
    Text(
        "Fotografa il formulario dall'alto, con buona luce e tutto il foglio nell'inquadratura. Se la partita " +
            "continua sul retro o su un altro foglio, aggiungi le pagine in ordine (al massimo ${ScoresheetImportViewModel.MAX_PAGES}).",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 8.dp),
    )

    if (pages.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
            pages.forEachIndexed { index, jpeg ->
                val bitmap = remember(jpeg) {
                    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap()
                }
                Box {
                    if (bitmap != null) {
                        Image(bitmap, contentDescription = "Pagina ${index + 1}", contentScale = ContentScale.Crop, modifier = Modifier.size(width = 76.dp, height = 104.dp))
                    }
                    FilledIconButton(
                        onClick = { vm.removePage(index) },
                        modifier = Modifier.align(Alignment.TopEnd).size(26.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) { Icon(Icons.Default.Close, contentDescription = "Togli la pagina ${index + 1}", modifier = Modifier.size(16.dp)) }
                }
            }
        }
    }

    val canAdd = pages.size < ScoresheetImportViewModel.MAX_PAGES && !preparing
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        OutlinedButton(
            onClick = {
                val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                val file = File(dir, "formulario_${System.currentTimeMillis()}.jpg")
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                cameraUri = uri
                camera.launch(uri)
            },
            enabled = canAdd,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.PhotoCamera, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Scatta")
        }
        OutlinedButton(
            onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = canAdd,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Galleria")
        }
    }
    if (preparing) CircularProgressIndicator(Modifier.padding(top = 12.dp).size(24.dp), strokeWidth = 2.dp)

    Button(
        onClick = { vm.read() },
        enabled = pages.isNotEmpty() && !preparing,
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
    ) { Text("Leggi il formulario") }
    Text(
        "Le foto sono inviate al server Chessora e lette da un servizio di intelligenza artificiale; poi l'app " +
            "controlla che ogni mossa sia legale. Le foto non vengono conservate.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewStep(vm: ScoresheetImportViewModel, version: Int, onContinue: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sheet = vm.sheet ?: return
    val game = vm.game ?: return
    val notation = vm.notation
    val stuck = vm.stuck
    var editing by remember(version) { mutableStateOf<Int?>(null) }
    var keepComments by remember { mutableStateOf(false) }

    Text("Partita letta", style = MaterialTheme.typography.titleLarge)
    val players = listOf(sheet.whitePlayer, sheet.blackPlayer).map { it.ifBlank { "?" } }
    Text("${players[0]} – ${players[1]}  ${ScoresheetPgn.result(sheet, game)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
    listOf(sheet.event, sheet.site, sheet.date, sheet.round.takeIf { it.isNotBlank() }?.let { "turno $it" }.orEmpty())
        .filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
    Text(
        "Notazione ${notation.name} · ${game.plies.size} semimosse legali",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp),
    )

    if (stuck != null) StuckCard(vm, stuck)

    val toCheck = game.plies.withIndex().filter { it.value.needsReview }
    Text("Mosse", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
    Text(
        if (toCheck.isEmpty()) "Tocca una mossa per correggerla." else "In arancione le mosse da controllare sul foglio: toccale per correggerle.",
        style = MaterialTheme.typography.bodySmall,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        game.plies.forEachIndexed { i, ply ->
            val label = (if (i % 2 == 0) "${i / 2 + 1}. " else "") + notation.localize(ply.san)
            SuggestionChip(
                onClick = { editing = i },
                label = { Text(label) },
                colors = if (ply.needsReview) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                else SuggestionChipDefaults.suggestionChipColors(),
            )
        }
    }

    if (toCheck.isNotEmpty()) {
        Text("Da controllare (${toCheck.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        toCheck.forEach { (i, ply) ->
            val others = ply.others.map(notation::localize)
            val note = if (ply.read.isEmpty()) "casella illeggibile, mossa dedotta" else "letto \"${ply.read}\""
            Text(
                "${ScoresheetPgn.moveLabel(i)} ${notation.localize(ply.san)}: $note" +
                    if (others.isEmpty()) "" else "; possibile anche ${others.joinToString(", ")}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            androidx.compose.material3.Checkbox(checked = keepComments, onCheckedChange = { keepComments = it })
            Text("Lascia queste note come commenti nel PGN", style = MaterialTheme.typography.bodyMedium)
        }
    }

    Button(
        onClick = {
            scope.launch {
                ScoresheetDraft.pending = vm.buildImportForMe(keepComments) ?: return@launch
                onContinue()
            }
        },
        enabled = game.plies.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
    ) {
        Text(if (stuck == null) "Continua: dati della partita" else "Salva le prime ${game.plies.size} semimosse")
    }
    OutlinedButton(onClick = { vm.backToPages() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Rifai la lettura") }

    editing?.let { index ->
        CorrectionDialog(
            title = "Mossa ${ScoresheetPgn.moveLabel(index)}",
            read = game.plies.getOrNull(index)?.read.orEmpty(),
            current = game.plies.getOrNull(index)?.let { notation.localize(it.san) }.orEmpty(),
            alternatives = game.plies.getOrNull(index)?.others.orEmpty().map(notation::localize),
            legal = remember(index, version) { vm.legalMovesAt(index) },
            onApply = { text -> editing = null; vm.correct(index, text) },
            onDismiss = { editing = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StuckCard(vm: ScoresheetImportViewModel, stuck: StuckPly) {
    var showAll by remember(stuck) { mutableStateOf(false) }
    var typed by remember(stuck) { mutableStateOf("") }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "Nessuna mossa legale corrisponde a ${ScoresheetPgn.moveLabel(stuck.index)} " +
                    (if (stuck.reading.isEmpty()) "(casella illeggibile)" else "\"${stuck.reading}\"") + ".",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "Guarda il foglio e scegli la mossa giusta. Se l'errore è in una mossa precedente, toccala nell'elenco qui sotto.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            ChessBoardView(fen = stuck.fen, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (if (showAll) stuck.all else stuck.suggestions).forEach { move ->
                    AssistChip(onClick = { vm.correct(stuck.index, move) }, label = { Text(move) })
                }
            }
            if (!showAll && stuck.all.size > stuck.suggestions.size) {
                TextButton(onClick = { showAll = true }) { Text("Mostra tutte le ${stuck.all.size} mosse legali") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                OutlinedTextField(
                    value = typed, onValueChange = { typed = it }, singleLine = true,
                    label = { Text("Oppure scrivila") }, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.correct(stuck.index, typed) }, enabled = typed.isNotBlank()) { Text("Applica") }
            }
            TextButton(onClick = { vm.correct(stuck.index, null) }) { Text("Illeggibile: deducila dalle mosse seguenti") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CorrectionDialog(
    title: String,
    read: String,
    current: String,
    alternatives: List<String>,
    legal: List<String>,
    onApply: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (read.isEmpty()) "Casella illeggibile sul foglio." else "Sul foglio: \"$read\" · accettata: $current", style = MaterialTheme.typography.bodyMedium)
                if (alternatives.isNotEmpty()) {
                    Text("Possibili anche", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        alternatives.forEach { AssistChip(onClick = { onApply(it) }, label = { Text(it) }) }
                    }
                }
                OutlinedTextField(
                    value = typed, onValueChange = { typed = it }, singleLine = true,
                    label = { Text("Mossa scritta sul foglio") },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
                if (legal.isNotEmpty()) {
                    Text("Mosse legali", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        legal.forEach { AssistChip(onClick = { onApply(it) }, label = { Text(it) }) }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onApply(typed) }, enabled = typed.isNotBlank()) { Text("Applica") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(null) }) { Text("Illeggibile") }
                TextButton(onClick = onDismiss) { Text("Annulla") }
            }
        },
    )
}
