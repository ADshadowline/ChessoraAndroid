package org.chessora.app.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.chessora.app.ChessoraApplication
import org.chessora.app.training.OpeningIssue
import org.chessora.app.training.OpeningsAnalysis
import org.chessora.app.training.OpeningsReport
import org.chessora.app.training.RepertoireLine
import org.chessora.app.training.TrainingStore
import org.chessora.app.ui.common.chessoraViewModel

class OpeningsViewModel(private val app: ChessoraApplication) : ViewModel() {
    private val _report = MutableStateFlow<OpeningsReport?>(null)
    val report: StateFlow<OpeningsReport?> = _report

    init {
        viewModelScope.launch {
            TrainingStore.load(app)
            TrainingStore.data.filterNotNull().collect { d ->
                _report.value = withContext(Dispatchers.Default) { OpeningsAnalysis.build(d.games) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningsScreen(onOpenEngine: () -> Unit) {
    val vm = chessoraViewModel { app -> OpeningsViewModel(app) }
    val report by vm.report.collectAsState()
    var black by rememberSaveable { mutableStateOf(false) }
    var drill by remember { mutableStateOf<OpeningIssue?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Le mie aperture", style = MaterialTheme.typography.titleLarge)
        val r = report
        if (r == null) {
            CircularProgressIndicator()
            return@Column
        }
        if (r.gamesUsed == 0) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ancora nessuna partita analizzata", fontWeight = FontWeight.Bold)
                    Text("Il repertorio si costruisce dalle partite analizzate dal motore. Attiva l'analisi automatica o premi \"Analizza ora\".")
                    Button(onClick = onOpenEngine) { Text("Motore e analisi") }
                }
            }
            return@Column
        }
        val current = drill
        if (current != null) {
            OpeningDrill(current, onClose = { drill = null })
            return@Column
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(!black, { black = false }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Con il Bianco") }
            SegmentedButton(black, { black = true }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Con il Nero") }
        }
        val color = if (black) "black" else "white"
        val issues = r.issues.filter { it.color == color }
        val lines = r.lines.filter { it.color == color }
        Text(
            "Basato su ${r.gamesUsed} partite analizzate (${lines.sumOf { it.games }} con il ${if (black) "Nero" else "Bianco"}).",
            style = MaterialTheme.typography.bodySmall,
        )

        Text("Dove correggerti", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (issues.isEmpty()) {
            Text("Nessuna mossa abituale da correggere: nelle prime mosse giochi in linea con il motore. 👍", style = MaterialTheme.typography.bodyMedium)
        }
        issues.forEach { issue -> IssueCard(issue, onTrain = { drill = issue }) }

        Text("Il tuo repertorio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        lines.take(15).forEach { RepertoireRow(it) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun IssueCard(issue: OpeningIssue, onTrain: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(issue.line.ifBlank { "Posizione iniziale" }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            val u = issue.usual
            Text(
                "Giochi di solito ${moveNumberLabel(issue.ply, u.san)} (${u.count} volte su ${issue.occurrences}" +
                    (u.score?.let { ", punteggio ${(it * 100).toInt()}%" } ?: "") +
                    "): perdi in media ${"%.0f".format(u.avgLoss)} punti di probabilità di vittoria.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Il motore consiglia ${issue.bestSan}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            OutlinedButton(onClick = onTrain) { Text("Allenati su questa posizione") }
        }
    }
}

@Composable
private fun RepertoireRow(l: RepertoireLine) {
    val score = if (l.games == 0) 0 else ((l.wins + l.draws * 0.5) * 100 / l.games).toInt()
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(l.line, fontWeight = FontWeight.Medium)
        Text(
            listOfNotNull(
                l.openingName,
                "${l.games} partite",
                "+${l.wins} =${l.draws} -${l.losses} ($score%)",
                l.avgAccuracy?.let { "precisione ${it.toInt()}%" },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Allenatore di aperture: nella posizione in cui di solito sbagli, trova la mossa del motore. */
@Composable
private fun OpeningDrill(issue: OpeningIssue, onClose: () -> Unit) {
    val board = rememberTrainingBoardState(issue.fen, issue.fen)
    var message by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val black = issue.color == "black"

    LaunchedEffect(attempt) {
        if (message?.first == false) {
            board.interactive = false
            delay(900)
            board.reset(issue.fen)
            board.interactive = true
        }
    }

    Text(issue.line.ifBlank { "Posizione iniziale" }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Text("Di solito qui giochi ${issue.usual.san}. Trova la mossa che consiglia il motore.")
    val marker = when (message?.first) {
        true -> board.lastMove?.second?.let { it to CorrectColor }
        false -> board.lastMove?.second?.let { it to WrongColor }
        null -> null
    }
    TrainingBoard(board, flipped = black, marker = marker, onUserMove = { uci ->
        when {
            uci.equals(issue.bestUci, ignoreCase = true) -> {
                message = true to "Esatto: ${issue.bestSan}! Ripeti questa mossa nelle prossime partite."
                board.interactive = false
            }
            issue.usual.uci != null && uci.equals(issue.usual.uci, ignoreCase = true) -> {
                message = false to "È la tua mossa abituale: cerca un'alternativa migliore."
                attempt++
            }
            else -> {
                message = false to "Non è la mossa consigliata, riprova."
                attempt++
            }
        }
    })
    message?.let { (ok, text) ->
        FeedbackCard(if (ok) Color(0xFF43A047) else Color(0xFFE53935), if (ok) "Bravo!" else "Non ancora", text)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (message?.first != true) {
            OutlinedButton(onClick = {
                board.reset(issue.fen)
                board.playUci(issue.bestUci)
                board.interactive = false
                message = true to "La mossa consigliata è ${issue.bestSan}."
            }) { Text("Mostra la mossa") }
        } else {
            OutlinedButton(onClick = {
                board.reset(issue.fen)
                board.interactive = true
                message = null
            }) { Text("Ripeti") }
        }
        Button(onClick = onClose) { Text("Torna all'elenco") }
    }
    Text(
        "Suggerimento: ripassa questa posizione qualche volta prima della prossima partita.",
        style = MaterialTheme.typography.labelSmall,
    )
}
