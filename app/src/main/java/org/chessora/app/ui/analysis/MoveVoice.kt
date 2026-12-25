package org.chessora.app.ui.analysis

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

/**
 * Lettura a voce del commento alle mosse con la sintesi vocale del telefono, in italiano.
 * [male] sceglie una voce maschile o femminile tra quelle installate; se il motore non
 * permette di distinguerle si cambia il tono della voce predefinita.
 */
class MoveVoice(context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pending: String? = null

    var male: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (ready) applyVoice()
        }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        ready = true
        applyVoice()
        pending?.let { speak(it) }
        pending = null
    }

    private fun applyVoice() {
        runCatching { tts.language = Locale.ITALY }
        val italian = runCatching { tts.voices }.getOrNull().orEmpty()
            .filter { it.locale.language == "it" && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
        Log.d("MoveVoice", "Voci italiane: " + italian.joinToString { "${it.name}(${genderOf(it)})" })
        val pick = italian
            .filter { genderOf(it) == male }
            .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality })
            .firstOrNull()
        if (pick != null) {
            tts.voice = pick
            tts.setPitch(1f)
        } else {
            tts.setPitch(if (male) 0.78f else 1.12f)
        }
        tts.setSpeechRate(1.0f)
    }

    /** true = maschile, false = femminile, null = non si sa. */
    private fun genderOf(v: Voice): Boolean? {
        val name = v.name.lowercase()
        val features = v.features.orEmpty().joinToString(" ").lowercase()
        return when {
            "female" in name || "female" in features -> false
            Regex("\\bmale\\b|#male|_male|-male").containsMatchIn(name) || Regex("\\bmale\\b").containsMatchIn(features) -> true
            // Google: it-it-x-itb/ita = femminili, itc/itd = maschili.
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
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "chessora-move")
    }

    fun stop() {
        pending = null
        if (ready) tts.stop()
    }

    fun shutdown() {
        pending = null
        runCatching { tts.stop(); tts.shutdown() }
    }
}
