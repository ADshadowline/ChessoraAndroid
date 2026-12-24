package org.chessora.app.analytics

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.chessora.app.BuildConfig
import org.chessora.app.ChessoraApplication
import org.chessora.app.data.remote.NetworkModule
import org.chessora.app.data.remote.dto.ReportUsageRequest
import org.chessora.app.data.remote.dto.UsageItem
import java.time.Instant
import java.util.UUID

/**
 * Utilizzo delle funzioni dell'app, per la scheda "App" della pagina super-admin
 * "Notifiche App": ogni schermata aperta (la sua route di navigazione, senza i valori dei
 * parametri) viene contata in locale e gli incrementi vengono inviati a
 * POST api/devices/usage poco dopo (e a ogni avvio). Nessun contenuto personale: solo
 * quale funzione, quante volte e quando l'ultima volta, con un identificativo casuale
 * dell'installazione e il socio identificato, se c'è.
 */
object UsageTracker {
    private const val PREFS = "app_usage"
    private const val KEY_INSTALL_ID = "install_id"
    private const val KEY_PENDING = "pending"
    private const val FLUSH_DELAY_MS = 30_000L
    const val APP_OPEN = "app-open"

    /** Route da non contare: passaggi tecnici, non funzioni. */
    private val IGNORED = setOf("splash")

    @Serializable
    private data class Pending(val count: Int, val lastAt: Long)

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var flushJob: Job? = null

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun installId(context: Context): String {
        val p = prefs(context)
        return p.getString(KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString().also {
            p.edit().putString(KEY_INSTALL_ID, it).apply()
        }
    }

    private fun readPending(context: Context): MutableMap<String, Pending> =
        prefs(context).getString(KEY_PENDING, null)
            ?.let { runCatching { json.decodeFromString<Map<String, Pending>>(it) }.getOrNull() }
            ?.toMutableMap() ?: mutableMapOf()

    private fun writePending(context: Context, map: Map<String, Pending>) {
        prefs(context).edit().putString(KEY_PENDING, json.encodeToString(map)).apply()
    }

    /** Conta un'apertura di [feature] (route di navigazione o [APP_OPEN]). */
    fun track(app: ChessoraApplication, feature: String?) {
        val key = feature?.trim()?.take(80)
        if (key.isNullOrEmpty() || key in IGNORED) return
        scope.launch {
            mutex.withLock {
                val map = readPending(app)
                val old = map[key]
                map[key] = Pending((old?.count ?: 0) + 1, System.currentTimeMillis())
                writePending(app, map)
            }
            flushSoon(app)
        }
    }

    private fun flushSoon(app: ChessoraApplication) {
        flushJob?.cancel()
        flushJob = scope.launch {
            delay(FLUSH_DELAY_MS)
            flush(app)
        }
    }

    /** Invia gli incrementi accumulati; se la rete manca restano in coda per la volta dopo. */
    fun flush(app: ChessoraApplication) {
        scope.launch {
            mutex.withLock {
                val pending = readPending(app)
                if (pending.isEmpty()) return@withLock
                val idPlayer = runCatching { app.clubPreferences.identifiedPlayerId.first() }.getOrNull()?.takeIf { it > 0 }
                val items = pending.map { (feature, p) ->
                    UsageItem(feature, p.count, Instant.ofEpochMilli(p.lastAt).toString())
                }
                val ok = runCatching {
                    items.chunked(150).forEach { chunk ->
                        NetworkModule.api.reportUsage(
                            ReportUsageRequest(installId(app), idPlayer, BuildConfig.VERSION_NAME, chunk),
                        )
                    }
                }.isSuccess
                if (ok) writePending(app, emptyMap())
            }
        }
    }
}
