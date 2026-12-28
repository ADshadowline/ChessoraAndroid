package org.chessora.app.ui.analysis

import com.github.bhlangonijr.chesslib.Bitboard
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.File
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Rank
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.MoveList
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import org.chessora.app.ui.analysis.MovePhrases as P

/** Commento a una mossa: [headline] = sintesi di pochi secondi, [details] = spiegazione,
 * [spoken] = testo completo da leggere a voce (mosse scritte per esteso). */
data class MoveExplanation(
    val ply: Int,
    val judgement: MoveJudgement,
    val headline: String,
    val details: List<String>,
    val spoken: String,
    /** Esclamazione da dire prima del commento ("Oh no!", "Bellissima!"), solo a voce. */
    val interjection: String? = null,
)

/** Commenti di tutte le mosse (per semimossa) e riassunto della partita. */
data class GameExplanations(
    val moves: Map<Int, MoveExplanation>,
    val summary: List<String>,
    val summarySpoken: String,
    val summaryInterjection: String? = null,
)

internal enum class PieceKind(val def: String, val indef: String, val female: Boolean, val value: Int) {
    PAWN("il pedone", "un pedone", false, 1),
    KNIGHT("il cavallo", "un cavallo", false, 3),
    BISHOP("l'alfiere", "un alfiere", false, 3),
    ROOK("la torre", "una torre", true, 5),
    QUEEN("la donna", "una donna", true, 9),
    KING("il re", "il re", false, 100),
    ;

    companion object {
        fun of(t: PieceType?): PieceKind? = when (t) {
            PieceType.PAWN -> PAWN
            PieceType.KNIGHT -> KNIGHT
            PieceType.BISHOP -> BISHOP
            PieceType.ROOK -> ROOK
            PieceType.QUEEN -> QUEEN
            PieceType.KING -> KING
            else -> null
        }
    }
}

/** Cosa fa una mossa, ricavato solo dalla posizione (senza motore). Materiale = proprio meno
 * avversario, dal punto di vista di chi muove. */
internal class MoveFeatures(
    val san: String,
    val to: Square,
    val piece: PieceKind,
    val captured: PieceKind?,
    val check: Boolean,
    val mate: Boolean,
    val castle: Boolean,
    val promotion: Boolean,
    val forkTargets: List<PieceKind>,
    val landsHanging: Boolean,
    val escapesThreat: Boolean,
    val winsMaterial: Boolean,
    val developing: Boolean,
    val centerPawn: Boolean,
    val queenEarly: Boolean,
    val kingWalk: Boolean,
    val rimKnight: Boolean,
    val openFileRook: Boolean,
    val activeKing: Boolean,
    val passedPush: Boolean,
    val weakensKing: Boolean,
    val materialBefore: Int,
    val materialAfter: Int,
)

private fun valueOf(board: Board, sq: Square): Int = PieceKind.of(board.getPiece(sq).pieceType)?.value ?: 0

private fun material(board: Board, side: Side): Int {
    var total = 0
    for (sq in Bitboard.bbToSquareList(board.bitboard)) {
        val p = board.getPiece(sq)
        val v = PieceKind.of(p.pieceType)?.takeIf { it != PieceKind.KING }?.value ?: continue
        total += if (p.pieceSide == side) v else -v
    }
    return total
}

/** Pezzo di [owner] su [sq] catturabile con guadagno: attaccato e non difeso, o attaccato da
 * un pezzo che vale meno. */
private fun isUnsafe(board: Board, sq: Square, owner: Side, kind: PieceKind): Boolean {
    val attackers = board.squareAttackedBy(sq, owner.flip())
    if (attackers == 0L) return false
    if (board.squareAttackedBy(sq, owner) == 0L) return true
    val cheapest = Bitboard.bbToSquareList(attackers).minOfOrNull { valueOf(board, it) } ?: return false
    return cheapest < kind.value
}

/** Pezzi avversari attaccati dal pezzo appena arrivato su [sq] che contano davvero (re, pezzi
 * di valore maggiore o indifesi): almeno due = forchetta. */
private fun forkTargets(board: Board, sq: Square, me: Side, kind: PieceKind): List<PieceKind> {
    val bit = 1L shl sq.ordinal
    val targets = mutableListOf<PieceKind>()
    for (s in Bitboard.bbToSquareList(board.getBitboard(me.flip()))) {
        if (board.squareAttackedBy(s, me) and bit == 0L) continue
        val t = PieceKind.of(board.getPiece(s).pieceType) ?: continue
        if (t == PieceKind.PAWN) continue
        if (t == PieceKind.KING || t.value > kind.value || board.squareAttackedBy(s, me.flip()) == 0L) targets += t
    }
    return if (targets.size >= 2) targets.sortedByDescending { it.value } else emptyList()
}

