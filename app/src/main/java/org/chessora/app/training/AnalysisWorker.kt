package org.chessora.app.training

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import org.chessora.app.ChessoraApplication
import org.chessora.app.R
import org.chessora.app.engine.EngineNetworks
import org.chessora.app.engine.StockfishEngine

/**
 * Analisi automatica delle partite del socio con Stockfish (vedi GameAnalyzer). Parte
 * periodicamente (ogni 15 minuti circa, quando Android lo consente e le condizioni scelte -
 * in carica, Wi-Fi - sono rispettate); fuori dalla fascia oraria scelta esce subito.
 * Ogni esecuzione lavora al massimo [RUN_BUDGET_MS] (Android ferma i lavori dopo 10 minuti)
 * e salva dopo ogni partita, così un'interruzione non fa perdere il lavoro già fatto.
 */
class AnalysisWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as ChessoraApplication
        val forced = inputData.getBoolean(KEY_FORCED, false)
        val settings = TrainingSettings.load(app)
        if (!forced && (!settings.enabled || !settings.isInWindow())) return Result.success()

        val started = System.currentTimeMillis()
        val engine = StockfishEngine(app)
        var analyzed = 0
        var newExercises = 0
        var remaining = 0
        var message: String? = null
        try {
            if (!EngineNetworks.isReady(app)) EngineNetworks.download(app) { }
            val data = TrainingStore.load(app)
            val known = data.games.map { it.key }.toSet() + data.skipped
            val queue = TrainingQueue.load(app)
            val allGames = settings.gamesPerSource == 0
            val needFull = allGames && (queue.lastFullFetchAt == null || started - queue.lastFullFetchAt > TrainingQueue.FULL_FETCH_INTERVAL_MS)
            val fetched = GameCollector(app).collect(settings, full = needFull)
            // Con "Tutte" le partite si tiene la coda (archivio scaricato una volta al giorno);
            // con un numero fisso contano solo le ultime N appena scaricate.
            val pending = (if (allGames) fetched + queue.games else fetched)
                .distinctBy { it.key }
                .filter { it.key !in known && settings.includesSpeed(it.speed) }
                .sortedByDescending { it.playedAt }
            TrainingQueue.save(app, QueueData(pending, if (needFull) started else queue.lastFullFetchAt))
            remaining = pending.size
            if (pending.isEmpty()) {
                message = "Nessuna partita nuova da analizzare."
            } else {
                // In background si usano pochi processori: il telefono resta reattivo.
                engine.start(threads = 2, hashMb = 64)
                for ((index, game) in pending.withIndex()) {
                    // Avanzamento per l'indicatore nella barra in alto (ui/training/EngineRunningIndicator).
                    setProgress(workDataOf(PROGRESS_DONE to index, PROGRESS_TOTAL to pending.size))
                    if (isStopped || System.currentTimeMillis() - started > RUN_BUDGET_MS) break
                    if (!forced && !settings.isInWindow()) break
                    val parsed = GameAnalyzer.positionsOf(game)
                    if (parsed == null) {
                        TrainingStore.update(app) { it.copy(skipped = it.skipped + game.key) }
                        remaining--
                        continue
                    }
                    val (analyzedGame, exercises) = GameAnalyzer.analyse(engine, game, parsed.first, parsed.second, settings.depth.depth)
                    TrainingStore.update(app) { d ->
                        val existing = d.exercises.map { it.id }.toSet()
                        d.copy(
                            games = d.games.filter { it.key != analyzedGame.key } + analyzedGame,
                            exercises = d.exercises + exercises.filter { it.id !in existing },
                        )
                    }
                    analyzed++
                    remaining--
                    newExercises += exercises.size
                }
                // La coda salvata perde le partite appena analizzate (o scartate).
                val done = TrainingStore.load(app).let { d -> d.games.map { it.key }.toSet() + d.skipped }
                TrainingQueue.save(app, TrainingQueue.load(app).let { q -> q.copy(games = q.games.filter { it.key !in done }) })
                message = buildString {
                    append("Analizzate $analyzed partite")
                    if (newExercises > 0) append(", $newExercises nuovi esercizi")
                    if (remaining > 0) append(" ($remaining in coda)")
                    append('.')
                }
            }
        } catch (e: CancellationException) {
            message = if (analyzed > 0) "Analizzate $analyzed partite (interrotto)." else "Analisi interrotta."
            throw e
        } catch (e: Exception) {
            message = "Analisi non riuscita: ${e.message ?: "errore sconosciuto"}"
        } finally {
            engine.close()
            val m = message
            val count = analyzed
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    TrainingStore.update(app) { it.copy(lastRunAt = System.currentTimeMillis(), lastRunAnalyzed = count, lastRunMessage = m) }
                }
            }
        }
        // "Analizza ora" prosegue da solo finché la coda non è vuota (si ferma con "Ferma").
        if (forced && remaining > 0 && analyzed > 0 && !isStopped) TrainingScheduler.continueNow(app)
        if (settings.notify && newExercises > 0) notifyDone(app, analyzed, newExercises)
        return Result.success()
    }

    private fun notifyDone(context: Context, analyzed: Int, exercises: Int) {
        // Al massimo una notifica ogni 6 ore: di notte l'analisi riparte ogni quarto d'ora.
        val prefs = context.getSharedPreferences("training_settings", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("lastNotifiedAt", 0L) < 6 * 60 * 60_000L) return
        prefs.edit().putLong("lastNotifiedAt", now).apply()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            // CLEAR_TASK: onCreate riparte sempre e legge l'extra (come per le notifiche push).
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_OPEN_TRAINING, true)
        }
        val pending = intent?.let {
            PendingIntent.getActivity(context, 7301, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val text = "Il motore ha analizzato altre partite: $exercises nuovi esercizi pronti in Allenamento."
        val notification = NotificationCompat.Builder(context, context.getString(R.string.default_notification_channel_id))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Il mio gioco · Allenamento")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        const val KEY_FORCED = "forced"
        const val PROGRESS_DONE = "done"
        const val PROGRESS_TOTAL = "total"
        const val EXTRA_OPEN_TRAINING = "open_training"
        const val PERIODIC_NAME = "training-analysis"
        const val NOW_NAME = "training-analysis-now"
        private const val NOTIFICATION_ID = 7301
        private const val RUN_BUDGET_MS = 8 * 60_000L
    }
}

/** Pianificazione dell'analisi in background secondo le impostazioni "Motore e analisi". */
object TrainingScheduler {

    fun apply(context: Context, settings: TrainingSettings = TrainingSettings.load(context)) {
        val wm = WorkManager.getInstance(context)
        if (!settings.enabled) {
            wm.cancelUniqueWork(AnalysisWorker.PERIODIC_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresCharging(settings.requireCharging)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<AnalysisWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(AnalysisWorker.PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** "Analizza ora": subito, a prescindere da fascia oraria e carica (serve solo la rete). */
    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<AnalysisWorker>()
            .setInputData(workDataOf(AnalysisWorker.KEY_FORCED to true))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(AnalysisWorker.NOW_NAME, ExistingWorkPolicy.KEEP, request)
    }

    /** Esecuzione successiva di "Analizza ora", accodata a quella in corso. */
    fun continueNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<AnalysisWorker>()
            .setInputData(workDataOf(AnalysisWorker.KEY_FORCED to true))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(AnalysisWorker.NOW_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    fun cancelNow(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(AnalysisWorker.NOW_NAME)
    }
}
