package org.chessora.app.ui.analysis

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

/** Tono del commento: decide come viene detta la prima frase. */
enum class VoiceMood {
    /** Errori gravi, errori, occasioni mancate: più acuto e più rapido, allarmato. */
    ALARM,
    /** Imprecisioni: appena più marcato del normale. */
    CAUTION,
    /** Mosse grandi e migliori: entusiasta. */
    PRAISE,
    /** Mosse buone, riassunto: tranquillo ma vivo. */
    CALM,
    ;

    companion object {
        fun of(j: MoveJudgement) = when (j) {
            MoveJudgement.BLUNDER, MoveJudgement.MISTAKE, MoveJudgement.MISS -> ALARM
            MoveJudgement.INACCURACY -> CAUTION
            MoveJudgement.GREAT, MoveJudgement.BEST -> PRAISE
            MoveJudgement.EXCELLENT, MoveJudgement.GOOD -> CALM
        }
    }
}

/**
 * Lettura a voce del commento alle mosse con la sintesi vocale del telefono, in italiano.
 *
 * [male] sceglie una voce maschile o femminile tra quelle installate. Se il motore predefinito
 * non ne ha una del genere richiesto (es. Samsung con la sola voce femminile) si prova il motore
 * di Google; se neanche lì c'è, si cambia il tono della voce disponibile. Con [online] si
 * preferiscono le voci di rete di Google (più naturali) quando c'è connessione.
 *
 * Con [expressive] il testo non viene letto tutto di fila: ogni frase è una richiesta a sé, con
 * tono e velocità propri (esclamazione iniziale più acuta, sintesi con l'emozione della mossa,
 * spiegazione più calma, chiusura con cadenza discendente) e brevi pause tra le frasi.
 */