private fun backRank(side: Side) = if (side == Side.WHITE) Rank.RANK_1 else Rank.RANK_8

private fun centerDistance(sq: Square): Double =
    max(abs(sq.file.ordinal - 3.5), abs(sq.rank.ordinal - 3.5))

private fun isPassed(board: Board, sq: Square, side: Side): Boolean {
    val enemyPawn = if (side == Side.WHITE) Piece.BLACK_PAWN else Piece.WHITE_PAWN
    val f = sq.file.ordinal
    val r = sq.rank.ordinal
    return board.getPieceLocation(enemyPawn).none { p ->
        abs(p.file.ordinal - f) <= 1 && if (side == Side.WHITE) p.rank.ordinal > r else p.rank.ordinal < r
    }
}

private fun isEndgame(fen: String, ply: Int): Boolean {
    if (ply <= 20) return false
    val pieces = fen.substringBefore(' ').sumOf { c ->
        when (c.lowercaseChar()) {
            'q' -> 9
            'r' -> 5
            'b', 'n' -> 3
            else -> 0
        }.toInt()
    }
    return pieces <= 26
}

internal fun featuresOf(fen: String, uci: String?, ply: Int): MoveFeatures? {
    if (uci.isNullOrBlank()) return null
    return runCatching {
        val board = Board().apply { loadFromFen(fen) }
        val move = board.legalMoves().firstOrNull { it.toString().equals(uci, ignoreCase = true) } ?: return null
        val san = MoveList(fen).apply { add(move) }.toSanArray().firstOrNull() ?: uci
        val me = board.sideToMove
        val piece = PieceKind.of(board.getPiece(move.from).pieceType) ?: return null
        val target = board.getPiece(move.to)
        val enPassant = piece == PieceKind.PAWN && target == Piece.NONE && move.from.file != move.to.file
        val captured = if (enPassant) PieceKind.PAWN else PieceKind.of(target.takeIf { it != Piece.NONE }?.pieceType)
        val castle = piece == PieceKind.KING && abs(move.from.file.ordinal - move.to.file.ordinal) == 2
        val promotion = move.promotion != Piece.NONE
        val endgame = isEndgame(fen, ply)
        val threatened = piece != PieceKind.KING && isUnsafe(board, move.from, me, piece)
        val kingSquare = board.getKingSquare(me)
        val queensOn = board.getPieceLocation(Piece.WHITE_QUEEN).isNotEmpty() && board.getPieceLocation(Piece.BLACK_QUEEN).isNotEmpty()
        val matBefore = material(board, me)

        board.doMove(move)
        val moved = if (promotion) PieceKind.of(move.promotion.pieceType) ?: piece else piece
        val check = board.isKingAttacked
        val mate = board.isMated
        val hanging = moved != PieceKind.KING && isUnsafe(board, move.to, me, moved)
        val forks = if (hanging) emptyList() else forkTargets(board, move.to, me, moved)
        val matAfter = material(board, me)
        val pawnsOnFile = (board.getPieceLocation(Piece.WHITE_PAWN) + board.getPieceLocation(Piece.BLACK_PAWN))
            .any { it.file == move.to.file }
        val relRankFrom = if (me == Side.WHITE) move.from.rank.ordinal else 7 - move.from.rank.ordinal
        val relRankTo = if (me == Side.WHITE) move.to.rank.ordinal else 7 - move.to.rank.ordinal
        val kingFile = kingSquare.file.ordinal
        val kingCastled = kingSquare.rank == backRank(me) && (kingFile >= 6 || kingFile <= 2)

        MoveFeatures(
            san = san,
            to = move.to,
            piece = piece,
            captured = captured,
            check = check,
            mate = mate,
            castle = castle,
            promotion = promotion,
            forkTargets = forks,
            landsHanging = hanging,
            escapesThreat = threatened && !hanging && captured == null,
            winsMaterial = captured != null && (captured.value > piece.value || !hanging),
            developing = (piece == PieceKind.KNIGHT || piece == PieceKind.BISHOP) && ply <= 24 && move.from.rank == backRank(me),
            centerPawn = piece == PieceKind.PAWN && ply <= 16 && (move.to.file == File.FILE_D || move.to.file == File.FILE_E),
            queenEarly = piece == PieceKind.QUEEN && ply <= 12 && captured == null,
            kingWalk = piece == PieceKind.KING && !castle && !endgame && queensOn && captured == null,
            rimKnight = piece == PieceKind.KNIGHT && !endgame && captured == null &&
                (move.to.file == File.FILE_A || move.to.file == File.FILE_H),
            openFileRook = piece == PieceKind.ROOK && captured == null && !pawnsOnFile && move.from.file != move.to.file,
            activeKing = piece == PieceKind.KING && endgame && !castle && centerDistance(move.to) < centerDistance(move.from),
            passedPush = piece == PieceKind.PAWN && !promotion && isPassed(board, move.to, me) && (endgame || relRankTo >= 5),
            weakensKing = piece == PieceKind.PAWN && !endgame && kingCastled && captured == null && relRankFrom == 1 &&
                abs(move.from.file.ordinal - kingFile) <= 1,
            materialBefore = matBefore,
            materialAfter = matAfter,
        )
    }.getOrNull()
}

