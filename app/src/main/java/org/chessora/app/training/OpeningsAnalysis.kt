package org.chessora.app.training

import org.chessora.app.ui.analysis.playedUci
import org.chessora.app.ui.chessboard.ChessPositions

/** Una scelta abituale del socio in una posizione d'apertura. */
data class MoveChoice(
    val san: String,
    val uci: String?,
    val count: Int,
    /** Punteggio medio nelle partite con questa mossa (1 = vittoria, 0,5 = patta). */
    val score: Double?,
    /** Punti percentuali medi di probabilità di vittoria persi con questa mossa. */
    val avgLoss: Double,
)

/** Posizione d'apertura in cui il socio sceglie spesso una mossa che il motore non approva. */
data class OpeningIssue(
    val color: String,
    val fen: String,
    /** Mosse che portano alla posizione, in notazione numerata ("1. e4 c5 2. Nf3 d6"). */
    val line: String,
    val ply: Int,
    val occurrences: Int,
    val usual: MoveChoice,
    val bestUci: String,
    val bestSan: String,
)

/** Linea d'apertura (prime mosse) giocata dal socio con un colore. */
data class RepertoireLine(
    val color: String,
    val line: String,
    val games: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val avgAccuracy: Double?,
    val openingName: String?,
)

data class OpeningsReport(val issues: List<OpeningIssue>, val lines: List<RepertoireLine>, val gamesUsed: Int)

/**
 * Repertorio reale ricavato dalle partite analizzate: per ogni posizione d'apertura (prime
 * [MAX_PLY] semimosse) in cui tocca al socio, quali mosse gioca, con che risultati e quanto
 * perdono secondo il motore. Le "correzioni" sono le posizioni in cui la mossa abituale perde
 * in media almeno [ISSUE_LOSS] punti percentuali e il motore ne indica un'altra.
 */
object OpeningsAnalysis {
    private const val MAX_PLY = 24
    private const val LINE_PLIES = 6
    private const val ISSUE_LOSS = 6.0

    private class Acc(val color: String, val fen: String, val line: String, val ply: Int) {
        var occurrences = 0
        val moves = mutableMapOf<String, MutableList<Pair<Double, Double?>>>() // san -> (loss, score)
        val uci = mutableMapOf<String, String?>()
        val best = mutableMapOf<String, Int>()
    }

    fun build(games: List<AnalyzedGame>): OpeningsReport {
        val accs = mutableMapOf<String, Acc>()
        val lineGroups = mutableMapOf<Pair<String, String>, MutableList<AnalyzedGame>>()
        for (g in games) {
            val positions = ChessPositions.fromMoves(g.san.take(MAX_PLY + 1).joinToString(" "))
            if (positions.size < 2) continue
            val iAmWhite = g.myColor == "white"
            val score = when (g.result) { "win" -> 1.0; "draw" -> 0.5; "loss" -> 0.0; else -> null }
            lineGroups.getOrPut(g.myColor to numbered(g.san.take(LINE_PLIES))) { mutableListOf() } += g
            for (i in 0 until minOf(MAX_PLY, g.san.size, positions.size - 1)) {
                val whiteToMove = i % 2 == 0
                if (whiteToMove != iAmWhite) continue
                val fen = positions[i]
                val key = fen.split(" ").take(4).joinToString(" ")
                val acc = accs.getOrPut(key) { Acc(g.myColor, fen, numbered(g.san.take(i)), i + 1) }
                val before = g.evalAt(i) ?: continue
                val after = g.evalAt(i + 1) ?: continue
                fun mover(e: org.chessora.app.ui.analysis.WhiteEval) = if (iAmWhite) e.whiteWinPct() else 100 - e.whiteWinPct()
                val loss = (mover(before) - mover(after)).coerceAtLeast(0.0)
                acc.occurrences++
                val san = g.san[i]
                acc.moves.getOrPut(san) { mutableListOf() } += loss to score
                if (san !in acc.uci) acc.uci[san] = playedUci(fen, positions[i + 1])
                g.best.getOrNull(i)?.let { acc.best[it] = (acc.best[it] ?: 0) + 1 }
            }
        }

        val minOccurrences = if (games.size >= 15) 2 else 1
        val issues = accs.values.mapNotNull { a ->
            if (a.occurrences < minOccurrences) return@mapNotNull null
            val (san, results) = a.moves.maxByOrNull { it.value.size } ?: return@mapNotNull null
            val avgLoss = results.map { it.first }.average()
            if (avgLoss < ISSUE_LOSS) return@mapNotNull null
            val bestUci = a.best.maxByOrNull { it.value }?.key ?: return@mapNotNull null
            val usualUci = a.uci[san]
            if (usualUci != null && usualUci.equals(bestUci, ignoreCase = true)) return@mapNotNull null
            val scores = results.mapNotNull { it.second }
            OpeningIssue(
                color = a.color, fen = a.fen, line = a.line, ply = a.ply, occurrences = a.occurrences,
                usual = MoveChoice(san, usualUci, results.size, scores.takeIf { it.isNotEmpty() }?.average(), avgLoss),
                bestUci = bestUci,
                bestSan = GameAnalyzer.sanOf(a.fen, bestUci) ?: bestUci,
            )
        }.sortedByDescending { it.usual.count * it.usual.avgLoss }.take(20)

        val lines = lineGroups.map { (k, list) ->
            RepertoireLine(
                color = k.first,
                line = k.second,
                games = list.size,
                wins = list.count { it.result == "win" },
                draws = list.count { it.result == "draw" },
                losses = list.count { it.result == "loss" },
                avgAccuracy = list.mapNotNull { it.accuracy }.takeIf { it.isNotEmpty() }?.average(),
                openingName = list.mapNotNull { it.openingName }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
            )
        }.sortedByDescending { it.games }

        return OpeningsReport(issues, lines, games.size)
    }

    /** "1. e4 c5 2. Nf3" dalle mosse SAN dalla posizione iniziale. */
    fun numbered(san: List<String>): String = buildString {
        san.forEachIndexed { i, m ->
            if (i > 0) append(' ')
            if (i % 2 == 0) append("${i / 2 + 1}. ")
            append(m)
        }
    }
}
