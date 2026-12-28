package org.chessora.app.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import org.chessora.app.engine.EngineNetworks
import org.chessora.app.training.AnalysisDepth
import org.chessora.app.training.AnalysisSchedule
import org.chessora.app.training.AnalysisWorker
import org.chessora.app.training.TimeSlot
import org.chessora.app.training.TrainingScheduler
import org.chessora.app.training.TrainingSettings
import org.chessora.app.training.TrainingStore
import org.chessora.app.training.combinations

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineSettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var s by remember { mutableStateOf(TrainingSettings.load(context)) }
    val data by TrainingStore.data.collectAsState()
    val nowWork by remember { WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(AnalysisWorker.NOW_NAME) }
        .collectAsState(initial = emptyList())
    val periodicWork by remember { WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(AnalysisWorker.PERIODIC_NAME) }
        .collectAsState(initial = emptyList())
    val running = (nowWork + periodicWork).any { it.state == WorkInfo.State.RUNNING }
    val nowQueued = nowWork.any { it.state == WorkInfo.State.ENQUEUED }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { TrainingStore.load(context) }
    // Partite in coda: si rilegge a ogni aggiornamento dell'archivio (dopo ogni partita).
    var queued by remember { mutableStateOf(0) }
    LaunchedEffect(data, running) { queued = org.chessora.app.training.TrainingQueue.load(context).games.size }

    fun update(next: TrainingSettings) {
        s = next
        TrainingSettings.save(context, next)
        TrainingScheduler.apply(context, next)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Motore e analisi", style = MaterialTheme.typography.titleLarge)
        Text(
            "Stockfish analizza da solo le tue partite (Lichess, Chess.com e quelle dal vivo con il colore indicato) e trasforma i tuoi errori in esercizi.",
            style = MaterialTheme.typography.bodySmall,
        )

        // ----------------------------------------------------------------- stato
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val d = data
                Text("Stato", fontWeight = FontWeight.Bold)
                Text("Partite analizzate: ${d?.games?.size ?: 0}" + (if (queued > 0) " · in coda: $queued" else ""))
                Text("Esercizi (combinazioni): ${d?.exercises?.combinations()?.size ?: 0} (da ripassare oggi: ${d?.dueExercises()?.size ?: 0})")
                d?.lastRunAt?.let {
                    Text(
                        "Ultima analisi: ${SimpleDateFormat("d MMM HH:mm", Locale.ITALIAN).format(Date(it))}" + (d.lastRunMessage?.let { m -> " · $m" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!EngineNetworks.isReady(context)) {
                    Text(
                        "Al primo avvio verrà scaricata la rete neurale di Stockfish (circa ${EngineNetworks.TOTAL_SIZE_MB} MB).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (running) {
                    Text("Analisi in corso…", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else if (nowQueued) {
                    Text("Analisi in attesa della connessione…", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (running || nowQueued) {
                        OutlinedButton(onClick = { TrainingScheduler.cancelNow(context) }) { Text("Ferma") }
                    } else {
                        Button(onClick = { TrainingScheduler.runNow(context) }) { Text("Analizza ora") }
                    }
                    TextButton(onClick = { confirmClear = true }) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Azzera")
                    }
                }
                Text(
                    "\"Analizza ora\" lavora subito, a prescindere da fascia oraria e carica, e continua finché la coda non è vuota o finché premi \"Ferma\".",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        // ----------------------------------------------------------------- automatica
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Analisi automatica in background", fontWeight = FontWeight.Bold)
                Text("Analizza le partite nuove senza che tu debba aprire l'app.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = s.enabled, onCheckedChange = { update(s.copy(enabled = it)) })
        }

        if (s.enabled) {
            Label("Quando può lavorare")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AnalysisSchedule.entries.forEach { sc ->
                    FilterChip(s.schedule == sc, { update(s.copy(schedule = sc)) }, { Text(sc.label) })
                }
            }
            Text(s.schedule.description, style = MaterialTheme.typography.bodySmall)
            if (s.schedule == AnalysisSchedule.CUSTOM) {
                s.slots.forEachIndexed { i, slot ->
                    SlotEditor(
                        slot = slot,
                        onChange = { ns -> update(s.copy(slots = s.slots.toMutableList().also { it[i] = ns })) },
                        onRemove = if (s.slots.size > 1) ({ update(s.copy(slots = s.slots.filterIndexed { j, _ -> j != i })) }) else null,
                    )
                }
                if (s.slots.size < 3) {
                    TextButton(onClick = { update(s.copy(slots = s.slots + TimeSlot(12, 14))) }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Aggiungi fascia")
                    }
                }
            }

            Label("Condizioni")
            CheckRow("Solo con il telefono in carica", s.requireCharging) { update(s.copy(requireCharging = it)) }
            CheckRow("Solo con Wi-Fi", s.wifiOnly) { update(s.copy(wifiOnly = it)) }
            Text("In ogni caso il motore non parte con la batteria scarica.", style = MaterialTheme.typography.labelSmall)

            CheckRow("Avvisami con una notifica quando ci sono esercizi nuovi", s.notify) { update(s.copy(notify = it)) }
        }

        HorizontalDivider()
        Label("Profondità dell'analisi")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AnalysisDepth.entries.forEach { d ->
                FilterChip(s.depth == d, { update(s.copy(depth = d)) }, { Text("${d.label} (${d.depth})") })
            }
        }
        Text(s.depth.description, style = MaterialTheme.typography.bodySmall)

        Label("Quali partite")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TrainingSettings.GAMES_OPTIONS.forEach { n ->
                FilterChip(s.gamesPerSource == n, { update(s.copy(gamesPerSource = n)) }, { Text(if (n == 0) "Tutte" else "Ultime $n") })
            }
        }
        Text(
            if (s.gamesPerSource == 0) "Tutto l'archivio, dalle più recenti alle più vecchie: le partite in attesa restano in coda e vengono analizzate un po' alla volta. Le nuove partite passano sempre davanti."
            else "Solo le ultime ${s.gamesPerSource} partite di ciascun sito (e delle partite dal vivo).",
            style = MaterialTheme.typography.bodySmall,
        )
        CheckRow("Bullet", s.includeBullet) { update(s.copy(includeBullet = it)) }
        CheckRow("Blitz", s.includeBlitz) { update(s.copy(includeBlitz = it)) }
        CheckRow("Rapid, classiche e per corrispondenza", s.includeRapid) { update(s.copy(includeRapid = it)) }
        CheckRow("Partite dal vivo (\"Le mie partite\", se è indicato il colore)", s.includeOtb) { update(s.copy(includeOtb = it)) }

        HorizontalDivider()
        org.chessora.app.ui.analysis.VoiceSettingsCard()

        Text(
            "Android decide il momento esatto in cui avviare i lavori in background per risparmiare batteria: le fasce orarie sono rispettate, ma l'analisi può partire con qualche minuto di ritardo. Motore Stockfish 17.1 (software libero, GPL v3).",
            style = MaterialTheme.typography.labelSmall,
        )
        Spacer(Modifier.height(24.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Azzerare l'allenamento?") },
            text = { Text("Verranno cancellate le analisi, gli esercizi e i progressi, su questo telefono e sul tuo profilo Chessora. Le partite restano dove sono.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        TrainingStore.clear(context)
                        org.chessora.app.training.TrainingQueue.clear(context)
                        (context.applicationContext as? org.chessora.app.ChessoraApplication)?.let {
                            org.chessora.app.training.TrainingSync.deleteRemote(it)
                        }
                    }
                }) { Text("Azzera") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SlotEditor(slot: TimeSlot, onChange: (TimeSlot) -> Unit, onRemove: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Dalle", modifier = Modifier.width(48.dp))
        HourStepper(slot.startHour) { onChange(slot.copy(startHour = it)) }
        Text("alle", modifier = Modifier.padding(horizontal = 6.dp))
        HourStepper(slot.endHour) { onChange(slot.copy(endHour = it)) }
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, contentDescription = "Rimuovi fascia") }
    }
}

@Composable
private fun HourStepper(hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange((hour + 23) % 24) }) { Icon(Icons.Default.Remove, contentDescription = "Meno") }
        Text("%02d:00".format(hour), fontWeight = FontWeight.Bold)
        IconButton(onClick = { onChange((hour + 1) % 24) }) { Icon(Icons.Default.Add, contentDescription = "Più") }
    }
}