/* ------------------------------------------------------------------ lettura delle mosse */

private val FILE_NAMES = mapOf(
    'a' to "a", 'b' to "bi", 'c' to "ci", 'd' to "di", 'e' to "e", 'f' to "effe", 'g' to "gi", 'h' to "acca",
)

private fun spokenSquare(s: String): String = s.map { c ->
    when {
        c.isDigit() -> c.toString()
        else -> FILE_NAMES[c] ?: c.toString()
    }
}.joinToString(" ")

private fun pieceName(c: Char?): String? = when (c) {
    'N' -> "cavallo"
    'B' -> "alfiere"
    'R' -> "torre"
    'Q' -> "donna"
    'K' -> "re"
    else -> null
}

/** Mossa in notazione algebrica letta a voce: "Cxf3+" → "cavallo prende effe 3, scacco". */
internal fun spokenSan(san: String): String {
    val raw = san.trim()
    val mate = raw.contains('#')
    val check = raw.contains('+')
    var s = raw.trimEnd('+', '#', '!', '?')
    val core = when {
        s.startsWith("O-O-O") || s.startsWith("0-0-0") -> "arrocco lungo"
        s.startsWith("O-O") || s.startsWith("0-0") -> "arrocco corto"
        else -> {
            val promo = pieceName(s.substringAfter('=', "").firstOrNull())
            s = s.substringBefore('=')
            val name = pieceName(s.firstOrNull())
            val body = if (name != null) s.drop(1) else s
            val capture = 'x' in body
            val dest = body.takeLast(2)
            val from = body.dropLast(2).replace("x", "")
            buildString {
                if (name == null && !capture) {
                    append(spokenSquare(dest))
                } else {
                    append(name ?: "pedone")
                    if (name != null && from.isNotEmpty()) append(" da ").append(spokenSquare(from))
                    append(if (capture) " prende " else " in ")
                    append(spokenSquare(dest))
                }
                if (promo != null) append(", promuove a ").append(promo)
            }
        }
    }
    return core + when {
        mate -> ", scacco matto"
        check -> ", scacco"
        else -> ""
    }
}

/* ------------------------------------------------------------------ composizione */

private val TOKEN = Regex("\\{(\\w+)\\}")

/** Marcatore davanti alle mosse scritte: impedisce la maiuscola a inizio frase ("E4"). */
private const val NO_CAPS = '\u0001'

/** Valori dei segnaposto, scritti e letti a voce. */
private class Slots {
    val text = HashMap<String, String>()
    val spoken = HashMap<String, String>()
    fun put(key: String, value: String, voice: String = value) {
        text[key] = value
        spoken[key] = voice
    }
    fun move(key: String, san: String?) {
        if (san != null) put(key, NO_CAPS + san, spokenSan(san))
    }
    fun piece(kind: PieceKind?) {
        if (kind == null) return
        put("pz", kind.def)
        put("unpz", kind.indef)
        put("o", if (kind.female) "a" else "o")
        put("lo", if (kind.female) "la" else "lo")
    }
    fun copy(): Slots = Slots().also { it.text.putAll(text); it.spoken.putAll(spoken) }
}

/** Sceglie le frasi a rotazione: sempre una delle meno usate finora nella partita. */
private class Picker(private val seed: Int) {
    private val used = java.util.IdentityHashMap<List<String>, IntArray>()

    fun pick(pool: List<String>, slots: Slots, salt: Int): String? {
        val candidates = pool.indices.filter { i -> TOKEN.findAll(pool[i]).all { it.groupValues[1] in slots.text } }
        if (candidates.isEmpty()) return null
        val counts = used.getOrPut(pool) { IntArray(pool.size) }
        val least = candidates.minOf { counts[it] }
        val options = candidates.filter { counts[it] == least }
        val choice = options[Math.floorMod(seed * 31 + salt * 17 + counts.sum() * 7, options.size)]
        counts[choice]++
        return pool[choice]
    }
}

