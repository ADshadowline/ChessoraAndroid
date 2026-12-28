package org.chessora.app.ui.analysis

import android.content.Context
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Indice di qualità di un'analisi del motore, da 0 a 100.
 *
 * Conta soprattutto la profondità realmente raggiunta (media sulle posizioni): ogni semimossa in
 * più vede più lontano, ma con rendimento decrescente, per cui l'indice cresce in fretta fino a
 * 16-18 e poi sempre più piano (100 × (1 − e^(−(p−4)/10))). Con una sola linea per posizione
 * (analisi in background) non si riconoscono le mosse "Grande": −5 punti.
 *
 *  profondità  8 → 33 · 12 → 55 · 16 → 70 · 18 → 75 · 20 → 80 · 24 → 86 · 30 → 93
 */
object AnalysisQuality {
    /** Fattore di ramificazione effettivo di Stockfish: ogni semimossa costa circa 1,6 volte il
     * tempo della precedente (raddoppiare il tempo ≈ +1,5 semimosse). */
    private const val EBF = 1.6
    private const val MAX_DEPTH = 30

    data class Level(val label: String, val min: Int)

    val LEVELS = listOf(
        Level("Rapida", 0),
        Level("Base", 45),
        Level("Buona", 62),
        Level("Approfondita", 75),
        Level("Eccellente", 85),
    )

    fun score(avgDepth: Double, lines: Int): Int {
        val base = 100 * (1 - exp(-(avgDepth - 4) / 10))
        val penalty = if (lines < 2) 5 else 0
        return (base - penalty).roundToInt().coerceIn(0, 100)
    }

    fun level(score: Int): Level = LEVELS.last { score >= it.min }

    /** Profondità (media) che serve per arrivare a [score] con [lines] linee. */
    fun depthFor(score: Int, lines: Int = 2): Int {
        val target = (score + if (lines < 2) 5 else 0).coerceAtMost(99) / 100.0
        return (4 - 10 * ln(1 - target)).let { kotlin.math.ceil(it).toInt() }.coerceIn(8, MAX_DEPTH)
    }

    /* -------------------------------------------------- velocità del telefono (taratura) */

    private const val PREFS = "engine_analysis"

    /** Ultima misura: profondità media raggiunta, millisecondi per posizione, processori usati. */
    data class Speed(val depth: Double, val msPerPosition: Double, val threads: Int)

    fun saveSpeed(context: Context, s: Speed) {
        if (s.msPerPosition <= 0 || s.depth <= 0) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat("speedDepth", s.depth.toFloat())
            .putFloat("speedMs", s.msPerPosition.toFloat())
            .putInt("speedThreads", s.threads)
            .apply()
    }

    fun loadSpeed(context: Context): Speed {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Senza misure: telefono medio, profondità 16 in circa 1,2 s con 2 processori.
        return Speed(
            p.getFloat("speedDepth", 16f).toDouble(),
            p.getFloat("speedMs", 1200f).toDouble(),
            p.getInt("speedThreads", 2),
        )
    }

    /** Peso dei processori: il secondo, il terzo… rendono sempre un po' meno del primo. */
    private fun power(threads: Int) = threads.coerceAtLeast(1).toDouble().pow(0.8)

    /** Profondità che si raggiunge con i parametri scelti (con il tempo è una stima). */
    fun expectedDepth(context: Context, s: AnalysisSettings): Double {
        if (s.byDepth) return s.depth.toDouble()
        val sp = loadSpeed(context)
        val ratio = (s.seconds * 1000.0 * power(s.threads)) / (sp.msPerPosition * power(sp.threads))
        return (sp.depth + log2(ratio) / log2(EBF)).coerceIn(6.0, 40.0)
    }

    /** Millisecondi per posizione stimati con i parametri scelti. */
    fun expectedMsPerPosition(context: Context, s: AnalysisSettings): Double {
        if (!s.byDepth) return s.seconds * 1000.0
        val sp = loadSpeed(context)
        return sp.msPerPosition * EBF.pow(s.depth - sp.depth) * power(sp.threads) / power(s.threads)
    }

    /** Secondi per posizione che servono per [depth] con [threads] processori. */
    fun secondsFor(context: Context, depth: Int, threads: Int): Int {
        val sp = loadSpeed(context)
        val ms = sp.msPerPosition * EBF.pow(depth - sp.depth) * power(sp.threads) / power(threads)
        return kotlin.math.ceil(ms / 1000).toInt().coerceIn(1, 60)
    }

    /** "circa 40 s", "circa 3 min", "circa 1 h 10 min". */
    fun durationText(ms: Double): String {
        val sec = (ms / 1000).roundToInt()
        return when {
            sec < 60 -> "circa ${sec.coerceAtLeast(1)} s"
            sec < 3600 -> "circa ${(sec + 30) / 60} min"
            else -> "circa ${sec / 3600} h ${(sec % 3600) / 60} min"
        }
    }

    /**
     * Consiglio per rifare meglio un'analisi già fatta con qualità [current]: la profondità che
     * porta al livello successivo (almeno +3 semimosse), i secondi equivalenti e quanto più a
     * lungo durerà rispetto a prima.
     */
    data class Advice(val targetScore: Int, val depth: Int, val seconds: Int, val slowdown: Double)

    fun advice(context: Context, current: Int, currentDepth: Double, threads: Int): Advice? {
        if (currentDepth >= MAX_DEPTH) return null
        val next = LEVELS.firstOrNull { it.min > current }?.min ?: (current + 4).coerceAtMost(97)
        val depth = maxOf(depthFor(next), (currentDepth + 3).roundToInt()).coerceAtMost(MAX_DEPTH)
        if (depth <= currentDepth) return null
        return Advice(
            targetScore = score(depth.toDouble(), 2),
            depth = depth,
            seconds = secondsFor(context, depth, threads),
            slowdown = EBF.pow(depth - currentDepth),
        )
    }
}
