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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.bhlangonijr.chesslib.Board
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.chessora.app.ChessoraApplication
import org.chessora.app.engine.EngineNetworks
import org.chessora.app.engine.StockfishEngine
import org.chessora.app.training.Exercise
import org.chessora.app.training.GameAnalyzer
import org.chessora.app.training.PHASE_LABELS
import org.chessora.app.training.ExerciseLevel
import org.chessora.app.training.combinations
import org.chessora.app.training.level
import org.chessora.app.training.TrainingStore
import org.chessora.app.ui.analysis.MoveJudgement
import org.chessora.app.ui.analysis.toWhiteEval
import org.chessora.app.ui.analysis.uciLineToText
import org.chessora.app.ui.common.chessoraViewModel

sealed interface QuizPhase {
    data object Solving : QuizPhase
    data object Checking : QuizPhase
    /** [alternative] = mossa diversa da quella del motore ma altrettanto buona (SAN). */
    data class Correct(val alternative: String?) : QuizPhase
    data class Wrong(val message: String) : QuizPhase
    data object Revealed : QuizPhase
}

data class QuizUi(
    val loading: Boolean = true,
    val exercises: List<Exercise> = emptyList(),
    val index: Int = 0,
    val phase: QuizPhase = QuizPhase.Solving,
    val wrongAttempts: Int = 0,
    val firstTryCorrect: Int = 0,
    val finished: Boolean = false,
    /** null = tutte le fasi. */
    val phaseFilter: String? = null,
    /** null = tutte le difficoltà. */
    val levelFilter: ExerciseLevel? = null,
    /** true = nessun esercizio in scadenza: si ripassano comunque i meno consolidati. */
    val reviewMode: Boolean = false,
    /** Ultimo riscontro negativo, resta visibile mentre si riprova. */
    val hint: String? = null,
) {
    val current: Exercise? get() = exercises.getOrNull(index)
}

class QuizViewModel(private val app: ChessoraApplication) : ViewModel() {
    private val engine = StockfishEngine(app)
    private var checkJob: Job? = null
    private val _ui = MutableStateFlow(QuizUi())
    val ui: StateFlow<QuizUi> = _ui

    init { start(null, null) }

    fun start(phaseFilter: String?, levelFilter: ExerciseLevel? = _ui.value.levelFilter) {
        viewModelScope.launch {
            _ui.value = QuizUi(loading = true, phaseFilter = phaseFilter, levelFilter = levelFilter)
            val data = TrainingStore.load(app)
            // Solo le combinazioni (niente semplici prese di pezzi in presa), per difficoltà.
            val pool = data.exercises.combinations()
                .filter { phaseFilter == null || it.phase == phaseFilter }
                .filter { levelFilter == null || it.level() == levelFilter }
            val due = pool.filter { it.dueAt <= System.currentTimeMillis() }.sortedWith(compareBy<Exercise> { it.box }.thenBy { it.dueAt })
            val list = if (due.isNotEmpty()) due.take(SESSION_SIZE) else pool.sortedWith(compareBy<Exercise> { it.box }.thenBy { it.lastSeenAt ?: 0 }).take(SESSION_SIZE)
            _ui.value = QuizUi(loading = false, exercises = list, phaseFilter = phaseFilter, levelFilter = levelFilter, reviewMode = due.isEmpty() && list.isNotEmpty())
        }
    }

    fun onUserMove(uci: String) {
        val e = _ui.value.current ?: return
        if (_ui.value.phase != QuizPhase.Solving) return
        when {
            uci.equals(e.bestUci, ignoreCase = true) -> correct(e, null)
            e.playedUci != null && uci.equals(e.playedUci, ignoreCase = true) ->
                wrong("È la mossa che hai giocato in partita: cerca di meglio!")
            else -> {
                _ui.value = _ui.value.copy(phase = QuizPhase.Checking)
                checkJob = viewModelScope.launch { checkAlternative(e, uci) }
            }
        }
    }