private fun capitalizeSentences(s: String): String {
    val out = StringBuilder(s.length)
    var upper = true
    for (c in s) {
        if (c == NO_CAPS) {
            upper = false
            continue
        }
        if (upper && c.isLetter()) {
            out.append(c.uppercaseChar())
            upper = false
        } else {
            out.append(c)
            if (c == '.' || c == '!' || c == '?') upper = true
        }
    }
    return out.toString()
}

private fun render(template: String, values: Map<String, String>): String =
    capitalizeSentences(TOKEN.replace(template) { values[it.groupValues[1]] ?: "" })

/** Testo che si accumula frase per frase, in versione scritta e parlata. */
private class Speech {
    val text = mutableListOf<String>()
    val voice = mutableListOf<String>()
    fun add(template: String?, slots: Slots) {
        if (template == null) return
        text += render(template, slots.text)
        voice += render(template, slots.spoken)
    }
}

private enum class Motif {
    ALLOWS_MATE, ALLOWS_MATE_NOW, MISSED_MATE, HANGS, HANGS_MOVED, MISSED_MATERIAL, MISSED_FORK, ALLOWS_FORK,
    LET_SLIP, QUEEN_EARLY, KING_WALK, RIM_KNIGHT, WEAKENS_KING, ALLOWS_CHECK, GENERIC,
}

private fun hintPool(m: Motif) = when (m) {
    Motif.ALLOWS_MATE, Motif.ALLOWS_MATE_NOW -> P.HINT_ALLOWS_MATE
    Motif.MISSED_MATE -> P.HINT_MISSED_MATE
    Motif.HANGS, Motif.HANGS_MOVED -> P.HINT_HANGS
    Motif.MISSED_MATERIAL -> P.HINT_MISSED_MATERIAL
    Motif.MISSED_FORK -> P.HINT_MISSED_FORK
    Motif.ALLOWS_FORK -> P.HINT_ALLOWS_FORK
    Motif.LET_SLIP -> P.HINT_LET_SLIP
    Motif.QUEEN_EARLY -> P.HINT_QUEEN_EARLY
    Motif.KING_WALK -> P.HINT_KING_WALK
    Motif.RIM_KNIGHT -> P.HINT_RIM_KNIGHT
    Motif.WEAKENS_KING -> P.HINT_WEAKENS_KING
    Motif.ALLOWS_CHECK -> P.HINT_ALLOWS_CHECK
    Motif.GENERIC -> P.HINT_GENERIC
}

private fun whyPool(m: Motif) = when (m) {
    Motif.ALLOWS_MATE -> P.W_ALLOWS_MATE
    Motif.ALLOWS_MATE_NOW -> P.W_ALLOWS_MATE_NOW
    Motif.MISSED_MATE -> P.W_MISSED_MATE
    Motif.HANGS -> P.W_HANGS
    Motif.HANGS_MOVED -> P.W_HANGS_MOVED
    Motif.MISSED_MATERIAL -> P.W_MISSED_MATERIAL
    Motif.MISSED_FORK -> P.W_MISSED_FORK
    Motif.ALLOWS_FORK -> P.W_ALLOWS_FORK
    Motif.LET_SLIP -> P.W_LET_SLIP
    Motif.QUEEN_EARLY -> P.W_QUEEN_EARLY
    Motif.KING_WALK -> P.W_KING_WALK
    Motif.RIM_KNIGHT -> P.W_RIM_KNIGHT
    Motif.WEAKENS_KING -> P.W_WEAKENS_KING
    Motif.ALLOWS_CHECK -> P.W_ALLOWS_CHECK
    Motif.GENERIC -> P.W_GENERIC
}

private fun headlinePool(j: MoveJudgement) = when (j) {
    MoveJudgement.BLUNDER -> P.H_BLUNDER
    MoveJudgement.MISTAKE -> P.H_MISTAKE
    MoveJudgement.INACCURACY -> P.H_INACCURACY
    MoveJudgement.MISS -> P.H_MISS
    MoveJudgement.GREAT -> P.H_GREAT
    MoveJudgement.BEST -> P.H_BEST
    MoveJudgement.EXCELLENT -> P.H_EXCELLENT
    MoveJudgement.GOOD -> P.H_GOOD
}

