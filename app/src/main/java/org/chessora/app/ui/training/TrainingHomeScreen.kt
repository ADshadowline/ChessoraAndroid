package org.chessora.app.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.chessora.app.training.AnalyzedGame
import org.chessora.app.training.LichessPuzzles
import org.chessora.app.training.PHASE_LABELS
import org.chessora.app.training.combinations
import org.chessora.app.training.level
import org.chessora.app.training.TrainingSettings
import org.chessora.app.training.TrainingStore
import org.chessora.app.ui.analysis.MoveJudgement

/** Tema Lichess consigliato in base alla fase in cui il socio sbaglia di più. */
private val PHASE_THEME = mapOf("OPENING" to "opening", "MIDDLEGAME" to "middlegame", "ENDGAME" to "endgame")

@Composable
fun TrainingHomeScreen(
    onOpenQuiz: () -> Unit,
    onOpenPuzzle: (String) -> Unit,
    onOpenOpenings: () -> Unit,
    onOpenEngine: () -> Unit,
    onOpenLichessGame: (String) -> Unit,
) {
    val context = LocalContext.current
    val data by TrainingStore.data.collectAsState()
    LaunchedEffect(Unit) {
        TrainingStore.load(context)
        // Dopo una reinstallazione o da un altro telefono i dati tornano dal profilo Chessora.
        (context.applicationContext as? org.chessora.app.ChessoraApplication)?.let { org.chessora.app.training.TrainingSync.sync(it) }
    }
    val settings = TrainingSettings.load(context)
    val d = data

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Allenamento", style = MaterialTheme.typography.titleLarge)

        val games = d?.games.orEmpty().sortedByDescending { it.playedAt }
        val due = d?.dueExercises().orEmpty()
        // Solo le combinazioni: le semplici prese di pezzi in presa non contano come esercizi.
        val exercises = androidx.compose.runtime.remember(d?.exercises) { d?.exercises.orEmpty().combinations() }

        if (!settings.enabled && games.isEmpty()) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Fai lavorare il motore per te", fontWeight = FontWeight.Bold)
                    Text("Attiva l'analisi automatica: Stockfish esaminerà le tue partite (di notte, o quando vuoi tu) e preparerà esercizi sui tuoi errori.")
                    Button(onClick = onOpenEngine) { Text("Motore e analisi") }
                }
            }
        }

        // ----------------------------------------------------------- riepilogo
        if (games.isNotEmpty()) {
            val recent = games.take(20)
            val accuracy = recent.mapNotNull { it.accuracy }.takeIf { it.isNotEmpty() }?.average()
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Precisione media", style = MaterialTheme.typography.labelMedium)
                            Text(accuracy?.let { "%.1f%%".format(it).replace('.', ',') } ?: "—", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("ultime ${recent.size} partite", style = MaterialTheme.typography.labelSmall)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Errori per partita", style = MaterialTheme.typography.labelMedium)
                            val perGame = recent.map { (it.counts[MoveJudgement.MISTAKE.name] ?: 0) + (it.counts[MoveJudgement.BLUNDER.name] ?: 0) + (it.counts[MoveJudgement.MISS.name] ?: 0) }.average()
                            Text("%.1f".format(perGame).replace('.', ','), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("errori, sviste e occasioni perse", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    val byPhase = exercises.groupingBy { it.phase }.eachCount()
                    if (byPhase.isNotEmpty()) {
                        Text(
                            "Dove sbagli: " + PHASE_LABELS.entries.joinToString(" · ") { (k, label) -> "$label ${byPhase[k] ?: 0}" },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        val byLevel = exercises.groupingBy { it.level() }.eachCount()
                        Text(
                            "Combinazioni: " + org.chessora.app.training.ExerciseLevel.entries.joinToString(" · ") { "${it.label} ${byLevel[it] ?: 0}" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if ((d?.puzzlesSolved ?: 0) + (d?.puzzlesFailed ?: 0) > 0) {
                        Text("Puzzle Lichess: ${d?.puzzlesSolved} risolti, ${d?.puzzlesFailed} sbagliati", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // ----------------------------------------------------------- azioni
        Card(Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text("Trova la mossa migliore", fontWeight = FontWeight.Bold) },
                supportingContent = {
                    Text(
                        when {
                            due.isNotEmpty() -> "${due.size} esercizi dalle tue partite da ripassare oggi"
                            exercises.isNotEmpty() -> "Tutto ripassato! ${exercises.size} esercizi in archivio"
                            else -> "Gli esercizi nascono dagli errori trovati dal motore"
                        },
                    )
                },
                leadingContent = { Icon(Icons.Default.Lightbulb, contentDescription = null) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenQuiz),
            )
        }
        Card(Modifier.fillMaxWidth()) {
            Column {
                ListItem(
                    headlineContent = { Text("Puzzle del giorno", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Da Lichess, uguale per tutti") },
                    leadingContent = { Icon(Icons.Default.Today, contentDescription = null) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                    modifier = Modifier.clickable { onOpenPuzzle("daily") },
                )
                val weakest = exercises.groupingBy { it.phase }.eachCount().maxByOrNull { it.value }?.key
                val suggested = weakest?.let { PHASE_THEME[it] }
                ListItem(
                    headlineContent = { Text(if (suggested != null) "Puzzle consigliati: ${LichessPuzzles.themeLabel(suggested)}" else "Puzzle per tema", fontWeight = FontWeight.Bold) },
                    supportingContent = {
                        Text(if (suggested != null) "È la fase in cui sbagli più spesso nelle tue partite" else "Forchette, inchiodature, matti, finali…")
                    },
                    leadingContent = { Icon(Icons.Default.Extension, contentDescription = null) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                    modifier = Modifier.clickable { onOpenPuzzle(suggested ?: "mix") },
                )
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column {
                ListItem(
                    headlineContent = { Text("Le mie aperture", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Il tuo repertorio reale e le mosse abituali da correggere") },
                    leadingContent = { Icon(Icons.Default.AccountTree, contentDescription = null) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = onOpenOpenings),
                )
                ListItem(
                    headlineContent = { Text("Motore e analisi", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text(if (settings.enabled) "Analisi automatica attiva · ${settings.schedule.label.lowercase()}" else "Analisi automatica spenta") },
                    leadingContent = { Icon(Icons.Default.Memory, contentDescription = null) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = onOpenEngine),
                )
            }
        }

        // ----------------------------------------------------------- partite analizzate
        if (games.isNotEmpty()) {
            Text("Partite analizzate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            games.take(15).forEach { g -> AnalyzedGameRow(g, onOpenLichessGame) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private val rowDate = SimpleDateFormat("d MMM", Locale.ITALIAN)

@Composable
private fun AnalyzedGameRow(g: AnalyzedGame, onOpenLichessGame: (String) -> Unit) {
    val clickable = g.source == "lichess"
    val resultLabel = when (g.result) { "win" -> "1"; "loss" -> "0"; "draw" -> "½"; else -> "–" }
    val source = when (g.source) { "lichess" -> "Lichess"; "chesscom" -> "Chess.com"; else -> "Dal vivo" }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .then(if (clickable) Modifier.clickable { onOpenLichessGame(g.sourceId) } else Modifier)
            .padding(vertical = 6.dp),
    ) {
        Text(resultLabel, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
        Column(Modifier.weight(1f)) {
            Text("${if (g.myColor == "white") "♔" else "♚"} ${g.opponent}", fontWeight = FontWeight.Medium)
            Text(
                listOfNotNull(source, g.speed.replaceFirstChar { it.uppercase() }.takeIf { g.source != "otb" }, rowDate.format(Date(g.playedAt))).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(g.accuracy?.let { "${it.toInt()}%" } ?: "—", fontWeight = FontWeight.Bold)
            val bad = listOf(MoveJudgement.BLUNDER, MoveJudgement.MISTAKE, MoveJudgement.INACCURACY)
                .joinToString(" ") { j -> "${g.counts[j.name] ?: 0}${j.symbol}" }
            Text(bad, style = MaterialTheme.typography.labelSmall)
        }
    }
}
