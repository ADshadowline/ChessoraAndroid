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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.chessora.app.ChessoraApplication
import org.chessora.app.training.LichessPuzzles
import org.chessora.app.training.Puzzle
import org.chessora.app.training.TrainingStore
import org.chessora.app.ui.common.chessoraViewModel

enum class PuzzleStatus { PLAYING, WRONG, SOLVED, REVEALED }

data class PuzzleUi(
    val loading: Boolean = true,
    val error: String? = null,
    val puzzle: Puzzle? = null,
    val status: PuzzleStatus = PuzzleStatus.PLAYING,
    val mistakes: Int = 0,
    val theme: String = "daily",
    val difficulty: String = "normal",
    val sessionSolved: Int = 0,
    val sessionPlayed: Int = 0,
)

class PuzzleViewModel(private val app: ChessoraApplication, initialTheme: String) : ViewModel() {
    private val _ui = MutableStateFlow(PuzzleUi(theme = initialTheme))
    val ui: StateFlow<PuzzleUi> = _ui
    /** Scacchiera del puzzle corrente (ricreata a ogni puzzle). */
    var board by mutableStateOf<TrainingBoardState?>(null)
        private set
    private var step = 0
    private var job: Job? = null

    init { load() }

    fun setTheme(theme: String) {
        _ui.value = _ui.value.copy(theme = theme)
        load()
    }

    fun setDifficulty(d: String) {
        _ui.value = _ui.value.copy(difficulty = d)
        if (_ui.value.theme != "daily") load()
    }

    fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = true, error = null)
            val s = _ui.value
            runCatching { if (s.theme == "daily") LichessPuzzles.daily() else LichessPuzzles.next(s.theme, s.difficulty) }
                .onSuccess { p ->
                    step = 0
                    board = TrainingBoardState(p.fen)
                    _ui.value = _ui.value.copy(loading = false, puzzle = p, status = PuzzleStatus.PLAYING, mistakes = 0)
                }
                .onFailure {
                    _ui.value = _ui.value.copy(loading = false, error = "Impossibile caricare il puzzle da Lichess. Controlla la connessione e riprova.")
                }
        }
    }

    fun onUserMove(uci: String) {
        val p = _ui.value.puzzle ?: return
        val b = board ?: return
        if (_ui.value.status != PuzzleStatus.PLAYING) return
        val expected = p.solution.getOrNull(step) ?: return
        // Come su Lichess: anche un matto diverso da quello previsto risolve il puzzle.
        if (uci.equals(expected, ignoreCase = true) || b.isMated) {
            step++
            if (step >= p.solution.size || b.isMated) return finish(solved = true)
            b.interactive = false
            job = viewModelScope.launch {
                delay(450)
                b.playUci(p.solution[step])
                step++
                if (step >= p.solution.size) finish(solved = true) else b.interactive = true
            }
        } else {
            _ui.value = _ui.value.copy(status = PuzzleStatus.WRONG, mistakes = _ui.value.mistakes + 1)
            b.interactive = false
            job = viewModelScope.launch {
                delay(800)
                b.undo()
                b.interactive = true
                _ui.value = _ui.value.copy(status = PuzzleStatus.PLAYING)
            }
        }
    }

    fun reveal() {
        val p = _ui.value.puzzle ?: return
        val b = board ?: return
        job?.cancel()
        b.interactive = false
        _ui.value = _ui.value.copy(status = PuzzleStatus.REVEALED)
        record(p, solved = false)
        job = viewModelScope.launch {
            while (step < p.solution.size) {
                delay(600)
                b.playUci(p.solution[step])
                step++
            }
        }
    }

    private fun finish(solved: Boolean) {
        val p = _ui.value.puzzle ?: return
        board?.interactive = false
        val clean = solved && _ui.value.mistakes == 0
        _ui.value = _ui.value.copy(status = PuzzleStatus.SOLVED)
        record(p, clean)
    }

    private fun record(p: Puzzle, solved: Boolean) {
        _ui.value = _ui.value.copy(
            sessionPlayed = _ui.value.sessionPlayed + 1,
            sessionSolved = _ui.value.sessionSolved + if (solved) 1 else 0,
        )
        viewModelScope.launch { TrainingStore.recordPuzzle(app, p.id, solved) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PuzzleScreen(initialTheme: String) {
    val vm = chessoraViewModel { app -> PuzzleViewModel(app, initialTheme) }
    val ui by vm.ui.collectAsState()
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            if (ui.theme == "daily") "Puzzle del giorno" else "Puzzle: ${LichessPuzzles.themeLabel(ui.theme)}",
            style = MaterialTheme.typography.titleLarge,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(ui.theme == "daily", { vm.setTheme("daily") }, { Text("Del giorno") })
            LichessPuzzles.THEMES.forEach { (key, label) ->
                FilterChip(ui.theme == key, { vm.setTheme(key) }, { Text(label) })
            }
        }
        if (ui.theme != "daily") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LichessPuzzles.DIFFICULTIES.forEach { (key, label) ->
                    FilterChip(ui.difficulty == key, { vm.setDifficulty(key) }, { Text(label) })
                }
            }
        }
        if (ui.sessionPlayed > 0) {
            Text("In questa sessione: ${ui.sessionSolved} risolti su ${ui.sessionPlayed}", style = MaterialTheme.typography.labelMedium)
        }
        val p = ui.puzzle
        val board = vm.board
        when {
            ui.loading -> Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator() }
            ui.error != null -> {
                Text(ui.error!!, color = MaterialTheme.colorScheme.error)
                Button(onClick = vm::load) { Text("Riprova") }
            }
            p != null && board != null -> {
                val blackSolves = p.fen.split(" ").getOrNull(1) == "b"
                Text(
                    "Puzzle #${p.id} · punteggio ${p.rating} · giocato ${p.plays} volte",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("Muove il ${if (blackSolves) "Nero" else "Bianco"}: trova la sequenza vincente.", fontWeight = FontWeight.Medium)
                val marker = when (ui.status) {
                    PuzzleStatus.WRONG -> board.lastMove?.second?.let { it to WrongColor }
                    PuzzleStatus.SOLVED -> board.lastMove?.second?.let { it to CorrectColor }
                    else -> null
                }
                TrainingBoard(board, flipped = blackSolves, onUserMove = vm::onUserMove, marker = marker)
                when (ui.status) {
                    PuzzleStatus.PLAYING -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (ui.mistakes == 0) "Tocca a te." else "Errori: ${ui.mistakes}", modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = vm::reveal) { Text("Mostra soluzione") }
                    }
                    PuzzleStatus.WRONG -> FeedbackCard(Color(0xFFE53935), "Non è la mossa giusta", "Riprova dalla stessa posizione.")
                    PuzzleStatus.SOLVED -> FeedbackCard(
                        Color(0xFF43A047),
                        if (ui.mistakes == 0) "Risolto! 🎉" else "Risolto, con ${ui.mistakes} errori",
                        "Temi: " + p.themes.joinToString(", ") { LichessPuzzles.themeLabel(it) },
                    )
                    PuzzleStatus.REVEALED -> FeedbackCard(
                        Color(0xFF757575),
                        "Ecco la soluzione",
                        "Temi: " + p.themes.joinToString(", ") { LichessPuzzles.themeLabel(it) },
                    )
                }
                if (ui.status == PuzzleStatus.SOLVED || ui.status == PuzzleStatus.REVEALED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ui.theme != "daily") Button(onClick = vm::load) { Text("Prossimo puzzle") }
                        else Button(onClick = { vm.setTheme("mix") }) { Text("Altri puzzle") }
                        AssistChip(onClick = { uriHandler.openUri("https://lichess.org/training/${p.id}") }, label = { Text("Apri su Lichess") })
                    }
                }
                Text(
                    "Puzzle forniti da Lichess.org (database libero, CC0).",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
