package org.chessora.app.ui.mygames

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.bhlangonijr.chesslib.Board
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.chessora.app.data.local.ClubPreferences
import org.chessora.app.data.remote.dto.OpponentColor
import org.chessora.app.data.repository.ChessoraRepository
import org.chessora.app.scoresheet.ChessRules
import org.chessora.app.scoresheet.DecodedGame
import org.chessora.app.scoresheet.GameDecoder
import org.chessora.app.scoresheet.Notation
import org.chessora.app.scoresheet.ScoresheetPgn
import org.chessora.app.scoresheet.ScoresheetReadingStatus
import org.chessora.app.scoresheet.ScoresheetRereadRequest
import org.chessora.app.scoresheet.ScoresheetTranscription
import org.chessora.app.scoresheet.Similarity
import org.chessora.app.ui.common.toFriendlyMessage

/** Partita letta dalla foto e pronta per il modulo di AddMyGameScreen (passata con [ScoresheetDraft]). */
data class ImportedGame(
    val pgn: String,
    val opponentName: String,
    val opponentColor: String,
    val round: String,
    val tournament: String,
    val date: LocalDate?,
    val toCheck: Int,
)

/** Passaggio della partita importata da ScoresheetImportScreen al modulo di inserimento. */
object ScoresheetDraft {
    @Volatile var pending: ImportedGame? = null
    fun take(): ImportedGame? = pending.also { pending = null }
}

sealed interface ImportStep {
    data object Pages : ImportStep
    data class Working(val message: String) : ImportStep
    data class Review(val version: Int) : ImportStep
    data class Failed(val message: String) : ImportStep
}

/** Mossa bloccata: nessuna mossa legale corrisponde a quanto letto in [index]. */
data class StuckPly(val index: Int, val reading: String, val fen: String, val suggestions: List<String>, val all: List<String>)

/**
 * "Importa da fotografia": invia le foto al server (lettura con Claude), verifica la trascrizione con chesslib
 * ([GameDecoder]) e, se una mossa non è legale, chiede al server di rileggere quel punto (fino a 3 volte). Ciò
 * che resta irrisolto lo sceglie il socio tra le mosse legali.
 */
