package org.chessora.app.ui.analysis

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

/**
 * Lettura a voce del commento alle mosse con la sintesi vocale del telefono, in italiano.
 * [male] sceglie una voce maschile o femminile tra quelle installate. Se il motore predefinito
 * non ne ha una del genere richiesto (es. Samsung con la sola voce femminile) si prova il motore
 * di Google; se neanche lì c'è, si cambia il tono della voce disponibile.
 */
class MoveVoice(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var engine: String? = null
    private var ready = false
    private var pending: String? = null
    private var triedFallback = false
    /** Cresce a ogni motore aperto: le risposte di un motore già sostituito si ignorano. */
    private var generations = 0

    var male: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            triedFallback = false
            if (ready) runCatching { applyVoice() }
        }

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
            pending?.let { speakNow(it) }
            pending = null
        }
        tts = runCatching {
            if (enginePackage == null) TextToSpeech(appContext, listener) else TextToSpeech(appContext, listener, enginePackage)
        }.onFailure { Log.w("MoveVoice", "Sintesi vocale non disponibile", it) }.getOrNull()
    }

    private fun applyVoice() {
        val t = tts ?: return
        runCatching { t.language = Locale.ITALY }
        val italian = runCatching { t.voices }.getOrNull().orEmpty()
            .filter { it.locale.language == "it" && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
        Log.d("MoveVoice", "Motore ${t.defaultEngine}/${engine ?: "predefinito"}, voci: " + italian.joinToString { "${it.name}(${genderOf(it)})" })
        val pick = italian
            .filter { genderOf(it) == male }
            .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality })
            .firstOrNull()
        if (pick != null) {
            runCatching { t.voice = pick }
            t.setPitch(1f)
            return
        }
        // Nessuna voce del genere richiesto: si prova una volta il motore di Google.
        if (!triedFallback && engine != GOOGLE_TTS && runCatching { t.engines.any { it.name == GOOGLE_TTS } }.getOrDefault(false)) {
            triedFallback = true
            open(GOOGLE_TTS)
            return
        }
        t.setPitch(if (male) 0.75f else 1.1f)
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

    fun speak(text: String) {
        if (!ready) {
            pending = text
            return
        }
        speakNow(text)
    }

    private fun speakNow(text: String) {
        runCatching { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "chessora-move") }
            .onFailure { Log.w("MoveVoice", "Lettura non riuscita", it) }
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
    }
}
