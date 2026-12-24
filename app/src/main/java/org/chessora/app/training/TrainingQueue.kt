package org.chessora.app.training

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class QueueData(
    /** Partite ancora da analizzare, dalla più recente alla più vecchia. */
    val games: List<CandidateGame> = emptyList(),
    /** Ultimo scaricamento dell'intero archivio (con "Tutte" le partite). */
    val lastFullFetchAt: Long? = null,
)

/**
 * Coda delle partite da analizzare (file in filesDir/training/queue.json): con "Tutte" le
 * partite l'archivio completo si scarica al massimo una volta al giorno e qui si smaltisce
 * un po' alla volta, esecuzione dopo esecuzione (vedi AnalysisWorker).
 */
object TrainingQueue {
    const val FULL_FETCH_INTERVAL_MS = 24 * 60 * 60_000L

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    private fun file(context: Context) = File(File(context.filesDir, "training"), "queue.json")

    suspend fun load(context: Context): QueueData = mutex.withLock {
        withContext(Dispatchers.IO) {
            val f = file(context)
            if (!f.isFile) QueueData()
            else runCatching { json.decodeFromString(QueueData.serializer(), f.readText()) }.getOrNull() ?: QueueData()
        }
    }

    suspend fun save(context: Context, data: QueueData) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val f = file(context)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, "queue.json.tmp")
            tmp.writeText(json.encodeToString(QueueData.serializer(), data))
            if (!tmp.renameTo(f)) {
                f.delete()
                tmp.renameTo(f)
            }
        }
    }

    suspend fun clear(context: Context) = save(context, QueueData())
}