class ScoresheetImportViewModel(
    private val repository: ChessoraRepository,
    private val clubPreferences: ClubPreferences,
) : ViewModel() {
    private val _pages = MutableStateFlow<List<ByteArray>>(emptyList())
    val pages: StateFlow<List<ByteArray>> = _pages.asStateFlow()
    private val _step = MutableStateFlow<ImportStep>(ImportStep.Pages)
    val step: StateFlow<ImportStep> = _step.asStateFlow()
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    var sheet: ScoresheetTranscription? = null; private set
    var notation: Notation = Notation.ITALIAN; private set
    var game: DecodedGame? = null; private set
    var stuck: StuckPly? = null; private set
    private var plies = mutableListOf<MutableList<String>>()
    private val locked = mutableSetOf<Int>()
    private var readingId: String? = null
    private var rereadsLeft = 0
    private var version = 0

    fun addPage(jpeg: ByteArray) {
        if (_pages.value.size < MAX_PAGES) _pages.value = _pages.value + jpeg
    }

    fun removePage(index: Int) {
        _pages.value = _pages.value.filterIndexed { i, _ -> i != index }
    }

    fun clearNotice() { _notice.value = null }

    fun backToPages() { _step.value = ImportStep.Pages }

    fun read() {
        val jpegs = _pages.value
        if (jpegs.isEmpty()) return
        viewModelScope.launch {
            _step.value = ImportStep.Working("Invio delle foto…")
            val id = repository.startScoresheetReading(jpegs).getOrElse { fail(it.toFriendlyMessage()); return@launch }
            readingId = id
            _step.value = ImportStep.Working("Leggo il formulario: può richiedere un paio di minuti…")
            val status = poll(id) ?: return@launch
            val transcription = status.transcription ?: return@launch fail("Il server non ha restituito la trascrizione.")
            sheet = transcription
            rereadsLeft = status.rereadsLeft
            plies = transcription.toPlies()
            locked.clear()
            if (plies.isEmpty()) return@launch fail("Nessuna mossa riconosciuta: controlla che la foto sia nitida e mostri il formulario.")
            notation = Notation.detect(plies, transcription.language)
            decode()
            autoReread(id)
            showReview()
        }
    }

    /** Il socio indica cosa c'è scritto in [index]: testo nella notazione del foglio, oppure null = illeggibile. */
    fun correct(index: Int, text: String?) {
        viewModelScope.launch {
            val before = plies.getOrNull(index)?.toMutableList() ?: return@launch
            val wasLocked = index in locked
            plies[index] = if (text.isNullOrBlank()) mutableListOf() else mutableListOf(text.trim())
            if (text.isNullOrBlank()) locked.remove(index) else locked.add(index)
            decode()
            val failure = game?.failedAt
            if (!text.isNullOrBlank() && failure != null && failure <= index) {
                plies[index] = before
                if (wasLocked) locked.add(index) else locked.remove(index)
                decode()
                _notice.value = "\"$text\" non è una mossa legale in quel punto."
            }
            showReview()
        }
    }

    /** Mosse legali (nella notazione del foglio) prima della semimossa [index] della partita verificata. */
    fun legalMovesAt(index: Int): List<String> {
        val g = game ?: return emptyList()
        val board = Board()
        for (ply in g.plies.take(index)) {
            val move = board.legalMoves().firstOrNull { ChessRules.san(board, it) == ply.san } ?: return emptyList()
            board.doMove(move)
        }
        return legalMoves(board)
    }

    fun buildImport(withComments: Boolean): ImportedGame? {
        val s = sheet ?: return null
        val g = game ?: return null
        if (g.plies.isEmpty()) return null
        return ImportedGame(
            pgn = ScoresheetPgn.movetext(s, g, withComments),
            opponentName = "", opponentColor = OpponentColor.BLACK,
            round = s.round.filter(Char::isDigit),
            tournament = s.event.trim(),
            date = parseDate(s.date),
            toCheck = g.plies.count { it.needsReview },
        )
    }

    /** Come [buildImport], con avversario e colore ricavati dal nome del socio scritto sul foglio. */
    suspend fun buildImportForMe(withComments: Boolean): ImportedGame? {
        val base = buildImport(withComments) ?: return null
        val s = sheet ?: return base
        val me = clubPreferences.identifiedPlayerName.first().orEmpty()
        val myTokens = tokens(me)
        fun matches(name: String) = myTokens.isNotEmpty() && tokens(name).any { it in myTokens }
        return when {
            matches(s.whitePlayer) && !matches(s.blackPlayer) -> base.copy(opponentName = s.blackPlayer.trim(), opponentColor = OpponentColor.BLACK)
            matches(s.blackPlayer) && !matches(s.whitePlayer) -> base.copy(opponentName = s.whitePlayer.trim(), opponentColor = OpponentColor.WHITE)
            else -> base.copy(opponentName = s.blackPlayer.trim().ifEmpty { s.whitePlayer.trim() }, opponentColor = OpponentColor.BLACK)
        }
    }

    private fun tokens(name: String) = name.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length >= 3 }.toSet()

    private fun parseDate(date: String): LocalDate? {
        val m = Regex("^(\\d{4})\\.(\\d{2})\\.(\\d{2})$").find(date.trim()) ?: return null
        return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()
    }

    private suspend fun decode() {
        val snapshot = plies.map { it.toList() }
        val lockedSnapshot = locked.toSet()
        val n = notation
        val g = withContext(Dispatchers.Default) { GameDecoder.decode(snapshot, n, lockedSnapshot) }
        game = g
        stuck = g.failedAt?.let { failed ->
            val board = Board().apply { loadFromFen(g.finalFen) }
            val all = legalMoves(board)
            val reading = plies[failed].firstOrNull().orEmpty()
            val readToken = n.normalize(reading).text
            val ranked = if (readToken.isEmpty()) all else all.sortedBy { Similarity.distance(readToken, n.normalize(it).text) }
            StuckPly(failed, reading, g.finalFen, ranked.take(12), all)
        }
    }

    private fun legalMoves(board: Board): List<String> {
        val legal = board.legalMoves()
        return legal.map { notation.localize(ChessRules.san(board, it, legal)) }.sorted()
    }

    private suspend fun autoReread(id: String) {
        var attempt = 0
        while (true) {
            val g = game ?: return
            val failed = g.failedAt ?: return
            if (rereadsLeft <= 0 || attempt >= MAX_REREADS) return
            attempt++
            val move = failed / 2 + 1
            val first = maxOf(1, move - 5)
            val last = move + 2
            val label = ScoresheetPgn.moveLabel(failed)
            _step.value = ImportStep.Working("La mossa $label \"${plies[failed].firstOrNull() ?: "?"}\" non è legale: rileggo quel punto del foglio ($attempt/$MAX_REREADS)…")
            val request = ScoresheetRereadRequest(
                firstMove = first, lastMove = last, failedMove = move, whiteFailed = failed % 2 == 0,
                fen = g.finalFen,
                movesSoFar = g.plies.mapIndexed { i, p -> if (i % 2 == 0) "${i / 2 + 1}. ${p.san}" else p.san }.joinToString(" "),
                failedReading = plies[failed].firstOrNull() ?: "(illeggibile)",
                legalMoves = legalMoves(Board().apply { loadFromFen(g.finalFen) }).joinToString(" "),
            )
            if (repository.rereadScoresheet(id, request).isFailure) return
            val status = poll(id, failQuietly = true) ?: return
            rereadsLeft = status.rereadsLeft
            val again = status.transcription ?: return
            var changed = false
            for (row in again.moves.filter { it.number in first..last }) {
                changed = merge((row.number - 1) * 2, ScoresheetTranscription.candidates(row.white)) or changed
                changed = merge((row.number - 1) * 2 + 1, ScoresheetTranscription.candidates(row.black)) or changed
            }
            if (!changed) return
            decode()
        }
    }

    /** Aggiunge le nuove letture come alternative. False se non c'è niente di nuovo. */
    private fun merge(index: Int, candidates: List<String>): Boolean {
        if (index >= plies.size || index in locked) return false
        val added = candidates.filter { it !in plies[index] }
        plies[index].addAll(added)
        return added.isNotEmpty()
    }

    /** Attende la fine della lettura. Null se non riuscita (con [failQuietly] senza cambiare schermata). */
    private suspend fun poll(id: String, failQuietly: Boolean = false): ScoresheetReadingStatus? {
        var networkErrors = 0
        repeat(MAX_POLLS) {
            delay(POLL_MS)
            val result = repository.getScoresheetReading(id)
            val status = result.getOrNull()
            if (status == null) {
                if (++networkErrors >= 5) {
                    if (!failQuietly) fail(result.exceptionOrNull()?.toFriendlyMessage() ?: "Connessione non riuscita.")
                    return null
                }
                return@repeat
            }
            networkErrors = 0
            when (status.status) {
                "done" -> return status
                "error" -> {
                    if (failQuietly) _notice.value = status.error else fail(status.error ?: "Lettura non riuscita.")
                    return null
                }
            }
        }
        if (!failQuietly) fail("La lettura sta impiegando troppo: riprova.")
        return null
    }

    private fun fail(message: String) { _step.value = ImportStep.Failed(message) }

    private fun showReview() { _step.value = ImportStep.Review(++version) }

    companion object {
        const val MAX_PAGES = 4
        private const val MAX_REREADS = 3
        private const val POLL_MS = 3000L
        private const val MAX_POLLS = 200
    }
}