    /** Mossa diversa da quella del motore: si valuta al volo; se perde al massimo 4 punti
     * percentuali rispetto alla migliore vale come risposta giusta. */
    private suspend fun checkAlternative(e: Exercise, uci: String) {
        val pct = runCatching {
            if (!EngineNetworks.isReady(app)) return@runCatching null
            val board = Board().apply { loadFromFen(e.fen) }
            val move = board.legalMoves().firstOrNull { it.toString().equals(uci, ignoreCase = true) } ?: return@runCatching null
            board.doMove(move)
            val after = board.fen
            val moverWhite = e.fen.split(" ").getOrNull(1) != "b"
            if (board.isMated) return@runCatching 100.0
            withTimeoutOrNull(15_000) {
                if (!engine.isRunning) engine.start(threads = 2, hashMb = 32)
                val r = engine.analyse(after, 14, null, 1)
                val white = r.lines.firstOrNull()?.toWhiteEval(after)?.whiteWinPct() ?: return@withTimeoutOrNull null
                if (moverWhite) white else 100 - white
            }
        }.getOrNull()
        val san = GameAnalyzer.sanOf(e.fen, uci) ?: uci
        when {
            pct != null && e.bestPct - pct <= 4 -> correct(e, san)
            pct != null -> wrong("$san non è la mossa migliore (perdi circa ${(e.bestPct - pct).toInt()} punti di probabilità di vittoria).")
            else -> wrong("$san non è la mossa che cerchiamo.")
        }
    }

    private fun correct(e: Exercise, alternative: String?) {
        val firstTry = _ui.value.wrongAttempts == 0
        _ui.value = _ui.value.copy(
            phase = QuizPhase.Correct(alternative),
            hint = null,
            firstTryCorrect = _ui.value.firstTryCorrect + if (firstTry) 1 else 0,
        )
        viewModelScope.launch { TrainingStore.recordExercise(app, e.id, solved = true, firstTry = firstTry) }
    }

    private fun wrong(message: String) {
        _ui.value = _ui.value.copy(phase = QuizPhase.Wrong(message), wrongAttempts = _ui.value.wrongAttempts + 1, hint = message)
    }

    /** Dopo il riscontro "sbagliato": si torna a cercare. */
    fun retry() {
        if (_ui.value.phase is QuizPhase.Wrong) _ui.value = _ui.value.copy(phase = QuizPhase.Solving)
    }

    fun reveal() {
        val e = _ui.value.current ?: return
        checkJob?.cancel()
        _ui.value = _ui.value.copy(phase = QuizPhase.Revealed, hint = null)
        viewModelScope.launch { TrainingStore.recordExercise(app, e.id, solved = false, firstTry = false) }
    }

    fun next() {
        val s = _ui.value
        val nextIndex = s.index + 1
        _ui.value = if (nextIndex >= s.exercises.size) s.copy(finished = true)
        else s.copy(index = nextIndex, phase = QuizPhase.Solving, wrongAttempts = 0, hint = null)
    }

    override fun onCleared() {
        checkJob?.cancel()
        engine.close()
    }

    companion object { const val SESSION_SIZE = 10 }
}

private val dateFormat = SimpleDateFormat("d MMM yyyy", Locale.ITALIAN)

fun moveNumberLabel(ply: Int, san: String): String {
    val n = (ply + 1) / 2
    return if (ply % 2 == 1) "$n. $san" else "$n... $san"
}

@Composable
fun QuizScreen(onBack: () -> Unit) {
    val vm = chessoraViewModel { app -> QuizViewModel(app) }
    val ui by vm.ui.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Trova la mossa migliore", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(ui.phaseFilter == null, { vm.start(null) }, { Text("Tutti") })
            PHASE_LABELS.forEach { (key, label) ->
                FilterChip(ui.phaseFilter == key, { vm.start(key) }, { Text(label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(ui.levelFilter == null, { vm.start(ui.phaseFilter, null) }, { Text("Ogni livello") })
            ExerciseLevel.entries.forEach { l ->
                FilterChip(ui.levelFilter == l, { vm.start(ui.phaseFilter, l) }, { Text(l.label) })
            }
        }
        ui.levelFilter?.let {
            Text("${it.label}: combinazioni adatte a ${it.who}.", style = MaterialTheme.typography.bodySmall)
        }
        val e = ui.current
        when {
            ui.loading -> Box { CircularProgressIndicator() }
            ui.exercises.isEmpty() -> EmptyQuiz(onBack)
            ui.finished -> {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Sessione completata 🎉", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Risolti al primo tentativo: ${ui.firstTryCorrect} su ${ui.exercises.size}.")
                        Text(
                            "Gli esercizi risolti tornano tra qualche giorno, quelli sbagliati già domani: così le posizioni difficili si fissano nella memoria.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.start(ui.phaseFilter) }) { Text("Altri esercizi") }
                            OutlinedButton(onClick = onBack) { Text("Chiudi") }
                        }
                    }
                }
            }
            e != null -> ExerciseView(vm, ui, e)
        }
    }
}

