package org.chessora.app.training

import com.github.bhlangonijr.chesslib.Board
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.chessora.app.data.remote.NetworkModule
import org.chessora.app.ui.chessboard.ChessPositions

@Serializable
data class LichessPuzzleGame(val id: String = "", val pgn: String = "")

@Serializable
data class LichessPuzzleInfo(
    val id: String,
    val rating: Int = 0,
    val plays: Int = 0,
    /** Mosse UCI: la prima è del risolutore, poi si alternano risposta e mossa successiva. */
    val solution: List<String> = emptyList(),
    val themes: List<String> = emptyList(),
    val initialPly: Int = 0,
    /** Posizione del puzzle (presente nelle risposte recenti dell'API). */
    val fen: String? = null,
)

@Serializable
data class LichessPuzzleResponse(val game: LichessPuzzleGame = LichessPuzzleGame(), val puzzle: LichessPuzzleInfo)

/** Puzzle pronto da giocare: [fen] = posizione in cui tocca al risolutore. */
data class Puzzle(
    val id: String,
    val gameId: String,
    val fen: String,
    val solution: List<String>,
    val rating: Int,
    val plays: Int,
    val themes: List<String>,
)

/** Puzzle dall'API pubblica di Lichess (nessun account richiesto). Il database dei puzzle di
 * Lichess è di pubblico dominio (CC0). */
object LichessPuzzles {
    private val json = Json { ignoreUnknownKeys = true }

    /** Temi proposti nell'app, con il nome in italiano (chiave = tema Lichess). */
    val THEMES = linkedMapOf(
        "mix" to "Misti",
        "opening" to "Apertura",
        "middlegame" to "Mediogioco",
        "endgame" to "Finale",
        "mateIn1" to "Matto in 1",
        "mateIn2" to "Matto in 2",
        "mateIn3" to "Matto in 3",
        "fork" to "Forchetta",
        "pin" to "Inchiodatura",
        "skewer" to "Infilata",
        "discoveredAttack" to "Attacco di scoperta",
        "hangingPiece" to "Pezzo indifeso",
        "sacrifice" to "Sacrificio",
        "deflection" to "Deviazione",
        "defensiveMove" to "Mossa difensiva",
        "quietMove" to "Mossa tranquilla",
        "advancedPawn" to "Pedone avanzato",
        "rookEndgame" to "Finali di Torre",
        "pawnEndgame" to "Finali di pedoni",
    )

    val DIFFICULTIES = linkedMapOf("easier" to "Facile", "normal" to "Normale", "harder" to "Difficile")

    fun themeLabel(theme: String) = THEMES[theme] ?: theme.replace(Regex("([a-z])([A-Z0-9])"), "$1 $2").replaceFirstChar { it.uppercase() }

    suspend fun daily(): Puzzle = parse(NetworkModule.fetchLichessPuzzleJson("daily"))

    suspend fun next(theme: String, difficulty: String): Puzzle =
        parse(NetworkModule.fetchLichessPuzzleJson("next?angle=$theme&difficulty=$difficulty"))

    internal fun parse(body: String): Puzzle {
        val r = json.decodeFromString(LichessPuzzleResponse.serializer(), body)
        val positions = ChessPositions.fromMoves(r.game.pgn)
        val first = r.puzzle.solution.firstOrNull() ?: error("Puzzle senza soluzione.")
        // La posizione del puzzle è quella dopo l'ultima mossa del PGN; per prudenza si
        // controlla che la prima mossa della soluzione sia legale, altrimenti si usa initialPly.
        val candidates = listOfNotNull(
            r.puzzle.fen,
            positions.lastOrNull(),
            positions.getOrNull(r.puzzle.initialPly + 1),
            positions.getOrNull(r.puzzle.initialPly),
        )
        val fen = candidates.firstOrNull { isLegal(it, first) } ?: error("Posizione del puzzle non valida.")
        return Puzzle(r.puzzle.id, r.game.id, fen, r.puzzle.solution, r.puzzle.rating, r.puzzle.plays, r.puzzle.themes)
    }

    private fun isLegal(fen: String, uci: String) = runCatching {
        Board().apply { loadFromFen(fen) }.legalMoves().any { it.toString().equals(uci, ignoreCase = true) }
    }.getOrDefault(false)
}
