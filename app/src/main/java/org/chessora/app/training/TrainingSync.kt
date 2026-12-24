package org.chessora.app.training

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
import kotlinx.serialization.json.Json
import org.chessora.app.ChessoraApplication
import org.chessora.app.data.remote.NetworkModule
import org.chessora.app.data.remote.dto.SharedAnalysisDto
import org.chessora.app.data.remote.dto.SharedLookupRequest
import org.chessora.app.data.remote.dto.SharedUploadRequest
import org.chessora.app.data.remote.dto.TrainingUploadItem
import org.chessora.app.data.remote.dto.TrainingUploadRequest

/**
 * Allenamento salvato anche sul server (api/training): il telefono resta la copia di lavoro
 * (veloce, funziona senza rete), il server la copia permanente - dopo una reinstallazione o su
 * un altro telefono le partite già analizzate non si rifanno, e più dispositivi restano
 * allineati. In più le valutazioni delle partite ONLINE sono condivise tra i soci: una partita
 * già analizzata da un altro (es. giocata tra due soci) non va rianalizzata.
 *
 * Tutto è "al meglio": senza rete o senza accesso (401) si continua solo in locale e si
 * riprova alla volta successiva (le modifiche restano in TrainingData.dirty*).
 */
object TrainingSync {
    private const val CHUNK = 200
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pushJob: Job? = null

    private fun prefs(context: Context) = context.getSharedPreferences("training_sync", Context.MODE_PRIVATE)

    private suspend fun idPlayer(app: ChessoraApplication): Int? = app.clubPreferences.identifiedPlayerId.first()?.takeIf { it > 0 }

    /** Scarica le novità dal server e invia le modifiche locali. */
    suspend fun sync(app: ChessoraApplication): Boolean = mutex.withLock {
        runCatching {
            pullLocked(app)
            pushLocked(app)
        }.isSuccess
    }

    suspend fun pull(app: ChessoraApplication): Boolean = mutex.withLock { runCatching { pullLocked(app) }.isSuccess }

    suspend fun push(app: ChessoraApplication): Boolean = mutex.withLock { runCatching { pushLocked(app) }.isSuccess }

    /** Invio ritardato di qualche secondo (es. dopo ogni esercizio): raggruppa le modifiche. */
    fun pushSoon(app: ChessoraApplication) {
        pushJob?.cancel()
        pushJob = scope.launch {
            delay(5_000)
            push(app)
        }
    }

    private suspend fun pullLocked(app: ChessoraApplication) {
        val id = idPlayer(app) ?: return
        val key = "since_$id"
        val since = prefs(app).getString(key, null)
        val dto = NetworkModule.api.trainingSync(id, since)
        val remoteGames = dto.games.mapNotNull { runCatching { json.decodeFromString(AnalyzedGame.serializer(), it.data) }.getOrNull() }
        val remoteExercises = dto.exercises.mapNotNull { runCatching { json.decodeFromString(Exercise.serializer(), it.data) }.getOrNull() }
        if (remoteGames.isNotEmpty() || remoteExercises.isNotEmpty()) {
            TrainingStore.update(app) { d ->
                val games = d.games.associateBy { it.key }.toMutableMap()
                for (g in remoteGames) {
                    val local = games[g.key]
                    if (local == null || g.depth > local.depth || (g.depth == local.depth && g.analyzedAt > local.analyzedAt)) games[g.key] = g
                }
                val exercises = d.exercises.associateBy { it.id }.toMutableMap()
                for (e in remoteExercises) {
                    val local = exercises[e.id]
                    // Vince la copia con più tentativi (il ripasso più avanti).
                    if (local == null || e.attempts > local.attempts ||
                        (e.attempts == local.attempts && (e.lastSeenAt ?: 0) > (local.lastSeenAt ?: 0))
                    ) exercises[e.id] = e
                }
                d.copy(games = games.values.toList(), exercises = exercises.values.toList())
            }
        }
        prefs(app).edit().putString(key, dto.serverTime).apply()
    }