@Composable
private fun Box(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) { content() }
}

@Composable
private fun EmptyQuiz(onBack: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Nessun esercizio disponibile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Gli esercizi nascono dai tuoi errori: attiva l'analisi in \"Motore e analisi\" (o premi \"Analizza ora\") e il motore cercherà le posizioni in cui potevi giocare meglio.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = onBack) { Text("Indietro") }
        }
    }
}

@Composable
private fun ExerciseView(vm: QuizViewModel, ui: QuizUi, e: Exercise) {
    val board = rememberTrainingBoardState(e.id, e.fen)
    val blackToMove = e.fen.split(" ").getOrNull(1) == "b"
    val judgement = runCatching { MoveJudgement.valueOf(e.judgement) }.getOrNull()

    // Riscontro sulla scacchiera: dopo un errore si torna alla posizione; con la soluzione
    // si mostra la mossa migliore.
    LaunchedEffect(e.id, ui.phase) {
        when (ui.phase) {
            is QuizPhase.Wrong -> {
                board.interactive = false
                delay(900)
                board.reset(e.fen)
                board.interactive = true
                vm.retry()
            }
            QuizPhase.Revealed -> {
                board.reset(e.fen)
                board.playUci(e.bestUci)
                board.interactive = false
            }
            is QuizPhase.Correct, QuizPhase.Checking -> board.interactive = false
            QuizPhase.Solving -> board.interactive = true
        }
    }

    LinearProgressIndicator(progress = { (ui.index + 1f) / ui.exercises.size }, modifier = Modifier.fillMaxWidth())
    Text(
        "Esercizio ${ui.index + 1} di ${ui.exercises.size}" + if (ui.reviewMode) " · ripasso" else "",
        style = MaterialTheme.typography.labelMedium,
    )
    Text(
        "Contro ${e.opponent} · ${dateFormat.format(Date(e.playedAt))} · ${PHASE_LABELS[e.phase] ?: ""}" +
            (e.level()?.let { " · ${it.label}" } ?: ""),
        style = MaterialTheme.typography.bodySmall,
    )
    Text(
        "In partita hai giocato ${moveNumberLabel(e.ply, e.playedSan)}" +
            (judgement?.let { " ${it.symbol} (${it.label.lowercase()})" } ?: "") +
            ". Trova una mossa migliore per il ${if (blackToMove) "Nero" else "Bianco"}.",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
    )
    val marker = when (val p = ui.phase) {
        is QuizPhase.Correct -> board.lastMove?.second?.let { it to CorrectColor }
        is QuizPhase.Wrong -> board.lastMove?.second?.let { it to WrongColor }
        else -> null
    }
    TrainingBoard(board, flipped = blackToMove, onUserMove = vm::onUserMove, marker = marker)

    val line = uciLineToText(e.fen, e.bestLine, 8)
    when (val p = ui.phase) {
        QuizPhase.Solving -> {
            ui.hint?.let { FeedbackCard(Color(0xFFE53935), "Non ancora, riprova", it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (ui.wrongAttempts == 0) "Tocca a te." else "Tentativi: ${ui.wrongAttempts}", modifier = Modifier.weight(1f))
                OutlinedButton(onClick = vm::reveal) { Text("Mostra soluzione") }
            }
        }
        QuizPhase.Checking -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.padding(4.dp))
            Text("Il motore valuta la tua mossa…")
        }
        is QuizPhase.Wrong -> FeedbackCard(Color(0xFFE53935), "Non ancora", p.message)
        is QuizPhase.Correct -> {
            FeedbackCard(
                Color(0xFF43A047),
                if (p.alternative == null) "Esatto! ${e.bestSan}" else "Ottima anche ${p.alternative}!",
                (if (p.alternative != null) "Il motore preferiva ${e.bestSan}. " else "") + "Linea: $line",
            )
            Button(onClick = vm::next, modifier = Modifier.fillMaxWidth()) { Text("Avanti") }
        }
        QuizPhase.Revealed -> {
            FeedbackCard(Color(0xFF757575), "La mossa migliore era ${e.bestSan}", "Linea: $line\nL'esercizio tornerà domani.")
            Button(onClick = vm::next, modifier = Modifier.fillMaxWidth()) { Text("Avanti") }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
fun FeedbackCard(color: Color, title: String, text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.18f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = color)
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}
