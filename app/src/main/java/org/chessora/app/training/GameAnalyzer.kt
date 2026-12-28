package org.chessora.app.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.move.MoveList
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import org.chessora.app.ChessoraApplication
import org.chessora.app.data.repository.ChessComRepository
import org.chessora.app.data.repository.ChessComResult
import org.chessora.app.data.repository.LichessRepository
import org.chessora.app.engine.StockfishEngine
import org.chessora.app.ui.analysis.MoveJudgement
import org.chessora.app.ui.analysis.WhiteEval
import org.chessora.app.ui.analysis.judgeMoves
import org.chessora.app.ui.analysis.playedUci
import org.chessora.app.ui.analysis.toWhiteEval
import org.chessora.app.ui.chessboard.ChessPositions

/** Partita candidata all'analisi: le mosse sono ancora testo grezzo ([pgn] o [sanMoves]),
 * convertite in posizioni solo quando tocca a lei (vedi [GameAnalyzer.positionsOf]). Salvata
 * nella coda (TrainingQueue) finché non viene analizzata. */
@kotlinx.serialization.Serializable
data class CandidateGame(
    val key: String,
    val source: String,
    val sourceId: String,
    val opponent: String,
    val myColor: String,
    val playedAt: Long,
    val speed: String,
    val result: String?,
    val openingName: String?,
    val pgn: String? = null,
    val sanMoves: String? = null,
)

/** Raccoglie le partite recenti del socio dalle fonti configurate (Lichess, Chess.com, "Le mie
 * partite"). Una fonte che non risponde viene saltata, non blocca le altre. */
class GameCollector(private val app: ChessoraApplication) {

    /** [full] = intero archivio (con "Tutte" le partite); altrimenti solo le più recenti. */
    suspend fun collect(settings: TrainingSettings, full: Boolean = false): List<CandidateGame> {
        val idPlayer = app.clubPreferences.identifiedPlayerId.first() ?: return emptyList()
        val online = app.repository.getLichessSettings(idPlayer).getOrNull()
        val max = when {
            settings.gamesPerSource > 0 -> settings.gamesPerSource
            full -> ALL_GAMES
            else -> RECENT_GAMES
        }
        val out = mutableListOf<CandidateGame>()
        online?.lichessUsername?.takeIf { it.isNotBlank() }?.let { out += lichess(it.trim(), max) }
        online?.chessComUsername?.takeIf { it.isNotBlank() }?.let { out += chessCom(it.trim(), max) }
        if (settings.includeOtb) out += otb(idPlayer, max)
        return out.filter { settings.includesSpeed(it.speed) }.sortedByDescending { it.playedAt }
    }

    private suspend fun lichess(username: String, max: Int): List<CandidateGame> =
        LichessRepository().fetchGames(username, max).getOrDefault(emptyList()).mapNotNull { g ->
            if (g.variant != "standard" || g.moves.isNullOrBlank() || g.status in setOf("created", "started")) return@mapNotNull null
            val white = g.players.white.user?.name.equals(username, ignoreCase = true)
            val black = g.players.black.user?.name.equals(username, ignoreCase = true)
            if (!white && !black) return@mapNotNull null
            val opponent = if (white) g.players.black else g.players.white
            CandidateGame(
                key = "lichess:${g.id}", source = "lichess", sourceId = g.id,
                opponent = opponent.displayName(), myColor = if (white) "white" else "black",
                playedAt = g.createdAt, speed = g.speed,
                result = when {
                    g.winner == null -> "draw"
                    (g.winner == "white") == white -> "win"
                    else -> "loss"
                },
                openingName = g.opening?.name, sanMoves = g.moves,
            )
        }