private fun matein(n: Int) = if (n == 1) "matto in una mossa" else "matto in $n mosse"

private fun targetsText(list: List<PieceKind>): String {
    val names = list.map { it.def }
    return if (names.size <= 1) names.joinToString() else names.dropLast(1).joinToString(", ") + " e " + names.last()
}

/** Cassetto e segnaposto che descrivono cosa fa la mossa [f]. */
private fun describe(
    f: MoveFeatures,
    fen: String,
    ply: Int,
    recapture: Boolean,
    forcedMate: Int?,
    base: Slots,
): Pair<List<String>, Slots> {
    val s = base.copy()
    val pool = when {
        f.mate -> P.D_MATE
        forcedMate != null && forcedMate > 0 -> {
            s.put("matein", matein(forcedMate)); P.D_FORCE_MATE
        }
        f.promotion -> P.D_PROMOTE
        f.forkTargets.isNotEmpty() -> {
            targetsText(f.forkTargets).let { s.put("targets", it) }; P.D_FORK
        }
        f.captured != null && recapture -> {
            s.piece(f.captured); P.D_RECAPTURE
        }
        f.captured != null && f.winsMaterial && f.materialAfter > f.materialBefore -> {
            s.piece(f.captured); P.D_WIN_MATERIAL
        }
        f.captured != null -> {
            s.piece(f.captured); if (f.materialBefore >= 2) P.D_TRADE_AHEAD else P.D_TRADE
        }
        f.castle -> P.D_CASTLE
        f.escapesThreat -> {
            s.piece(f.piece); P.D_DEFEND
        }
        f.check -> P.D_CHECK
        f.developing -> {
            s.piece(f.piece); P.D_DEVELOP
        }
        f.centerPawn -> P.D_CENTER
        f.passedPush -> P.D_PASSED
        f.activeKing -> P.D_ACTIVE_KING
        f.openFileRook -> P.D_OPEN_FILE
        ply <= 20 -> P.D_GENERIC_OPENING
        isEndgame(fen, ply) -> P.D_GENERIC_END
        else -> P.D_GENERIC_MIDDLE
    }
    return pool to s
}

private fun evalCategory(pct: Double) = when {
    pct >= 90 -> 0
    pct >= 70 -> 1
    pct >= 57 -> 2
    pct > 43 -> 3
    pct > 30 -> 4
    pct > 10 -> 5
    else -> 6
}

/**
 * Commenta ogni mossa della partita già analizzata: riconosce i temi (pezzi lasciati in presa,
 * matti concessi o mancati, forchette, sviluppo, arrocco, finali…) e compone il testo pescando
 * dal dizionario [MovePhrases] senza ripetere le stesse frasi.
 */
