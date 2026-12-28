package org.chessora.app.training

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Partita analizzata in background dal motore (vedi AnalysisWorker). Le valutazioni sono dal
 * punto di vista del Bianco, una per posizione (0 = iniziale): [evalCp] in centipedoni oppure
 * [evalMate] in mosse (uno dei due è valorizzato). [best] = mossa migliore (UCI) in ogni
 * posizione. Le posizioni si ricostruiscono da [san] (ChessPositions.fromMoves).
 */
@Serializable
data class AnalyzedGame(
    /** "lichess:abc123", "chesscom:uuid", "otb:42". */
    val key: String,
    val source: String,
    val sourceId: String,
    val opponent: String,
    /** "white"/"black": il colore giocato dal socio. */
    val myColor: String,
    val playedAt: Long,
    /** "bullet", "blitz", "rapid", "classical", "daily", "otb"... */
    val speed: String,
    /** "win"/"draw"/"loss", null se non noto. */
    val result: String? = null,
    val openingName: String? = null,
    val san: List<String>,
    val evalCp: List<Int?>,
    val evalMate: List<Int?>,
    val best: List<String?>,
    /** Precisione del socio 0..100 (formula di Lichess). */
    val accuracy: Double? = null,
    /** Numero di mosse del socio per categoria (nome di MoveJudgement). */
    val counts: Map<String, Int> = emptyMap(),
    val analyzedAt: Long,
    val depth: Int,
)

/** Esercizio "Trova la mossa migliore": la posizione prima di un errore del socio. */
@Serializable
data class Exercise(
    /** "<gameKey>#<ply>". */
    val id: String,
    val gameKey: String,
    val opponent: String,
    val playedAt: Long,
    /** Semimossa dell'errore (1 = prima mossa del Bianco). */
    val ply: Int,
    /** Posizione prima della mossa sbagliata (tocca al socio). */
    val fen: String,
    val playedSan: String,
    val playedUci: String? = null,
    val bestUci: String,
    val bestSan: String,
    /** Linea migliore del motore (UCI), per la spiegazione. */
    val bestLine: List<String> = emptyList(),
    /** Nome di MoveJudgement (MISTAKE, MISS, BLUNDER). */
    val judgement: String,
    /** Punti percentuali di probabilità di vittoria persi con la mossa giocata. */
    val lossPct: Double,
    /** Probabilità di vittoria del socio giocando la mossa migliore. */
    val bestPct: Double,
    /** OPENING / MIDDLEGAME / ENDGAME. */
    val phase: String,
    /** Scatola della ripetizione dilazionata (0 = da rifare presto). */
    val box: Int = 0,
    val dueAt: Long,
    val attempts: Int = 0,
    val solved: Int = 0,
    val lastSeenAt: Long? = null,
    /** Nome di ExerciseLevel (EASY, MEDIUM, HARD); "NONE" = non è una combinazione (presa
     * semplice o nessun guadagno: non si propone); null = non ancora classificato. */
    val difficulty: String? = null,
)

@Serializable
data class TrainingData(
    val games: List<AnalyzedGame> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    /** Partite che non si possono analizzare (varianti, PGN illeggibile): non si riprovano. */
    val skipped: List<String> = emptyList(),
    val lastRunAt: Long? = null,
    val lastRunAnalyzed: Int = 0,
    val lastRunMessage: String? = null,
    val puzzlesSolved: Int = 0,
    val puzzlesFailed: Int = 0,
    /** Id dei puzzle Lichess già conteggiati (per non contarli due volte). */
    val puzzlesSeen: List<String> = emptyList(),
    /** Partite ed esercizi modificati qui e non ancora inviati al server (TrainingSync). */
    val dirtyGames: List<String> = emptyList(),
    val dirtyExercises: List<String> = emptyList(),
) {
    /** Esercizi da proporre (solo le combinazioni) da ripassare oggi. */
    fun dueExercises(now: Long = System.currentTimeMillis()) = exercises.combinations().filter { it.dueAt <= now }
}

/**
 * Archivio locale dell'allenamento: un file JSON in filesDir/training/. Unico punto di accesso
 * sia per le schermate sia per il lavoro in background (stesso processo): le modifiche passano
 * da [update], serializzate da un Mutex, e lo stato aggiornato è pubblicato in [data].
 */