class MoveVoice(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var engine: String? = null
    private var ready = false
    private var pending: (() -> Unit)? = null
    private var triedFallback = false
    /** Cresce a ogni motore aperto: le risposte di un motore già sostituito si ignorano. */
    private var generations = 0
    /** Tono di base: 1 con una voce del genere giusto, diverso se si simula il genere. */
    private var basePitch = 1f

    var male: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            triedFallback = false
            if (ready) runCatching { applyVoice() }
        }
    var online: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            if (ready) runCatching { applyVoice() }
        }
    var expressive: Boolean = true
    /** Velocità di lettura, 1 = normale. */
    var rate: Float = 1.05f

    init {
        open(null)
    }

    private fun open(enginePackage: String?) {
        ready = false
        tts?.runCatching { stop(); shutdown() }
        engine = enginePackage
        val generation = ++generations
        val listener = TextToSpeech.OnInitListener { status ->
            if (generation != generations) return@OnInitListener // motore già sostituito
            if (status != TextToSpeech.SUCCESS) {
                if (enginePackage != null) open(null)
                return@OnInitListener
            }
            ready = true
            runCatching { applyVoice() }.onFailure { Log.w("MoveVoice", "Scelta della voce non riuscita", it) }
            if (!ready) return@OnInitListener // passato a un altro motore: il testo resta in attesa
            pending?.invoke()
            pending = null
        }
        tts = runCatching {
            if (enginePackage == null) TextToSpeech(appContext, listener) else TextToSpeech(appContext, listener, enginePackage)
        }.onFailure { Log.w("MoveVoice", "Sintesi vocale non disponibile", it) }.getOrNull()
    }

    private fun isOnline(): Boolean = runCatching {
        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }.getOrDefault(false)

    private fun applyVoice() {
        val t = tts ?: return
        runCatching { t.language = Locale.ITALY }
        val italian = runCatching { t.voices }.getOrNull().orEmpty()
            .filter { it.locale.language == "it" && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
        Log.d("MoveVoice", "Motore ${t.defaultEngine}/${engine ?: "predefinito"}, voci: " + italian.joinToString { "${it.name}(${genderOf(it)})" })
        val preferNetwork = online && isOnline()
        val pick = italian
            .filter { genderOf(it) == male }
            .sortedWith(
                compareBy<Voice> { if (preferNetwork) !it.isNetworkConnectionRequired else it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality },
            )
            .firstOrNull()
        if (pick != null) {
            runCatching { t.voice = pick }
            basePitch = 1f
            Log.d("MoveVoice", "Voce scelta: ${pick.name}")
            return
        }
        // Nessuna voce del genere richiesto: si prova una volta il motore di Google.
        if (!triedFallback && engine != GOOGLE_TTS && runCatching { t.engines.any { it.name == GOOGLE_TTS } }.getOrDefault(false)) {
            triedFallback = true
            open(GOOGLE_TTS)
            return
        }
        basePitch = if (male) 0.75f else 1.1f
    }

    /** true = maschile, false = femminile, null = non si sa. */
    private fun genderOf(v: Voice): Boolean? {
        val name = v.name.lowercase()
        val features = v.features.orEmpty().joinToString(" ").lowercase()
        return when {
            "female" in name || "female" in features -> false
            Regex("(^|[^a-z])male").containsMatchIn(name) || Regex("(^|[^a-z])male").containsMatchIn(features) -> true
            // Google: it-it-x-itc/itd = maschili, ita/itb/kda = femminili.
            Regex("-it[cd]-").containsMatchIn(name) -> true
            Regex("-it[ab]-|-kda-").containsMatchIn(name) -> false
            // Samsung: ...SMTm00 = maschile, ...SMTf00 = femminile.
            Regex("smtm\\d").containsMatchIn(name) -> true
            Regex("smtf\\d").containsMatchIn(name) -> false
            else -> null
        }
    }

    /** Legge [text] (preceduto dall'esclamazione [interjection], se c'è) con il tono [mood]. */
    fun speak(text: String, mood: VoiceMood = VoiceMood.CALM, interjection: String? = null) {
        val job = { speakNow(text, mood, interjection) }
        if (!ready) {
            pending = job
            return
        }
        job()
    }

    private data class Segment(val text: String, val pitch: Float, val rate: Float, val pauseAfterMs: Long)

    private fun segments(text: String, mood: VoiceMood, interjection: String?): List<Segment> {
        val sentences = text.split(SENTENCE).map { it.trim() }.filter { it.isNotEmpty() }
        if (!expressive) {
            val all = listOfNotNull(interjection?.takeIf { it.isNotBlank() }) + sentences
            return listOf(Segment(all.joinToString(" "), 1f, 1f, 0))
        }
        val out = mutableListOf<Segment>()
        if (!interjection.isNullOrBlank()) {
            val p = when (mood) {
                VoiceMood.ALARM -> 1.22f
                VoiceMood.PRAISE -> 1.25f
                VoiceMood.CAUTION -> 1.1f
                VoiceMood.CALM -> 1.12f
            }
            out += Segment(interjection, p, 0.95f, 160)
        }
        sentences.forEachIndexed { i, s ->
            val last = i == sentences.lastIndex && sentences.size > 2
            out += when {
                // Sintesi: porta l'emozione della mossa.
                i == 0 -> when (mood) {
                    VoiceMood.ALARM -> Segment(s, 1.12f, 1.1f, 320)
                    VoiceMood.PRAISE -> Segment(s, 1.15f, 1.08f, 300)
                    VoiceMood.CAUTION -> Segment(s, 1.05f, 1.03f, 280)
                    VoiceMood.CALM -> Segment(s, 1.04f, 1.04f, 260)
                }
                // Chiusura (valutazione): più bassa e posata.
                last -> Segment(s, 0.94f, 0.97f, 0)
                // Spiegazione: leggera alternanza di tono per non essere monotona.
                else -> Segment(s, if (i % 2 == 1) 1.0f else 0.97f, if (s.length > 90) 1.04f else 1.0f, 220)
            }
        }
        return out
    }

    private fun speakNow(text: String, mood: VoiceMood, interjection: String?) {
        val t = tts ?: return
        runCatching {
            t.stop()
            var first = true
            segments(text, mood, interjection).forEachIndexed { i, seg ->
                t.setPitch((basePitch * seg.pitch).coerceIn(0.5f, 2f))
                t.setSpeechRate((rate * seg.rate).coerceIn(0.5f, 2.5f))
                t.speak(seg.text, if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "chessora-move-$i")
                first = false
                if (seg.pauseAfterMs > 0) t.playSilentUtterance(seg.pauseAfterMs, TextToSpeech.QUEUE_ADD, "chessora-pause-$i")
            }
            t.setPitch(basePitch)
            t.setSpeechRate(rate)
        }.onFailure { Log.w("MoveVoice", "Lettura non riuscita", it) }
    }

    fun stop() {
        pending = null
        if (ready) runCatching { tts?.stop() }
    }

    fun shutdown() {
        pending = null
        tts?.runCatching { stop(); shutdown() }
        tts = null
    }

    private companion object {
        const val GOOGLE_TTS = "com.google.android.tts"
        val SENTENCE = Regex("(?<=[.!?…])\\s+")
    }
}
