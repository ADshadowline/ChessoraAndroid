package org.chessora.app.scoresheet

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlin.math.abs
import kotlin.math.min

/*
 * Verifica di un formulario letto dalla foto (vedi api/scoresheet sul server, che trascrive soltanto).
 * Port su chesslib del decodificatore di ScacchiScan: si avanza una semimossa alla volta tenendo aperte
 * più ipotesi (beam search), confrontando la lettura con le sole mosse legali della posizione. Se una lettura
 * è legale ma sbagliata, la contraddizione che emerge più avanti fa vincere l'ipotesi giusta.
 */

/** Lettere dei pezzi del formulario, nell'ordine Re, Donna, Torre, Alfiere, Cavallo. */
data class Notation(val name: String, val letters: String) {
    companion object {
        const val ENGLISH = "KQRBN"
        val ALL = listOf(
            Notation("italiano", "RDTAC"), Notation("inglese", ENGLISH), Notation("tedesco", "KDTLS"),
            Notation("francese", "RDTFC"), Notation("spagnolo", "RDTAC"),
        )
        val ITALIAN = ALL[0]

        fun find(name: String?): Notation? = ALL.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) }

        /** La notazione che spiega più iniziali maiuscole; a parità quella indicata dal lettore
         * (R è il Re in italiano ma la Torre in inglese). */
        fun detect(plies: List<List<String>>, reported: String?): Notation {
            val initials = plies.filter { it.isNotEmpty() }.map { it[0] }
                .filter { it.length >= 3 && it[0] in 'A'..'Z' && it[0] != 'O' && it[0] != 'P' }
                .map { it[0] }
            val preferred = find(reported) ?: ITALIAN
            return ALL.sortedWith(
                compareByDescending<Notation> { n -> initials.count { n.letters.contains(it) } }
                    .thenByDescending { it == preferred },
            ).first()
        }

        private val MOVE_NUMBER = Regex("^\\d+\\s*\\.+\\s*")
        private val EN_PASSANT = Regex("\\s*\\(?e\\.?\\s?p\\.?\\)?\\s*$", RegexOption.IGNORE_CASE)
        private val CASTLING = Regex("^[0Oo]{2,3}$")
    }

    /** Da SAN inglese alle lettere di questa notazione. */
    fun localize(san: String): String =
        if (san.startsWith('O')) san else san.map { c -> ENGLISH.indexOf(c).let { if (it >= 0) letters[it] else c } }.joinToString("")

    /** Riduce una lettura ai soli caratteri significativi, annotando a parte presa e scacco. */
    fun normalize(raw: String): Token {
        var s = MOVE_NUMBER.replace(raw.trim(), "")
        s = EN_PASSANT.replace(s, "")
        val sb = StringBuilder()
        for (c in s) {
            if (c in '\u2654'..'\u265F') {
                val kind = (c - '\u2654') % 6
                if (kind < 5) sb.append(letters[kind])
            } else sb.append(if (c == '×' || c == 'X' || c == ':') 'x' else c)
        }
        s = sb.toString()
        val capture = s.contains('x')
        val check = s.contains('+') || s.contains('#') || s.contains('†')
        s = s.filter { (it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9') && it != 'x' }
        if (CASTLING.matches(s)) return Token("O".repeat(s.length), false, check)
        if (s.length > 2 && s[0] == 'P') s = s.substring(1)
        return Token(s, capture, check)
    }
}

data class Token(val text: String, val capture: Boolean, val check: Boolean)

/** Distanza di edit pesata: i caratteri che a mano si somigliano costano meno. */
object Similarity {
    private val lookAlikes: Set<Pair<Char, Char>> = buildSet {
        "17 27 38 35 56 68 58 49 08 b6 g9 1l ad ce bh ae co fb BR B8 RK NH CG TF DO AR AN DB LC S5 QO QD"
            .split(' ').forEach { add(it[0] to it[1]); add(it[1] to it[0]) }
    }

    fun distance(read: String, expected: String): Double {
        var previous = DoubleArray(expected.length + 1) { it.toDouble() }
        var current = DoubleArray(expected.length + 1)
        for (i in 1..read.length) {
            current[0] = i.toDouble()
            for (j in 1..expected.length) {
                current[j] = min(previous[j - 1] + substitution(read[i - 1], expected[j - 1]), min(previous[j], current[j - 1]) + 1)
            }
            val t = previous; previous = current; current = t
        }
        return previous[expected.length]
    }

    private fun substitution(a: Char, b: Char): Double = when {
        a == b -> 0.0
        a.lowercaseChar() == b.lowercaseChar() -> 0.1
        (a to b) in lookAlikes -> 0.5
        else -> 1.0
    }
}

/** Mossa accettata, sempre legale. [san] in SAN inglese; [read] il testo del formulario; [cost] 0 = identica. */
data class DecodedPly(val san: String, val read: String, val cost: Double, val others: List<String>) {
    val needsReview: Boolean get() = cost >= 0.25 || others.isNotEmpty()
}

/** [failedAt] indice della prima semimossa senza continuazione legale, null se la partita è completa. */
data class DecodedGame(val plies: List<DecodedPly>, val finalFen: String, val failedAt: Int?)

/** Regole e SAN con chesslib. */
object ChessRules {
    fun isCapture(board: Board, move: Move): Boolean {
        if (board.getPiece(move.to) != Piece.NONE) return true
        val piece = board.getPiece(move.from)
        return piece.pieceType == PieceType.PAWN && move.from.file != move.to.file
    }

    fun isCastle(board: Board, move: Move): Boolean =
        board.getPiece(move.from).pieceType == PieceType.KING && abs(move.from.file.ordinal - move.to.file.ordinal) == 2

    fun name(square: Square): String = square.value().lowercase()

    private fun letter(type: PieceType?): Char = when (type) {
        PieceType.KING -> 'K'; PieceType.QUEEN -> 'Q'; PieceType.ROOK -> 'R'; PieceType.BISHOP -> 'B'; PieceType.KNIGHT -> 'N'
        else -> 'P'
    }

    fun promotionLetter(move: Move): Char? = move.promotion?.takeIf { it != Piece.NONE }?.let { letter(it.pieceType) }

    /** SAN senza il suffisso di scacco o matto. [legal] = mosse legali della posizione (per la disambiguazione). */
    fun sanWithoutCheck(board: Board, move: Move, legal: List<Move>): String {
        val piece = board.getPiece(move.from)
        if (isCastle(board, move)) return if (move.to.file.ordinal > move.from.file.ordinal) "O-O" else "O-O-O"
        val x = if (isCapture(board, move)) "x" else ""
        val to = name(move.to)
        val from = name(move.from)
        if (piece.pieceType == PieceType.PAWN) {
            return (if (x.isNotEmpty()) from[0] + x else "") + to + (promotionLetter(move)?.let { "=$it" } ?: "")
        }
        val rivals = legal.filter { it.to == move.to && it.from != move.from && board.getPiece(it.from) == piece }
        val disambiguation = when {
            rivals.isEmpty() -> ""
            rivals.all { it.from.file != move.from.file } -> from.substring(0, 1)
            rivals.all { it.from.rank != move.from.rank } -> from.substring(1)
            else -> from
        }
        return letter(piece.pieceType) + disambiguation + x + to
    }

    fun san(board: Board, move: Move, legal: List<Move> = board.legalMoves()): String {
        val base = sanWithoutCheck(board, move, legal)
        val after = board.clone().apply { doMove(move) }
        return base + if (after.isKingAttacked) (if (after.isMated) "#" else "+") else ""
    }
}

object GameDecoder {
    private const val BEAM_WIDTH = 400
    private const val MARGIN = 2.0          // distacco massimo dall'ipotesi migliore
    private const val MAX_PLY_COST = 0.85   // ammette un carattere che si somiglia (0.5), non uno qualunque (1)
    private const val MAX_LOCKED_COST = 0.35 // mosse scelte dall'utente: ammessa solo la forma
    private const val UNREADABLE_COST = 1.5
    private const val TIE_MARGIN = 0.2
    private const val MAX_TIE_PATHS = 30

    private class Hypothesis(var board: Board?, val parent: Hypothesis?, val move: Move?, val plyCost: Double, val total: Double)
    private class Candidate(val parent: Hypothesis, val move: Move, val cost: Double) { val total = parent.total + cost }

    fun decode(plies: List<List<String>>, notation: Notation, locked: Set<Int> = emptySet()): DecodedGame {
        var beam = listOf(Hypothesis(Board(), null, null, 0.0, 0.0))
        var failedAt: Int? = null
        for (i in plies.indices) {
            val next = expand(beam, plies[i], notation, i in locked)
            if (next.isEmpty()) { failedAt = i; break }
            // Le posizioni intermedie non servono più: si ricostruiscono rigiocando il percorso.
            beam.forEach { it.board = null }
            beam = next
        }
        return DecodedGame(buildPlies(beam, plies), beam[0].board!!.fen, failedAt)
    }

    private fun expand(beam: List<Hypothesis>, candidates: List<String>, notation: Notation, locked: Boolean): List<Hypothesis> {
        val tokens = candidates.mapIndexed { rank, c ->
            notation.normalize(c) to (if (rank == 0) 0.0 else 0.2 + 0.1 * min(rank, 4))
        }.filter { it.first.text.isNotEmpty() }
        val limit = if (locked) MAX_LOCKED_COST else MAX_PLY_COST
        val cache = HashMap<String, Double>()
        val children = ArrayList<Candidate>()

        for (h in beam) {
            val board = h.board!!
            val legal = board.legalMoves()
            for (move in legal) {
                if (tokens.isEmpty()) { children += Candidate(h, move, UNREADABLE_COST); continue }
                val capture = ChessRules.isCapture(board, move)
                val forms = writtenForms(board, move, legal, notation)
                var cost = Double.MAX_VALUE
                var givesCheck: Boolean? = null
                for ((t, entry) in tokens.withIndex()) {
                    val (token, penalty) = entry
                    var c = penalty + if (token.capture && !capture) 0.3 else 0.0
                    var best = Double.MAX_VALUE
                    for ((form, formPenalty) in forms) {
                        val d = cache.getOrPut("$t|$form") { Similarity.distance(token.text, form) }
                        best = min(best, d + formPenalty)
                    }
                    c += best
                    if (c >= cost || c > limit) continue
                    if (token.check) {
                        val check = givesCheck ?: board.clone().apply { doMove(move) }.isKingAttacked.also { givesCheck = it }
                        if (!check) c += 0.3
                    }
                    cost = min(cost, c)
                }
                if (cost <= limit) children += Candidate(h, move, cost)
            }
        }
        if (children.isEmpty()) return emptyList()
        val cutoff = children.minOf { it.total } + MARGIN
        return children.filter { it.total <= cutoff }.sortedBy { it.total }.take(BEAM_WIDTH).map {
            Hypothesis(it.parent.board!!.clone().apply { doMove(it.move) }, it.parent, it.move, it.cost, it.total)
        }
    }

    /** I modi in cui un giocatore può scrivere la mossa, senza il segno di presa. */
    private fun writtenForms(board: Board, move: Move, legal: List<Move>, notation: Notation): List<Pair<String, Double>> {
        val san = ChessRules.sanWithoutCheck(board, move, legal)
        val from = ChessRules.name(move.from)
        val to = ChessRules.name(move.to)
        if (san[0] == 'O') return listOf(san.replace("-", "") to 0.0, from + to to 0.0)

        val plain = notation.localize(san.replace("x", "").replace("=", ""))
        val forms = mutableListOf(plain to 0.0)
        if (san[0] in 'a'..'h') {
            val promotion = if (ChessRules.promotionLetter(move) == null) "" else plain.takeLast(1)
            forms += (from + to + promotion) to 0.0
            if (from[0] != to[0]) forms += "${from[0]}${to[0]}$promotion" to 0.1
            if (promotion.isNotEmpty()) forms += plain.dropLast(1) to if (ChessRules.promotionLetter(move) == 'Q') 0.2 else 0.6
        } else {
            val piece = plain[0]
            forms += "$piece$from$to" to 0.0
            forms += "$piece${from[0]}$to" to 0.0
            forms += "$piece${from[1]}$to" to 0.0
            if (plain.length > 3) forms += "$piece$to" to 0.3 // manca la disambiguazione
            forms += to to 0.8                                // manca la lettera del pezzo
        }
        return forms
    }

    private fun path(h: Hypothesis): List<Hypothesis> {
        val list = ArrayList<Hypothesis>()
        var c: Hypothesis? = h
        while (c?.parent != null) { list += c; c = c.parent }
        return list.reversed()
    }

    /** SAN di ogni mossa del percorso, rigiocandolo dalla posizione iniziale. */
    private fun sans(path: List<Hypothesis>): List<String> {
        val board = Board()
        return path.map { h -> ChessRules.san(board, h.move!!).also { board.doMove(h.move) } }
    }

    private fun buildPlies(beam: List<Hypothesis>, readings: List<List<String>>): List<DecodedPly> {
        val tie = beam[0].total + TIE_MARGIN
        val paths = beam.takeWhile { it.total <= tie }.take(MAX_TIE_PATHS).map(::path)
        val sanPaths = paths.map(::sans)
        return paths[0].indices.map { i ->
            val san = sanPaths[0][i]
            val others = paths.indices.drop(1).filter { paths[it][i].move != paths[0][i].move }
                .map { sanPaths[it][i] }.filter { it != san }.distinct().take(5)
            DecodedPly(san, readings[i].firstOrNull() ?: "", paths[0][i].plyCost, others)
        }
    }
}
