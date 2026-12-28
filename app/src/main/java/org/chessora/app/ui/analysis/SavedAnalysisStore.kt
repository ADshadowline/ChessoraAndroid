package org.chessora.app.ui.analysis

import android.content.Context
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.chessora.app.training.TrainingStore

/**
 * Analisi della partita intera fatta a mano ("Analisi computer" → Partita intera), salvata sul
 * telefono per non doverla rifare quando si riapre la partita. Una per partita, riconosciuta
 * dalla sequenza delle posizioni ([fingerprint]); un'analisi nuova sostituisce la precedente.
 */
@Serializable
data class SavedAnalysis(
    val fingerprint: String,
    val analyzedAt: Long,
    val byDepth: Boolean,
    val depth: Int,
    val seconds: Int,
    val threads: Int,
    val hashMb: Int,
    /** Linee per posizione (2 = si riconoscono le mosse "Grande"). */
    val lines: Int,
    /** Profondità media realmente raggiunta. */
    val avgDepth: Double,
    val msPerPosition: Double,
    val evalCp: List<Int?>,
    val evalMate: List<Int?>,
    val best: List<String?>,
    val secondCp: List<Int?>,
    val secondMate: List<Int?>,
)

/** Analisi trovata per la partita aperta: da dove viene e quanto è buona. */
data class LoadedAnalysis(
    /** true = fatta a mano qui; false = dall'analisi automatica in background (Allenamento). */
    val manual: Boolean,
    val analyzedAt: Long,
    val avgDepth: Double,
    val lines: Int,
    /** Descrizione dei parametri: "profondità 18", "2 s per posizione, 4 processori". */
    val params: String,
    val threads: Int,
    val evals: List<WhiteEval?>,
    val best: List<String?>,
    val second: List<WhiteEval?>,
) {
    val score: Int get() = AnalysisQuality.score(avgDepth, lines)
}

object SavedAnalysisStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private const val MAX_FILES = 400

    private fun dir(context: Context) = File(context.filesDir, "analysis")

    /** Impronta della partita: posizione dei pezzi e tratto di ogni posizione, in ordine. */
    fun fingerprint(positions: List<String>): String {
        val text = positions.joinToString("|") { it.split(' ').take(2).joinToString(" ") }
        return MessageDigest.getInstance("SHA-1").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    suspend fun save(context: Context, a: SavedAnalysis) = withContext(Dispatchers.IO) {
        runCatching {
            val d = dir(context).apply { mkdirs() }
            val tmp = File(d, "${a.fingerprint}.tmp")
            tmp.writeText(json.encodeToString(SavedAnalysis.serializer(), a))
            val f = File(d, "${a.fingerprint}.json")
            if (!tmp.renameTo(f)) {
                f.delete()
                tmp.renameTo(f)
            }
            // Si tengono le più recenti.
            d.listFiles { x -> x.extension == "json" }?.sortedByDescending { it.lastModified() }
                ?.drop(MAX_FILES)?.forEach { it.delete() }
        }
    }

    private fun loadManual(context: Context, fingerprint: String): SavedAnalysis? {
        val f = File(dir(context), "$fingerprint.json")
        if (!f.isFile) return null
        return runCatching { json.decodeFromString(SavedAnalysis.serializer(), f.readText()) }.getOrNull()
    }

    private fun normalize(san: String) = san.filter { it !in "+#!?" }

    /**
     * Analisi migliore disponibile per la partita: quella fatta a mano oppure quella
     * dell'analisi automatica in background (stesse mosse), scegliendo la più profonda.
     */
    suspend fun find(context: Context, positions: List<String>, sanMoves: List<String>): LoadedAnalysis? = withContext(Dispatchers.IO) {
        if (positions.size < 2) return@withContext null
        val manual = loadManual(context, fingerprint(positions))
            ?.takeIf { it.evalCp.size == positions.size }
            ?.let { a ->
                LoadedAnalysis(
                    manual = true,
                    analyzedAt = a.analyzedAt,
                    avgDepth = a.avgDepth,
                    lines = a.lines,
                    params = (if (a.byDepth) "profondità ${a.depth}" else "${a.seconds} s per posizione") +
                        ", ${a.threads} processor${if (a.threads == 1) "e" else "i"}, hash ${a.hashMb} MB",
                    threads = a.threads,
                    evals = a.evalCp.indices.map { i -> evalOf(a.evalCp[i], a.evalMate.getOrNull(i)) },
                    best = a.best,
                    second = a.secondCp.indices.map { i -> evalOf(a.secondCp[i], a.secondMate.getOrNull(i)) },
                )
            }
        val wanted = sanMoves.map(::normalize)
        val background = runCatching { TrainingStore.load(context) }.getOrNull()?.games
            ?.firstOrNull { g -> g.san.size == wanted.size && g.evalCp.size == positions.size && g.san.map(::normalize) == wanted }
            ?.let { g ->
                LoadedAnalysis(
                    manual = false,
                    analyzedAt = g.analyzedAt,
                    avgDepth = g.depth.toDouble(),
                    lines = 1,
                    params = "analisi automatica, profondità ${g.depth}",
                    threads = 2,
                    evals = g.evalCp.indices.map { i -> evalOf(g.evalCp[i], g.evalMate.getOrNull(i)) },
                    best = g.best,
                    second = emptyList(),
                )
            }
        listOfNotNull(manual, background).maxByOrNull { it.score }
    }

    private fun evalOf(cp: Int?, mate: Int?): WhiteEval? = when {
        mate != null -> WhiteEval(null, mate)
        cp != null -> WhiteEval(cp / 100.0, null)
        else -> null
    }
}