    private suspend fun chessCom(username: String, max: Int): List<CandidateGame> =
        ChessComRepository().fetchGames(username, max).getOrDefault(emptyList()).mapNotNull { g ->
            if (g.rules != "chess" || g.pgn.isBlank()) return@mapNotNull null
            CandidateGame(
                key = "chesscom:${g.id}", source = "chesscom", sourceId = g.id,
                opponent = g.opponentName, myColor = g.color, playedAt = g.createdAt, speed = g.speed,
                result = when (g.result) {
                    ChessComResult.WIN -> "win"
                    ChessComResult.DRAW -> "draw"
                    ChessComResult.LOSS -> "loss"
                },
                openingName = g.openingName, pgn = g.pgn,
            )
        }

    private suspend fun otb(idPlayer: Int, max: Int): List<CandidateGame> =
        app.repository.getMyGames(idPlayer).getOrDefault(emptyList()).mapNotNull { g ->
            // Senza il colore non si sa quali mosse sono del socio: partita saltata.
            val myColor = when (g.opponentColor) {
                "black" -> "white"
                "white" -> "black"
                else -> return@mapNotNull null
            }
            val result = Regex("\\[Result \"([^\"]*)\"]").find(g.pgn)?.groupValues?.get(1)?.let { r ->
                when (r) {
                    "1/2-1/2" -> "draw"
                    "1-0" -> if (myColor == "white") "win" else "loss"
                    "0-1" -> if (myColor == "black") "win" else "loss"
                    else -> null
                }
            }
            val playedAt = runCatching {
                LocalDate.parse(g.datePlayed.take(10)).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrDefault(0L)
            CandidateGame(
                key = "otb:${g.id}", source = "otb", sourceId = g.id.toString(),
                opponent = g.opponentName, myColor = myColor, playedAt = playedAt, speed = "otb",
                result = result, openingName = null, pgn = g.pgn,
            )
        }.sortedByDescending { it.playedAt }.take(max)

    private companion object {
        const val ALL_GAMES = 100_000
        const val RECENT_GAMES = 50
    }
}

/** Analisi di una partita con Stockfish e ricerca degli errori del socio da trasformare in
 * esercizi. Stessi criteri di giudizio dell'analisi manuale (ui/analysis/ComputerAnalysis.kt). */
object GameAnalyzer {

    /** Posizioni (FEN) e mosse SAN della partita; null se non si riesce a leggerla. */
    fun positionsOf(game: CandidateGame): Pair<List<String>, List<String>>? = runCatching {
        val positions = when {
            game.sanMoves != null -> ChessPositions.fromMoves(game.sanMoves)
            else -> ChessPositions.fromPgn(game.pgn)
        }
        if (positions.size < 2) return null
        val moves = MoveList(positions.first())
        val board = Board().apply { loadFromFen(positions.first()) }
        for (i in 1 until positions.size) {
            val uci = playedUci(positions[i - 1], positions[i]) ?: break
            val move = board.legalMoves().firstOrNull { it.toString().equals(uci, ignoreCase = true) } ?: break
            moves.add(move)
            board.doMove(move)
        }
        val san = moves.toSanArray().toList()
        if (san.size < 2) null else positions.take(san.size + 1) to san
    }.getOrNull()

    /** Analisi con il motore: risultato per il socio + valutazioni complete da condividere. */
    suspend fun analyse(
        engine: StockfishEngine,
        game: CandidateGame,
        positions: List<String>,
        san: List<String>,
        depth: Int,
    ): Triple<AnalyzedGame, List<Exercise>, SharedEvals> {
        val evals = MutableList<WhiteEval?>(positions.size) { null }
        val best = MutableList<String?>(positions.size) { null }
        val pvs = MutableList<List<String>>(positions.size) { emptyList() }
        positions.forEachIndexed { i, fen ->
            val r = engine.analyse(fen, depth, null, 1)
            val line = r.lines.firstOrNull()
            evals[i] = line?.toWhiteEval(fen) ?: terminalEval(fen)
            best[i] = r.bestMove
            // Linea lunga abbastanza da riconoscere le combinazioni (vedi Combination).
            pvs[i] = line?.pv.orEmpty().take(12)
        }
        val (analyzed, exercises) = build(game, positions, san, evals, best, pvs, depth)
        return Triple(analyzed, exercises, SharedEvals.of(evals, best))
    }

