package org.chessora.app.training

import com.github.bhlangonijr.chesslib.Bitboard
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move

/**
 * Difficoltà degli esercizi, riferita alle categorie italiane.
 * Facile = categorie nazionali, Normale = candidato maestro e maestro,
 * Difficile = maestro FIDE, maestro internazionale, grande maestro.
 */
enum class ExerciseLevel(val label: String, val who: String) {
    EASY("Facile", "categorie nazionali"),
    MEDIUM("Normale", "candidato maestro e maestro"),
    HARD("Difficile", "maestro FIDE, maestro internazionale e grande maestro"),
}

/**
 * Riconosce se la soluzione di un esercizio (linea del motore [pv] dalla posizione [fen]) è una
 * vera combinazione e quanto è difficile.
 *
 * Non sono combinazioni, e non diventano esercizi:
 * - la semplice presa di un pezzo lasciato in presa (il vantaggio c'è già dopo la prima mossa
 *   e la risposta dell'avversario): è una svista, non un tema tattico;
 * - le mosse che non portano né al matto né a un guadagno di materiale (difese, mosse
 *   posizionali): non c'è niente da "trovare".
 *
 * La difficoltà cresce con il numero di mosse necessarie prima che il guadagno sia sicuro, con
 * una prima mossa tranquilla (né presa né scacco: più difficile da vedere) e con un sacrificio
 * alla prima mossa.
 */
object Combination {
    /** Materiale minimo guadagnato (in pedoni) perché conti come combinazione. */
    private const val MIN_GAIN = 2

    data class Result(val level: ExerciseLevel, val moves: Int, val mate: Boolean, val score: Double)

    private fun value(t: PieceType?) = when (t) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT, PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        else -> 0
    }

    private fun material(b: Board, side: Side): Int =
        PieceType.entries.filter { it != PieceType.KING && it != PieceType.NONE }.sumOf { t ->
            java.lang.Long.bitCount(b.getBitboard(Piece.make(side, t))) * value(t)
        }

    /** Null = non è una combinazione (presa semplice, nessun guadagno o linea illeggibile). */
    fun classify(fen: String, pv: List<String>): Result? = runCatching {
        if (pv.isEmpty()) return null
        val b = Board().apply { loadFromFen(fen) }
        val me = b.sideToMove
        val opp = me.flip()
        fun diff() = material(b, me) - material(b, opp)
        val start = diff()
        val gains = mutableListOf(0) // gains[i] = guadagno dopo i semimosse
        val moves = mutableListOf<Move>()
        var mateAt: Int? = null
        var sacrifice = false
        var firstQuiet = false
        var laterQuiet = false
        for ((i, u) in pv.withIndex()) {
            val m = b.legalMoves().firstOrNull { it.toString().equals(u, ignoreCase = true) } ?: break
            val captured = b.getPiece(m.to)
            val isCapture = captured != Piece.NONE || (b.getPiece(m.from).pieceType == PieceType.PAWN && m.from.file != m.to.file)
            val isPromotion = m.promotion != Piece.NONE
            b.doMove(m)
            moves += m
            val isCheck = b.isKingAttacked
            if (i % 2 == 0) {
                val quiet = !isCapture && !isCheck && !isPromotion
                if (i == 0) {
                    firstQuiet = quiet
                    sacrifice = isSacrifice(b, m, me, value(captured.pieceType))
                } else if (quiet) laterQuiet = true
            }
            gains += diff() - start
            if (b.isMated) {
                if (i % 2 == 0) mateAt = i + 1
                break
            }
        }
        val mate = mateAt != null
        val moverMoves: Int = if (mate) (mateAt!! + 1) / 2 else {
            // Guadagno "sicuro": si guarda solo dopo la risposta dell'avversario (indici pari).
            val last = (gains.lastIndex / 2) * 2
            if (last < 2 || gains[last] < MIN_GAIN) return null
            var payoff = last
            var k = last
            while (k >= 2 && gains[k] >= MIN_GAIN) { payoff = k; k -= 2 }
            // Già dopo la prima mossa e la risposta: presa semplice (o promozione), una svista.
            if (payoff <= 2) return null
            payoff / 2
        }
        var score = moverMoves.toDouble()
        if (firstQuiet) score += 1.5
        if (sacrifice) score += 1.5
        if (laterQuiet) score += 0.5
        val level = when {
            score <= 2.5 -> ExerciseLevel.EASY
            score <= 4.0 -> ExerciseLevel.MEDIUM
            else -> ExerciseLevel.HARD
        }
        Result(level, moverMoves, mate, score)
    }.getOrNull()

    /** La prima mossa lascia materiale all'avversario: il pezzo arrivato su [m].to si può
     * prendere guadagnando (pezzo indifeso, o difeso ma con un attaccante di poco valore). */
    private fun isSacrifice(b: Board, m: Move, me: Side, captured: Int): Boolean {
        val piece = b.getPiece(m.to)
        val v = value(piece.pieceType)
        val attackers = Bitboard.bbToSquareList(b.squareAttackedBy(m.to, me.flip()))
            .map { b.getPiece(it).pieceType }
        if (attackers.isEmpty()) return false
        val defended = b.squareAttackedBy(m.to, me) != 0L
        if (!defended) return v > captured
        val cheapest = attackers.filter { it != PieceType.KING }.minOfOrNull { value(it) } ?: return false
        return v > captured + cheapest
    }
}

/** Difficoltà dell'esercizio (salvata o ricalcolata dalla linea); null = non è una combinazione. */
fun Exercise.level(): ExerciseLevel? =
    difficulty?.let { d -> ExerciseLevel.entries.firstOrNull { it.name == d } }
        ?: if (difficulty == null && bestLine.size >= 3) Combination.classify(fen, bestLine)?.level else null

/** Esercizi da proporre: solo le combinazioni (vedi [Combination]). */
fun List<Exercise>.combinations(): List<Exercise> = filter { it.difficulty != NOT_COMBINATION && it.level() != null }

const val NOT_COMBINATION = "NONE"