    private suspend fun pushLocked(app: ChessoraApplication) {
        val id = idPlayer(app) ?: return
        val d = TrainingStore.load(app)
        val dirtyGames = d.dirtyGames.toSet()
        val dirtyExercises = d.dirtyExercises.toSet()
        if (dirtyGames.isEmpty() && dirtyExercises.isEmpty()) return
        val games = d.games.filter { it.key in dirtyGames }.map { TrainingUploadItem(it.key, json.encodeToString(AnalyzedGame.serializer(), it)) }
        val exercises = d.exercises.filter { it.id in dirtyExercises }.map { TrainingUploadItem(it.id, json.encodeToString(Exercise.serializer(), it)) }
        val sentGames = mutableSetOf<String>()
        val sentExercises = mutableSetOf<String>()
        try {
            for (chunk in games.chunked(CHUNK)) {
                NetworkModule.api.trainingUpload(TrainingUploadRequest(id, chunk, emptyList()))
                sentGames += chunk.map { it.key }
            }
            for (chunk in exercises.chunked(CHUNK)) {
                NetworkModule.api.trainingUpload(TrainingUploadRequest(id, emptyList(), chunk))
                sentExercises += chunk.map { it.key }
            }
        } finally {
            // Anche le voci sparite in locale (es. tagliate dall'archivio) escono dall'elenco.
            val gone = dirtyGames - d.games.map { it.key }.toSet()
            val goneEx = dirtyExercises - d.exercises.map { it.id }.toSet()
            if (sentGames.isNotEmpty() || sentExercises.isNotEmpty() || gone.isNotEmpty() || goneEx.isNotEmpty()) {
                TrainingStore.update(app) { s ->
                    s.copy(
                        dirtyGames = s.dirtyGames.filter { it !in sentGames && it !in gone },
                        dirtyExercises = s.dirtyExercises.filter { it !in sentExercises && it !in goneEx },
                    )
                }
            }
        }
    }

    /** "Azzera": cancella anche la copia sul server. */
    suspend fun deleteRemote(app: ChessoraApplication): Boolean = mutex.withLock {
        val id = idPlayer(app) ?: return@withLock false
        val ok = runCatching { NetworkModule.api.trainingDelete(id) }.isSuccess
        prefs(app).edit().remove("since_$id").apply()
        ok
    }

    /** Analisi condivise disponibili (profondità almeno [minDepth]) per queste partite online. */
    suspend fun lookupShared(app: ChessoraApplication, keys: List<String>, minDepth: Int): Map<String, Pair<Int, SharedEvals>> {
        val id = idPlayer(app) ?: return emptyMap()
        val online = keys.filter { it.startsWith("lichess:") || it.startsWith("chesscom:") }
        if (online.isEmpty()) return emptyMap()
        return runCatching {
            online.chunked(CHUNK).flatMap { chunk -> NetworkModule.api.trainingSharedLookup(SharedLookupRequest(id, chunk, minDepth)) }
                .mapNotNull { s -> runCatching { s.key to (s.depth to json.decodeFromString(SharedEvals.serializer(), s.data)) }.getOrNull() }
                .toMap()
        }.getOrDefault(emptyMap())
    }

    /** Condivide le valutazioni di partite online analizzate qui (mai quelle dal vivo). */
    suspend fun uploadShared(app: ChessoraApplication, items: List<Triple<String, Int, SharedEvals>>) {
        val id = idPlayer(app) ?: return
        val online = items.filter { it.first.startsWith("lichess:") || it.first.startsWith("chesscom:") }
        if (online.isEmpty()) return
        runCatching {
            online.chunked(50).forEach { chunk ->
                NetworkModule.api.trainingSharedUpload(
                    SharedUploadRequest(id, chunk.map { (key, depth, evals) -> SharedAnalysisDto(key, depth, json.encodeToString(SharedEvals.serializer(), evals)) }),
                )
            }
        }
    }
}