    /** Risultato da un'analisi condivisa da un altro socio (nessun motore); null se le
     * valutazioni non corrispondono alla partita. */
    fun fromShared(game: CandidateGame, positions: List<String>, san: List<String>, shared: SharedEvals, depth: Int): Pair<AnalyzedGame, List<Exercise>>? {
        if (shared.cp.size != positions.size || shared.mate.size != positions.size || shared.best.size != positions.size) return null
        val evals = positions.indices.map { i ->
            val m = shared.mate[i]
            val c = shared.cp[i]
            when {
                m != null -> WhiteEval(null, m)
                c != null -> WhiteEval(c / 100.0, null)
                else -> null
            }
        }
        val pvs = shared.best.map { b -> listOfNotNull(b) }
        return build(game, positions, san, evals, shared.best, pvs, depth)
    }

    private fun build(
        game: CandidateGame,
        positions: List<String>,
        san: List<String>,
        evals: List<WhiteEval?>,
        best: List<String?>,
        pvs: List<List<String>>,
        depth: Int,
    ): Pair<AnalyzedGame, List<Exercise>> {
        val now = System.currentTimeMillis()
        val iAmWhite = game.myColor == "white"
        val judged = judgeMoves(positions, san, evals, best)
        val mine = judged.filter { it.whiteMoved == iAmWhite }

        fun moverPct(e: WhiteEval, whiteMoved: Boolean) = if (whiteMoved) e.whiteWinPct() else 100 - e.whiteWinPct()
        val accuracies = mine.mapNotNull { j ->
            val before = evals.getOrNull(j.ply - 1) ?: return@mapNotNull null
            val after = evals.getOrNull(j.ply) ?: return@mapNotNull null
            val loss = (moverPct(before, j.whiteMoved) - moverPct(after, j.whiteMoved)).coerceAtLeast(0.0)
            (103.1668 * exp(-0.04354 * loss) - 3.1669).coerceIn(0.0, 100.0)
        }

        val exercises = mine.filter { it.judgement in EXERCISE_JUDGEMENTS }.mapNotNull { j ->
            val fen = positions[j.ply - 1]
            val bestUci = best[j.ply - 1] ?: return@mapNotNull null
            val played = playedUci(fen, positions[j.ply])
            if (played != null && played.equals(bestUci, ignoreCase = true)) return@mapNotNull null
            val before = evals[j.ply - 1] ?: return@mapNotNull null
            val after = evals[j.ply] ?: return@mapNotNull null
            val bestPct = moverPct(before, j.whiteMoved)
            val line = pvs[j.ply - 1].ifEmpty { listOf(bestUci) }
            // Solo le combinazioni: niente esercizi per la semplice presa di un pezzo in presa.
            // Con una linea troppo corta (analisi condivisa) la classifica arriva dopo.
            val difficulty = if (line.size >= 3) (Combination.classify(fen, line)?.level?.name ?: return@mapNotNull null) else null
            Exercise(
                difficulty = difficulty,
                id = "${game.key}#${j.ply}",
                gameKey = game.key,
                opponent = game.opponent,
                playedAt = game.playedAt,
                ply = j.ply,
                fen = fen,
                playedSan = j.san,
                playedUci = played,
                bestUci = bestUci,
                bestSan = sanOf(fen, bestUci) ?: bestUci,
                bestLine = line,
                judgement = j.judgement.name,
                lossPct = bestPct - moverPct(after, j.whiteMoved),
                bestPct = bestPct,
                phase = phaseOf(fen, j.ply),
                dueAt = now,
            )
        }

        // Le valutazioni si conservano solo per l'apertura (servono a "Le mie aperture"):
        // con l'intero archivio analizzato l'archivio locale resta piccolo.
        val keep = OPENING_POSITIONS
        val analyzed = AnalyzedGame(
            key = game.key, source = game.source, sourceId = game.sourceId, opponent = game.opponent,
            myColor = game.myColor, playedAt = game.playedAt, speed = game.speed, result = game.result,
            openingName = game.openingName, san = san,
            evalCp = evals.take(keep).map { e -> e?.takeIf { it.mate == null }?.pawns?.let { (it * 100).roundToInt() } },
            evalMate = evals.take(keep).map { it?.mate },
            best = best.take(keep),
            accuracy = if (accuracies.isEmpty()) null else accuracies.average(),
            counts = mine.groupingBy { it.judgement.name }.eachCount(),
            analyzedAt = now,
            depth = depth,
        )
        return analyzed to exercises
    }

