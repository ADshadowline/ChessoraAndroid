package org.chessora.app.training

import android.content.Context
import java.util.Calendar

/** Quando il motore può lavorare in background. */
enum class AnalysisSchedule(val label: String, val description: String) {
    NIGHT("Solo di notte", "Dalle 23 alle 7: il telefono di solito è in carica e inutilizzato."),
    ALWAYS("Tutto il giorno", "Appena ci sono partite nuove e le condizioni scelte sono rispettate."),
    CUSTOM("Fasce orarie", "Solo nelle fasce che scegli tu."),
}

/** Profondità dell'analisi in background. */
enum class AnalysisDepth(val label: String, val depth: Int, val description: String) {
    QUICK("Rapida", 12, "Più partite in meno tempo, giudizi meno precisi."),
    NORMAL("Normale", 16, "Buon equilibrio tra precisione e batteria."),
    DEEP("Approfondita", 20, "Più precisa, ma molto più lenta."),
}

/** Fascia oraria [startHour, endHour) - se end <= start attraversa la mezzanotte. */
data class TimeSlot(val startHour: Int, val endHour: Int) {
    fun contains(hour: Int): Boolean =
        if (startHour == endHour) true
        else if (startHour < endHour) hour in startHour until endHour
        else hour >= startHour || hour < endHour

    fun label() = "%02d:00 – %02d:00".format(startHour, endHour)

    fun encode() = "$startHour-$endHour"

    companion object {
        fun decode(s: String): TimeSlot? = s.split('-').takeIf { it.size == 2 }?.let { p ->
            val a = p[0].toIntOrNull() ?: return null
            val b = p[1].toIntOrNull() ?: return null
            if (a in 0..23 && b in 0..24) TimeSlot(a, b % 24) else null
        }
    }
}

/** Impostazioni "Motore e analisi" (SharedPreferences, lette anche dal lavoro in background). */
data class TrainingSettings(
    val enabled: Boolean = false,
    val schedule: AnalysisSchedule = AnalysisSchedule.NIGHT,
    val slots: List<TimeSlot> = listOf(TimeSlot(13, 15), TimeSlot(22, 7)),
    val requireCharging: Boolean = true,
    val wifiOnly: Boolean = true,
    val depth: AnalysisDepth = AnalysisDepth.NORMAL,
    /** Quante partite recenti considerare per ciascuna fonte; 0 = tutte (l'intero archivio,
     * scaricato al massimo una volta al giorno e smaltito un po' alla volta, vedi TrainingQueue). */
    val gamesPerSource: Int = 0,
    val includeBullet: Boolean = false,
    val includeBlitz: Boolean = true,
    val includeRapid: Boolean = true,
    val includeOtb: Boolean = true,
    val notify: Boolean = true,
) {
    fun isInWindow(now: Calendar = Calendar.getInstance()): Boolean {
        val hour = now.get(Calendar.HOUR_OF_DAY)
        return when (schedule) {
            AnalysisSchedule.ALWAYS -> true
            AnalysisSchedule.NIGHT -> TimeSlot(23, 7).contains(hour)
            AnalysisSchedule.CUSTOM -> slots.any { it.contains(hour) }
        }
    }

    /** La cadenza ("bullet", "blitz", ...) rientra tra quelle scelte. */
    fun includesSpeed(speed: String): Boolean = when (speed.lowercase()) {
        "ultrabullet", "bullet" -> includeBullet
        "blitz" -> includeBlitz
        "otb" -> includeOtb
        else -> includeRapid // rapid, classical, correspondence, daily
    }

    companion object {
        /** 0 = tutte. */
        val GAMES_OPTIONS = listOf(0, 30, 100, 300)
        private const val PREFS = "training_settings"

        fun load(context: Context): TrainingSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val d = TrainingSettings()
            return TrainingSettings(
                enabled = p.getBoolean("enabled", d.enabled),
                schedule = runCatching { AnalysisSchedule.valueOf(p.getString("schedule", d.schedule.name)!!) }.getOrDefault(d.schedule),
                slots = p.getString("slots", null)?.split(',')?.mapNotNull { TimeSlot.decode(it) }?.takeIf { it.isNotEmpty() } ?: d.slots,
                requireCharging = p.getBoolean("requireCharging", d.requireCharging),
                wifiOnly = p.getBoolean("wifiOnly", d.wifiOnly),
                depth = runCatching { AnalysisDepth.valueOf(p.getString("depth", d.depth.name)!!) }.getOrDefault(d.depth),
                gamesPerSource = p.getInt("gamesPerSource", d.gamesPerSource),
                includeBullet = p.getBoolean("includeBullet", d.includeBullet),
                includeBlitz = p.getBoolean("includeBlitz", d.includeBlitz),
                includeRapid = p.getBoolean("includeRapid", d.includeRapid),
                includeOtb = p.getBoolean("includeOtb", d.includeOtb),
                notify = p.getBoolean("notify", d.notify),
            )
        }

        fun save(context: Context, s: TrainingSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("enabled", s.enabled)
                .putString("schedule", s.schedule.name)
                .putString("slots", s.slots.joinToString(",") { it.encode() })
                .putBoolean("requireCharging", s.requireCharging)
                .putBoolean("wifiOnly", s.wifiOnly)
                .putString("depth", s.depth.name)
                .putInt("gamesPerSource", s.gamesPerSource)
                .putBoolean("includeBullet", s.includeBullet)
                .putBoolean("includeBlitz", s.includeBlitz)
                .putBoolean("includeRapid", s.includeRapid)
                .putBoolean("includeOtb", s.includeOtb)
                .putBoolean("notify", s.notify)
                .apply()
        }
    }
}