object TrainingStore {
    private const val MAX_GAMES = 8000
    private const val MAX_EXERCISES = 6000
    private const val MAX_SKIPPED = 20000

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()
    private val _data = MutableStateFlow<TrainingData?>(null)
    val data: StateFlow<TrainingData?> = _data

    private fun file(context: Context) = File(File(context.filesDir, "training"), "data.json")

    suspend fun load(context: Context): TrainingData = mutex.withLock { withContext(Dispatchers.IO) { loadLocked(context) } }

    private fun loadLocked(context: Context): TrainingData {
        _data.value?.let { return it }
        val f = file(context)
        val d = (if (f.isFile) runCatching { json.decodeFromString(TrainingData.serializer(), f.readText()) }.getOrNull() ?: TrainingData() else TrainingData())
            .let(::classifyExercises)
        _data.value = d
        return d
    }

    /** Difficoltà degli esercizi che non l'hanno ancora (salvati prima, o arrivati dal server).
     * Quelli con una linea troppo corta restano da classificare: li completa l'analisi in
     * background ricalcolando la linea con il motore. */
    fun classifyExercises(d: TrainingData): TrainingData {
        if (d.exercises.none { it.difficulty == null && it.bestLine.size >= 3 }) return d
        return d.copy(exercises = d.exercises.map { e ->
            if (e.difficulty != null || e.bestLine.size < 3) e
            else e.copy(difficulty = Combination.classify(e.fen, e.bestLine)?.level?.name ?: NOT_COMBINATION)
        })
    }

    suspend fun update(context: Context, transform: (TrainingData) -> TrainingData): TrainingData = mutex.withLock {
        withContext(Dispatchers.IO) {
            val next = trim(classifyExercises(transform(loadLocked(context))))
            val f = file(context)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, "data.json.tmp")
            tmp.writeText(json.encodeToString(TrainingData.serializer(), next))
            if (!tmp.renameTo(f)) {
                f.delete()
                tmp.renameTo(f)
            }
            _data.value = next
            next
        }
    }

    suspend fun clear(context: Context) {
        update(context) { TrainingData() }
    }

    private fun trim(d: TrainingData): TrainingData {
        val games = if (d.games.size > MAX_GAMES) d.games.sortedByDescending { it.playedAt }.take(MAX_GAMES) else d.games
        val exercises = if (d.exercises.size > MAX_EXERCISES) {
            // Si tengono gli esercizi ancora da imparare e i più recenti.
            d.exercises.sortedWith(compareBy<Exercise> { it.box >= 4 }.thenByDescending { it.playedAt }).take(MAX_EXERCISES)
        } else d.exercises
        return d.copy(
            games = games,
            exercises = exercises,
            skipped = d.skipped.takeLast(MAX_SKIPPED),
            puzzlesSeen = d.puzzlesSeen.takeLast(500),
        )
    }

    /** Intervalli della ripetizione dilazionata, in giorni, per scatola 0..5. */
    private val INTERVAL_DAYS = listOf(1, 3, 7, 21, 60, 120)

    /** Esito di un esercizio: [firstTry] = risolto al primo tentativo. */
    suspend fun recordExercise(context: Context, id: String, solved: Boolean, firstTry: Boolean) {
        val now = System.currentTimeMillis()
        update(context) { d ->
            d.copy(dirtyExercises = (d.dirtyExercises + id).distinct(), exercises = d.exercises.map { e ->
                if (e.id != id) e else {
                    val box = when {
                        solved && firstTry -> (e.box + 1).coerceAtMost(INTERVAL_DAYS.lastIndex)
                        solved -> e.box.coerceAtMost(1)
                        else -> 0
                    }
                    e.copy(
                        box = box,
                        dueAt = now + INTERVAL_DAYS[box] * 86_400_000L,
                        attempts = e.attempts + 1,
                        solved = e.solved + if (solved) 1 else 0,
                        lastSeenAt = now,
                    )
                }
            })
        }
        (context.applicationContext as? org.chessora.app.ChessoraApplication)?.let { TrainingSync.pushSoon(it) }
    }

    suspend fun recordPuzzle(context: Context, puzzleId: String, solved: Boolean) {
        update(context) { d ->
            if (puzzleId in d.puzzlesSeen) d
            else d.copy(
                puzzlesSeen = d.puzzlesSeen + puzzleId,
                puzzlesSolved = d.puzzlesSolved + if (solved) 1 else 0,
                puzzlesFailed = d.puzzlesFailed + if (solved) 0 else 1,
            )
        }
    }
}