fun explainGame(
    positions: List<String>,
    sanMoves: List<String>,
    evals: List<WhiteEval?>,
    best: List<String?>,
    judged: List<JudgedMove>,
): GameExplanations {
    val picker = Picker(positions.lastOrNull()?.hashCode() ?: 0)
    val out = HashMap<Int, MoveExplanation>()
    val playedUcis = (1 until positions.size).associateWith { playedUci(positions[it - 1], positions[it]) }
    val playedFeatures = HashMap<Int, MoveFeatures?>()
    fun played(ply: Int) = playedFeatures.getOrPut(ply) { featuresOf(positions[ply - 1], playedUcis[ply], ply) }

    for (j in judged) {
        val ply = j.ply
        val before = evals.getOrNull(ply - 1) ?: continue
        val after = evals.getOrNull(ply) ?: continue
        val pf = played(ply) ?: continue
        fun moverPct(e: WhiteEval) = if (j.whiteMoved) e.whiteWinPct() else 100 - e.whiteWinPct()
        fun moverMate(e: WhiteEval) = e.mate?.let { if (j.whiteMoved) it else -it }
        val bestUci = best.getOrNull(ply - 1)
        val isBest = bestUci != null && bestUci.equals(playedUcis[ply], ignoreCase = true)
        val bf = if (isBest) null else featuresOf(positions[ply - 1], bestUci, ply)
        val rf = featuresOf(positions[ply], best.getOrNull(ply), ply + 1)
        val prev = if (ply >= 2) played(ply - 1) else null
        val pctBefore = moverPct(before)
        val pctAfter = moverPct(after)
        val mateBefore = moverMate(before)
        val mateAfter = moverMate(after)

        val slots = Slots().apply {
            put("side", if (j.whiteMoved) "il Bianco" else "il Nero")
            put("opp", if (j.whiteMoved) "il Nero" else "il Bianco")
            put("delside", if (j.whiteMoved) "del Bianco" else "del Nero")
            put("delopp", if (j.whiteMoved) "del Nero" else "del Bianco")
            put("n", ((ply + 1) / 2).toString())
            move("san", j.san)
            move("best", bf?.san)
            move("reply", rf?.san)
        }
        val speech = Speech()
        val interjection = interjectionPool(j.judgement)?.let { picker.pick(it, slots, ply) }?.takeIf { it.isNotBlank() }
        speech.add(picker.pick(headlinePool(j.judgement), slots, ply), slots)

        if (j.judgement.negative) {
            val netLoss = if (rf?.captured != null) pf.materialBefore + rf.materialAfter else 0
            val motif = when {
                mateAfter != null && mateAfter < 0 && (mateBefore == null || mateBefore >= 0) ->
                    if (rf?.mate == true) Motif.ALLOWS_MATE_NOW else Motif.ALLOWS_MATE
                mateBefore != null && mateBefore > 0 && bf != null -> Motif.MISSED_MATE
                rf?.captured != null && (netLoss >= 2 || (netLoss >= 1 && rf.captured == PieceKind.PAWN)) ->
                    if (rf.to == pf.to && pf.piece != PieceKind.PAWN) Motif.HANGS_MOVED else Motif.HANGS
                bf != null && bf.captured != null && bf.winsMaterial && bf.captured.value >= 3 &&
                    bf.materialAfter > bf.materialBefore -> Motif.MISSED_MATERIAL
                bf != null && bf.forkTargets.isNotEmpty() -> Motif.MISSED_FORK
                rf != null && rf.forkTargets.isNotEmpty() -> Motif.ALLOWS_FORK
                j.judgement == MoveJudgement.MISS -> Motif.LET_SLIP
                bf != null && bf.captured != null && bf.winsMaterial && bf.materialAfter > bf.materialBefore -> Motif.MISSED_MATERIAL
                pf.queenEarly -> Motif.QUEEN_EARLY
                pf.kingWalk -> Motif.KING_WALK
                pf.rimKnight -> Motif.RIM_KNIGHT
                pf.weakensKing -> Motif.WEAKENS_KING
                rf != null && rf.check -> Motif.ALLOWS_CHECK
                else -> Motif.GENERIC
            }
            val s = slots.copy()
            when (motif) {
                Motif.ALLOWS_MATE -> mateAfter?.let { s.put("matein", matein(-it)) }
                Motif.MISSED_MATE -> mateBefore?.let { s.put("matein", matein(it)) }
                Motif.HANGS -> s.piece(rf?.captured)
                Motif.HANGS_MOVED -> s.piece(rf?.captured)
                Motif.MISSED_MATERIAL -> s.piece(bf?.captured)
                Motif.MISSED_FORK -> bf?.let { s.put("targets", targetsText(it.forkTargets)) }
                Motif.ALLOWS_FORK -> rf?.let { s.put("targets", targetsText(it.forkTargets)) }
                else -> {}
            }
            // Sintesi: giudizio + problema in una frase, poi la spiegazione.
            speech.add(picker.pick(hintPool(motif), s, ply), s)
            val headlineCount = speech.text.size
            speech.add(picker.pick(whyPool(motif), s, ply), s)

            val bestMentioned = motif in setOf(Motif.MISSED_MATE, Motif.MISSED_MATERIAL, Motif.MISSED_FORK)
            if (bf != null && !bestMentioned) {
                val recapture = prev?.captured != null && prev.to == bf.to
                val (pool, ds) = describe(bf, positions[ply - 1], ply, recapture, mateBefore, slots)
                val d = picker.pick(pool, ds, ply)
                if (d != null) {
                    ds.put("d", render(d, ds.text).replaceFirstChar { it.lowercaseChar() }, render(d, ds.spoken).replaceFirstChar { it.lowercaseChar() })
                    speech.add(picker.pick(P.B_CONNECT, ds, ply), ds)
                } else {
                    speech.add(picker.pick(P.B_PLAIN, slots, ply), slots)
                }
            }

            val catBefore = evalCategory(pctBefore)
            val catAfter = evalCategory(pctAfter)
            val e = slots.copy().apply {
                put("da", P.EVAL_NOUN[catBefore])
                put("a", P.EVAL_NOUN[catAfter])
                put("pct", (pctBefore - pctAfter).roundToInt().coerceAtLeast(1).toString())
            }
            when {
                catAfter != catBefore -> speech.add(picker.pick(P.E_DROP, e, ply), e)
                j.judgement == MoveJudgement.INACCURACY -> speech.add(picker.pick(P.E_SMALL, e, ply), e)
                else -> speech.add(picker.pick(P.E_PCT, e, ply), e)
            }
            out[ply] = build(j, speech, headlineCount, interjection)
        } else {
            val recapture = prev?.captured != null && prev.to == pf.to
            val forced = mateAfter?.takeIf { it > 0 }
            val (pool, ds) = describe(pf, positions[ply - 1], ply, recapture, forced, slots)
            val d = picker.pick(pool, ds, ply)
            if (d != null) {
                ds.put("d", render(d, ds.text).replaceFirstChar { it.lowercaseChar() }, render(d, ds.spoken).replaceFirstChar { it.lowercaseChar() })
                speech.add(picker.pick(P.P_CONNECT, ds, ply), ds)
            }
            if (j.judgement == MoveJudgement.GREAT) speech.add(picker.pick(P.X_ONLY_MOVE, slots, ply), slots)
            val catBefore = evalCategory(pctBefore)
            val catAfter = evalCategory(pctAfter)
            if (catAfter < catBefore) {
                val e = slots.copy().apply {
                    put("daa", P.EVAL_ADJ[catBefore])
                    put("aa", P.EVAL_ADJ[catAfter])
                }
                speech.add(picker.pick(P.E_GAIN, e, ply), e)
            }
            out[ply] = build(j, speech, 1, interjection)
        }
    }

    val (summary, summarySpoken) = summarize(picker, positions, evals, judged)
    val summaryInterjection = picker.pick(P.I_SUMMARY, Slots(), positions.size)
    return GameExplanations(out, summary, summarySpoken, summaryInterjection)
}

