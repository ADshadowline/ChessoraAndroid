package org.chessora.app.training

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.ServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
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
 * Quando Android lo consente gira come servizio in primo piano, con una notifica fissa
 * ("Analisi partite in corso 3/120", pulsante Ferma): così non si interrompe chiudendo l'app e
 * può lavorare a lungo. Altrimenti (avvio dal background vietato) lavora al massimo
 * [RUN_BUDGET_MS], il limite dei lavori normali. Salva dopo ogni partita, così
 * un'interruzione non fa perdere il lavoro già fatto.
 */
class AnalysisWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as ChessoraApplication
        val forced = inputData.getBoolean(KEY_FORCED, false)
        val settings = TrainingSettings.load(app)
        if (!forced && (!settings.enabled || !settings.isInWindow())) return Result.success()

        val started = System.currentTimeMillis()
        val foreground = updateForeground(app, null, null)
        val budget = if (foreground) FOREGROUND_BUDGET_MS else RUN_BUDGET_MS
        val engine = StockfishEngine(app)
        var analyzed = 0
        var newExercises = 0
        var remaining = 0
        var message: String? = null
        try {
            // Prima le novità dal server (altri dispositivi, reinstallazione): niente doppioni.
            TrainingSync.pull(app)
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
                val depth = settings.depth.depth
                // Analisi già fatte da altri soci (partite online), lette a blocchi.
                val shared = mutableMapOf<String, Pair<Int, SharedEvals>>()
                val toShare = mutableListOf<Triple<String, Int, SharedEvals>>()
                var fromShared = 0
                for ((index, game) in pending.withIndex()) {
                    if (index % LOOKUP_CHUNK == 0) {
                        shared += TrainingSync.lookupShared(app, pending.drop(index).take(LOOKUP_CHUNK).map { it.key }, depth)
                    }
                    // Avanzamento per l'indicatore nella barra in alto (ui/training/EngineRunningIndicator).
                    setProgress(workDataOf(PROGRESS_DONE to index, PROGRESS_TOTAL to pending.size))
                    if (foreground) updateForeground(app, index, pending.size)
                    if (isStopped || System.currentTimeMillis() - started > budget) break
                    if (!forced && !settings.isInWindow()) break
                    val parsed = GameAnalyzer.positionsOf(game)
                    if (parsed == null) {
                        TrainingStore.update(app) { it.copy(skipped = it.skipped + game.key) }
                        remaining--
                        continue
                    }
                    val reused = shared[game.key]?.let { (d, evals) -> GameAnalyzer.fromShared(game, parsed.first, parsed.second, evals, d) }
                    val (analyzedGame, exercises) = if (reused != null) {
                        fromShared++
                        reused
                    } else {
                        if (!engine.isRunning) {
                            if (!EngineNetworks.isReady(app)) EngineNetworks.download(app) { }
                            // In background si usano pochi processori: il telefono resta reattivo.
                            engine.start(threads = 2, hashMb = 64)
                        }
                        val (g, ex, evals) = GameAnalyzer.analyse(engine, game, parsed.first, parsed.second, depth)
                        toShare += Triple(game.key, depth, evals)
                        g to ex
                    }
                    TrainingStore.update(app) { d ->
                        val existing = d.exercises.map { it.id }.toSet()
                        val added = exercises.filter { it.id !in existing }
                        d.copy(
                            games = d.games.filter { it.key != analyzedGame.key } + analyzedGame,
                            exercises = d.exercises + added,
                            dirtyGames = (d.dirtyGames + analyzedGame.key).distinct(),
                            dirtyExercises = (d.dirtyExercises + added.map { it.id }).distinct(),
                        )
                    }
                    analyzed++
                    remaining--
                    newExercises += exercises.size
                    // Ogni tanto si salva anche sul server, così un'interruzione non perde nulla.
                    if (analyzed % SYNC_EVERY == 0) {
                        TrainingSync.uploadShared(app, toShare.toList())
                        toShare.clear()
                        TrainingSync.push(app)
                    }
                }
                TrainingSync.uploadShared(app, toShare.toList())
                TrainingSync.push(app)
                // La coda salvata perde le partite appena analizzate (o scartate).
                val done = TrainingStore.load(app).let { d -> d.games.map { it.key }.toSet() + d.skipped }
                TrainingQueue.save(app, TrainingQueue.load(app).let { q -> q.copy(games = q.games.filter { it.key !in done }) })
                message = buildString {
                    append("Analizzate $analyzed partite")
                    if (fromShared > 0) append(" ($fromShared già analizzate da altri soci)")
                    if (newExercises > 0) append(", $newExercises nuovi esercizi")
                    if (remaining > 0) append(" ($remaining in coda)")
                    append('.')
                }
            }
            // Esercizi senza difficoltà (linea del motore troppo corta, es. da analisi condivise):
            // si ricalcola la linea per capire se sono combinazioni e quanto sono difficili.
            val toClassify = TrainingStore.load(app).exercises
                .filter { it.difficulty == null }
                .sortedByDescending { it.playedAt }
                .take(CLASSIFY_PER_RUN)
            var classified = 0
            for (ex in toClassify) {
                if (isStopped || System.currentTimeMillis() - started > budget) break
                if (!engine.isRunning) {
                    if (!EngineNetworks.isReady(app)) EngineNetworks.download(app) { }
                    engine.start(threads = 2, hashMb = 64)
                }
                val line = engine.analyse(ex.fen, settings.depth.depth, null, 1).lines.firstOrNull()?.pv.orEmpty().take(12)
                val level = Combination.classify(ex.fen, line)?.level?.name ?: NOT_COMBINATION
                TrainingStore.update(app) { d ->
                    d.copy(
                        exercises = d.exercises.map { if (it.id == ex.id) it.copy(bestLine = line.ifEmpty { it.bestLine }, difficulty = level) else it },
                        dirtyExercises = (d.dirtyExercises + ex.id).distinct(),
                    )
                }
                classified++
            }
            if (classified > 0) TrainingSync.push(app)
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

    /** Notifica fissa del servizio in primo piano; false se Android non consente di avviarlo
     * (es. avvio dal background su Android 12+): si prosegue come lavoro normale. */
    private suspend fun updateForeground(context: Context, done: Int?, total: Int?): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(ENGINE_CHANNEL, "Motore di analisi", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Analisi delle partite in corso con Stockfish"
                    setShowBadge(false)
                },
            )
        }
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_OPEN_ENGINE, true)
        }?.let { PendingIntent.getActivity(context, 7302, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val text = if (done != null && total != null) "Partita ${done + 1} di $total" else "Preparazione delle partite…"
        val notification = NotificationCompat.Builder(context, ENGINE_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Analisi partite in corso")
            .setLargeIcon(android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.engine_thinker))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(total ?: 0, done ?: 0, total == null)
            .setContentIntent(open)
            .addAction(0, "Ferma", WorkManager.getInstance(context).createCancelPendingIntent(id))
            .build()
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(ENGINE_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else ForegroundInfo(ENGINE_NOTIFICATION_ID, notification)
        return try {
            setForeground(info)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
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
        private const val LOOKUP_CHUNK = 300
        /** Esercizi da classificare (ricalcolando la linea) a ogni esecuzione. */
        private const val CLASSIFY_PER_RUN = 60
        private const val SYNC_EVERY = 10
        const val PROGRESS_TOTAL = "total"
        const val EXTRA_OPEN_TRAINING = "open_training"
        const val EXTRA_OPEN_ENGINE = "open_engine"
        private const val ENGINE_CHANNEL = "training_engine"
        private const val ENGINE_NOTIFICATION_ID = 7302
        /** In primo piano: fino a 5 ore per esecuzione (Android 15 limita a 6 ore al giorno). */
        private const val FOREGROUND_BUDGET_MS = 5 * 60 * 60_000L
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
