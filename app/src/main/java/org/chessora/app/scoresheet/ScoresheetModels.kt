package org.chessora.app.scoresheet

import kotlinx.serialization.Serializable

/** Specchio di Chessora.Contracts.Scoresheet: trascrizione grezza del formulario, non ancora verificata. */
@Serializable
data class CellReading(val text: String = "", val alternatives: List<String> = emptyList())

@Serializable
data class MoveRow(val number: Int = 0, val white: CellReading = CellReading(), val black: CellReading = CellReading())

@Serializable
data class ScoresheetTranscription(
    val language: String = "italiano",
    val whitePlayer: String = "",
    val blackPlayer: String = "",
    val event: String = "",
    val site: String = "",
    val date: String = "",
    val round: String = "",
    val result: String = "*",
    val moves: List<MoveRow> = emptyList(),
) {
    /**
     * Semimosse in ordine, ognuna con le letture candidate. Lista vuota = casella illeggibile o saltata; le
     * caselle bianche finali sono scartate. I buchi nella numerazione diventano semimosse illeggibili, a meno che
     * la numerazione non sia inaffidabile: in quel caso vale l'ordine delle righe.
     */
    fun toPlies(): MutableList<MutableList<String>> {
        val reliable = moves.isNotEmpty() && moves[0].number in 1..3 &&
            moves.zipWithNext().all { (a, b) -> b.number - a.number in 1..3 }
        val plies = mutableListOf<MutableList<String>>()
        moves.forEachIndexed { i, row ->
            val index = if (reliable) row.number - 1 else i
            while (plies.size < index * 2) plies += mutableListOf<String>()
            plies += candidates(row.white)
            plies += candidates(row.black)
        }
        while (plies.isNotEmpty() && plies.last().isEmpty()) plies.removeAt(plies.lastIndex)
        return plies
    }

    companion object {
        fun candidates(cell: CellReading): MutableList<String> =
            (listOf(cell.text) + cell.alternatives).map { it.trim() }
                .filter { t -> t.any { it.isLetterOrDigit() } || t.any { it in '\u2654'..'\u265F' } }
                .distinct().toMutableList()
    }
}

@Serializable
data class ScoresheetRereadRequest(
    val firstMove: Int,
    val lastMove: Int,
    val failedMove: Int,
    val whiteFailed: Boolean,
    val fen: String,
    val movesSoFar: String,
    val failedReading: String,
    val legalMoves: String,
)

@Serializable
data class ScoresheetReadingCreated(val readingId: String)

@Serializable
data class ScoresheetReadingStatus(
    val readingId: String,
    val status: String,
    val transcription: ScoresheetTranscription? = null,
    val error: String? = null,
    val rereadsLeft: Int = 0,
)

/** PGN della partita verificata, con un commento sulle mosse da controllare sul foglio. */
object ScoresheetPgn {
    fun moveLabel(ply: Int) = "${ply / 2 + 1}${if (ply % 2 == 0) "." else "..."}"

    fun reviewNote(ply: DecodedPly): String {
        val note = if (ply.read.isEmpty()) "casella illeggibile, mossa dedotta" else "letto \"${ply.read}\""
        return if (ply.others.isEmpty()) note else "$note; possibile anche ${ply.others.joinToString(", ")}"
    }

    /** Il risultato del foglio, salvo che la posizione finale lo stabilisca da sola. */
    fun result(sheet: ScoresheetTranscription, game: DecodedGame): String {
        if (game.failedAt == null) {
            val board = com.github.bhlangonijr.chesslib.Board().apply { loadFromFen(game.finalFen) }
            if (board.isMated) return if (board.sideToMove == com.github.bhlangonijr.chesslib.Side.WHITE) "0-1" else "1-0"
            if (board.isStaleMate) return "1/2-1/2"
        }
        return if (sheet.result in setOf("1-0", "0-1", "1/2-1/2")) sheet.result else "*"
    }

    /** Solo il testo delle mosse (con commenti e risultato), senza intestazioni: l'archivio le ha nei suoi campi. */
    fun movetext(sheet: ScoresheetTranscription, game: DecodedGame, withComments: Boolean = true): String {
        val words = mutableListOf<String>()
        var afterComment = false
        game.plies.forEachIndexed { i, ply ->
            if (i % 2 == 0) words += "${i / 2 + 1}." else if (afterComment) words += "${i / 2 + 1}..."
            words += ply.san
            afterComment = withComments && ply.needsReview
            if (afterComment) words += comment(reviewNote(ply))
        }
        words += result(sheet, game)
        return words.joinToString(" ")
    }

    private fun comment(text: String) = "{" + text.replace('{', '(').replace('}', ')') + "}"
}