/** Spiegazione della mossa migliore per il pulsante accanto ai comandi della scacchiera. */
data class BetterMove(
    val ply: Int,
    val judgement: MoveJudgement,
    val playedSan: String,
    val bestSan: String,
    val lines: List<String>,
    val spoken: String,
)

/**
 * Perché la mossa migliore del motore era meglio di quella giocata alla semimossa [j].ply.
 * Per gli sbagli si riusa il commento completo di [explainGame]; per le mosse buone ma non le
 * migliori si dice cosa faceva la mossa del motore e quanto valeva in più. Null se la mossa
 * giocata era già la migliore.
 */
fun explainBetterMove(
    positions: List<String>,
    sanMoves: List<String>,
    evals: List<WhiteEval?>,
    best: List<String?>,
    judged: List<JudgedMove>,
    j: JudgedMove,
): BetterMove? {
    val ply = j.ply
    val bestUci = best.getOrNull(ply - 1) ?: return null
    val played = playedUci(positions[ply - 1], positions[ply])
    if (bestUci.equals(played, ignoreCase = true)) return null
    val bf = featuresOf(positions[ply - 1], bestUci, ply) ?: return null
    if (j.judgement.negative) {
        val ex = explainGame(positions, sanMoves, evals, best, judged).moves[ply] ?: return null
        return BetterMove(ply, j.judgement, j.san, bf.san, listOf(ex.headline) + ex.details, ex.spoken)
    }
    val before = evals.getOrNull(ply - 1) ?: return null
    val after = evals.getOrNull(ply) ?: return null
    fun moverPct(e: WhiteEval) = if (j.whiteMoved) e.whiteWinPct() else 100 - e.whiteWinPct()
    val pb = moverPct(before).roundToInt()
    val pp = moverPct(after).roundToInt().coerceAtMost(pb)
    val picker = Picker(positions.lastOrNull()?.hashCode()?.plus(ply) ?: ply)
    val slots = Slots().apply {
        put("side", if (j.whiteMoved) "il Bianco" else "il Nero")
        put("delside", if (j.whiteMoved) "del Bianco" else "del Nero")
        put("n", ((ply + 1) / 2).toString())
        move("san", j.san)
        move("best", bf.san)
        put("pb", pb.toString())
        put("pp", pp.toString())
    }
    val speech = Speech()
    speech.add(picker.pick(P.BM_INTRO, slots, ply), slots)
    val prev = if (ply >= 2) featuresOf(positions[ply - 2], playedUci(positions[ply - 2], positions[ply - 1]), ply - 1) else null
    val recapture = prev?.captured != null && prev.to == bf.to
    val mateBefore = before.mate?.let { if (j.whiteMoved) it else -it }
    val (pool, ds) = describe(bf, positions[ply - 1], ply, recapture, mateBefore, slots)
    val d = picker.pick(pool, ds, ply)
    if (d != null) {
        ds.put("d", render(d, ds.text).replaceFirstChar { it.lowercaseChar() }, render(d, ds.spoken).replaceFirstChar { it.lowercaseChar() })
        speech.add(picker.pick(P.B_CONNECT, ds, ply), ds)
    } else {
        speech.add(picker.pick(P.B_PLAIN, slots, ply), slots)
    }
    speech.add(picker.pick(if (pb - pp <= 1) P.BM_TINY else P.BM_EVAL, slots, ply), slots)
    return BetterMove(ply, j.judgement, j.san, bf.san, speech.text, speech.voice.joinToString(" "))
}