    /** Posizioni d'apertura di cui si conservano le valutazioni (prime 25 semimosse + 1). */
    const val OPENING_POSITIONS = 26

    private val EXERCISE_JUDGEMENTS = setOf(MoveJudgement.MISTAKE, MoveJudgement.MISS, MoveJudgement.BLUNDER)

    /** Mossa UCI in notazione SAN nella posizione [fen]. */
    fun sanOf(fen: String, uci: String): String? = runCatching {
        val board = Board().apply { loadFromFen(fen) }
        val move = board.legalMoves().firstOrNull { it.toString().equals(uci, ignoreCase = true) } ?: return null
        MoveList(fen).apply { add(move) }.toSanArray().firstOrNull()
    }.getOrNull()

    /** Apertura fino alla decima mossa; finale quando sulla scacchiera restano pochi pezzi
     * (materiale senza pedoni <= 26 punti in tutto: es. Torre+Alfiere per parte). */
    fun phaseOf(fen: String, ply: Int): String {
        if (ply <= 20) return "OPENING"
        val material = fen.substringBefore(' ').sumOf { c ->
            when (c.lowercaseChar()) {
                'q' -> 9
                'r' -> 5
                'b', 'n' -> 3
                else -> 0
            }.toInt()
        }
        return if (material <= 26) "ENDGAME" else "MIDDLEGAME"
    }

    private fun terminalEval(fen: String): WhiteEval = runCatching {
        val board = Board().apply { loadFromFen(fen) }
        val whiteToMove = fen.split(" ").getOrNull(1) != "b"
        when {
            !board.isMated -> WhiteEval(0.0, null)
            whiteToMove -> WhiteEval(-100.0, null)
            else -> WhiteEval(100.0, null)
        }
    }.getOrDefault(WhiteEval(0.0, null))
}

/** Valutazione dal punto di vista del Bianco della posizione [i] di una partita analizzata. */
fun AnalyzedGame.evalAt(i: Int): WhiteEval? {
    val mate = evalMate.getOrNull(i)
    val cp = evalCp.getOrNull(i)
    return when {
        mate != null -> WhiteEval(null, mate)
        cp != null -> WhiteEval(cp / 100.0, null)
        else -> null
    }
}

/** Valutazioni complete di una partita (punto di vista del Bianco) con la mossa migliore per
 * ogni posizione: il formato delle analisi condivise tra i soci (api/training/shared). */
@kotlinx.serialization.Serializable
data class SharedEvals(val cp: List<Int?>, val mate: List<Int?>, val best: List<String?>) {
    companion object {
        fun of(evals: List<WhiteEval?>, best: List<String?>) = SharedEvals(
            cp = evals.map { e -> e?.takeIf { it.mate == null }?.pawns?.let { (it * 100).roundToInt() } },
            mate = evals.map { it?.mate },
            best = best,
        )
    }
}

val PHASE_LABELS = mapOf("OPENING" to "Apertura", "MIDDLEGAME" to "Mediogioco", "ENDGAME" to "Finale")