private fun interjectionPool(j: MoveJudgement) = when (j) {
    MoveJudgement.BLUNDER -> P.I_BLUNDER
    MoveJudgement.MISTAKE -> P.I_MISTAKE
    MoveJudgement.INACCURACY -> P.I_INACCURACY
    MoveJudgement.MISS -> P.I_MISS
    MoveJudgement.GREAT -> P.I_GREAT
    MoveJudgement.BEST -> P.I_BEST
    MoveJudgement.EXCELLENT, MoveJudgement.GOOD -> null
}

private fun build(j: JudgedMove, speech: Speech, headlineCount: Int, interjection: String?) = MoveExplanation(
    ply = j.ply,
    judgement = j.judgement,
    headline = speech.text.take(headlineCount).joinToString(" "),
    details = speech.text.drop(headlineCount),
    spoken = speech.voice.joinToString(" "),
    interjection = interjection,
)

private fun summarize(
    picker: Picker,
    positions: List<String>,
    evals: List<WhiteEval?>,
    judged: List<JudgedMove>,
): Pair<List<String>, String> {
    val speech = Speech()
    val base = Slots()
    speech.add(picker.pick(P.S_INTRO, base, 0), base)
    for (white in listOf(true, false)) {
        val mine = judged.filter { it.whiteMoved == white }
        if (mine.isEmpty()) continue
        val s = Slots().apply {
            put("side", if (white) "il Bianco" else "il Nero")
            put("delside", if (white) "del Bianco" else "del Nero")
        }
        val accuracies = mine.mapNotNull { j ->
            val b = evals.getOrNull(j.ply - 1) ?: return@mapNotNull null
            val a = evals.getOrNull(j.ply) ?: return@mapNotNull null
            val loss = (if (white) b.whiteWinPct() - a.whiteWinPct() else a.whiteWinPct() - b.whiteWinPct()).coerceAtLeast(0.0)
            (103.1668 * exp(-0.04354 * loss) - 3.1669).coerceIn(0.0, 100.0)
        }
        val counts = mine.filter { it.judgement.negative }.groupingBy { it.judgement }.eachCount()
        val errs = listOf(MoveJudgement.BLUNDER, MoveJudgement.MISTAKE, MoveJudgement.MISS, MoveJudgement.INACCURACY)
            .mapNotNull { k -> counts[k]?.let { k.count(it) } }
        if (accuracies.isNotEmpty()) {
            val errText = when {
                errs.isEmpty() -> ""
                errs.size == 1 -> ", con ${errs[0]}"
                else -> ", con " + errs.dropLast(1).joinToString(", ") + " e " + errs.last()
            }
            s.put("acc", accuracies.average().roundToInt().toString())
            s.put("errs", errText)
            speech.add(picker.pick(P.S_SIDE, s, if (white) 1 else 2), s)
        }
        if (counts.isEmpty()) speech.add(picker.pick(P.S_CLEAN, s, if (white) 3 else 4), s)
    }
    // Momento decisivo: la mossa che ha fatto perdere di più a chi l'ha giocata.
    val worst = judged.filter { it.judgement.negative }.maxByOrNull { j ->
        val b = evals.getOrNull(j.ply - 1)?.whiteWinPct() ?: 50.0
        val a = evals.getOrNull(j.ply)?.whiteWinPct() ?: 50.0
        if (j.whiteMoved) b - a else a - b
    }
    if (worst != null && worst.judgement in setOf(MoveJudgement.BLUNDER, MoveJudgement.MISS, MoveJudgement.MISTAKE)) {
        val s = Slots().apply {
            put("n", ((worst.ply + 1) / 2).toString())
            put("delside", if (worst.whiteMoved) "del Bianco" else "del Nero")
            move("san", worst.san)
        }
        speech.add(picker.pick(P.S_DECISIVE, s, 5), s)
    }
    speech.add(picker.pick(P.S_TIP, base, 6), base)
    return speech.text to speech.voice.joinToString(" ")
}
