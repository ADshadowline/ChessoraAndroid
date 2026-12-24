package org.chessora.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.chessora.app.data.local.ClubPreferences
import org.chessora.app.data.remote.NetworkModule
import org.chessora.app.data.remote.dto.CalendarEvent
import org.chessora.app.data.repository.ChessoraRepository
import org.chessora.app.ui.common.UiState
import org.chessora.app.ui.common.toUiState

/** Un torneo/evento del calendario già raggruppato sui suoi eventuali più giorni di
 * gioco (che restano un dettaglio interno, mai mostrati come voci separate qui - vedi
 * HomeViewModel.groupByEvent): [startDateTime] è la prima occorrenza (usata per
 * ordinamento e per il conto alla rovescia del primo elemento), [endDateTime] l'ultima. */
data class UpcomingEvent(
    val key: String,
    val title: String,
    val startDateTime: String,
    val endDateTime: String,
    val startTime: String,
    /** Id di un torneo rappresentativo del gruppo (un evento con più tornei
     * "fratelli" ne ha comunque uno solo qui) - usato solo per aprire il dettaglio,
     * che risale da sé agli altri fratelli tramite eventGroupId. */
    val idTournament: Int?,
    /** Tutti gli id torneo di questo evento (un solo elemento se non ha fratelli) -
     * usato per il segno di spunta: "preiscritto" vale se lo si è a QUALSIASI
     * torneo del gruppo, non solo a quello rappresentativo. */
    val tournamentIds: Set<Int>,
    val idEvento: Int?,
    val tournamentBandoPath: String?,
    /** Sfondo della card (vedi HomeScreen.AppointmentCard) - null mostra la card a
     * tinta unita come prima, comportamento invariato per i tornei senza immagine. */
    val tournamentImmagineCopertinaPath: String?,
    /** Null per gli eventi non-torneo. Per un evento con più tornei "fratelli" è
     * quello del primo (rappresentativo) - condiviso da tutto l'evento nella pratica. */
    val organizzatore: String?,
    /** Somma dei preiscritti su TUTTI i tornei "fratelli" di questo evento (un solo
     * torneo la maggior parte delle volte) - null per gli eventi non-torneo, dove il
     * concetto non si applica. */
    val registeredPlayersCount: Int?,
    /** Null per gli eventi non-torneo (nessuna restrizione applicabile). true = le
     * iscrizioni sono aperte ORA (calcolato lato client da inizio/fine iscrizioni,
     * entrambi opzionali - un limite assente equivale a "nessuna restrizione su quel
     * lato"), false = non ancora aperte o già chiuse: la card mostra un lucchetto al
     * posto del segno di spunta. */
    val registrationsOpen: Boolean?,
)

data class HomeData(
    val upcoming: List<UpcomingEvent>,
    /** idTournament dei tornei a cui il socio identificato risulta già iscritto -
     * mostra il segno di spunta sulla card, vuoto se non identificato. */
    val registeredTournamentIds: Set<Int>,
)

/** Schermata Home: prossimi appuntamenti dal calendario, in ordine cronologico
 * (non più le news, che restano comunque raggiungibili dalla propria scheda). Ogni
 * torneo/evento multi-giorno compare come UNA sola voce (raggruppata per
 * idTournament/idEvento), non una per ciascun giorno di gioco. */
class HomeViewModel(
    private val repository: ChessoraRepository,
    private val clubPreferences: ClubPreferences,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<HomeData>>(UiState.Loading)
    val state: StateFlow<UiState<HomeData>> = _state.asStateFlow()

    /** "classic" (elenco appuntamenti, comportamento storico) o "desktop" (griglia di
     * icone, vedi ui/settings/SettingsScreen.kt) - preferenza puramente locale. */
    val displayMode: StateFlow<String> = clubPreferences.displayMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClubPreferences.DISPLAY_MODE_DESKTOP)

    val desktopBackgroundUri: StateFlow<String?> = clubPreferences.desktopBackgroundUri
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** True finché, dopo un aggiornamento, l'utente non ha ancora aperto l'icona "Info":
     * fa passare il riflesso di luce sull'icona. False come valore iniziale, così il
     * riflesso non lampeggia per un istante prima che la preferenza sia letta. */
    val showInfoShine: StateFlow<Boolean> = clubPreferences.infoSeenVersionCode
        .map { it < org.chessora.app.BuildConfig.VERSION_CODE }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun markInfoSeen() {
        viewModelScope.launch { clubPreferences.setInfoSeenVersionCode(org.chessora.app.BuildConfig.VERSION_CODE) }
    }

    /** Ordine/visibilità delle icone scelti in ui/settings/IconSettingsScreen.kt - vedi
     * DesktopHomeGrid.applyIconPreferences. */
    val desktopIconOrder: StateFlow<List<String>> = clubPreferences.desktopIconOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val desktopHiddenIcons: StateFlow<Set<String>> = clubPreferences.desktopHiddenIcons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Impostazioni → "Usa grafica": icone illustrate al posto di quelle vettoriali. */
    val useGraphicIcons: StateFlow<Boolean> = clubPreferences.useGraphicIcons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Riordino diretto sulla griglia Home (trascinamento con le dita, vedi
     * DesktopHomeGrid) - stessa persistenza usata da ui/settings/IconSettingsScreen.kt,
     * cosi' le due schermate restano sempre coerenti. */
    fun setDesktopIconOrder(order: List<String>) {
        viewModelScope.launch { clubPreferences.setDesktopIconOrder(order) }
    }

    private var loadedForClub: String? = null
    private var hasLoadedOnce = false

    /** [club] null = "modalità piattaforma" (nessun circolo scelto): mostra i tornei
     * di TUTTI i circoli invece che di uno solo. */
    fun load(club: String?) {
        if (hasLoadedOnce && loadedForClub == club && _state.value is UiState.Success) return
        if (loadedForClub != club) _history.value = null
        loadedForClub = club
        hasLoadedOnce = true
        fetch(club)
    }

    fun retry(club: String?) = fetch(club)

    /** Storico per la ricerca della sezione Eventi: ultimi [HISTORY_YEARS] anni fino alla
     * fine della finestra dei prossimi eventi, tornei conclusi compresi, dal più recente al
     * più vecchio. Caricato una sola volta, alla prima ricerca; null finché non arriva (o se
     * la chiamata fallisce: la ricerca resta allora sui soli prossimi eventi). */
    private val _history = MutableStateFlow<List<UpcomingEvent>?>(null)
    val history: StateFlow<List<UpcomingEvent>?> = _history.asStateFlow()
    private var historyLoading = false

    fun loadHistory(club: String?) {
        if (historyLoading || _history.value != null) return
        historyLoading = true
        viewModelScope.launch {
            val isoDate = DateTimeFormatter.ISO_LOCAL_DATE
            val today = LocalDate.now()
            val from = today.minusYears(HISTORY_YEARS).format(isoDate)
            val to = today.plusDays(WINDOW_DAYS).format(isoDate)
            val result = if (club != null) repository.getCalendar(club, from, to, includeConcluded = true)
            else repository.getCalendarAllClubs(from, to, includeConcluded = true)
            if (club == loadedForClub) {
                // Errore di rete: elenco vuoto (non null), altrimenti la scheda "Passati" resterebbe
                // con la rotellina per sempre.
                _history.value = result.getOrNull()?.let { events -> groupByEvent(events).sortedByDescending { it.startDateTime } } ?: emptyList()
            }
            historyLoading = false
        }
    }

    /** Richiamata quando la schermata torna in primo piano (vedi EventsListScreen,
     * LifecycleEventEffect ON_RESUME) - una (pre)iscrizione/ritiro fatta da
     * TournamentDetailScreen (un ViewModel diverso, aperto sopra questa schermata)
     * lascerebbe altrimenti il segno di spunta indietro finché [load] non viene
     * richiamato con un [club] diverso o l'app non viene riavviata: qui si aggiorna solo
     * l'elenco degli id preiscritti, senza rifare l'intera chiamata al calendario. */
    fun refreshRegisteredIds() {
        viewModelScope.launch {
            val ids = myPreRegisteredTournamentIds()
            val current = _state.value
            if (current is UiState.Success) {
                _state.value = UiState.Success(current.data.copy(registeredTournamentIds = ids))
            }
        }
    }

    /** Id dei tornei a cui il chiamante risulta preiscritto - per il segno di spunta in
     * Home. Funziona sia per un socio riconosciuto (idPlayer) sia per un utente
     * autenticato ma non ancora socio (email/telefono verificati, vedi
     * ClubPreferences.isAuthenticated) - nessuna delle due condizione presente equivale a
     * "non può essersi preiscritto a nulla", niente chiamata di rete. */
    private suspend fun myPreRegisteredTournamentIds(): Set<Int> {
        if (!clubPreferences.isAuthenticated.first()) return emptySet()
        return repository.getMyPreRegistrations().getOrNull()?.map { it.id }?.toSet() ?: emptySet()
    }

    private fun fetch(club: String?) {
        viewModelScope.launch {
            _state.value = UiState.Loading
            val isoDate = DateTimeFormatter.ISO_LOCAL_DATE
            val today = LocalDate.now()
            val from = today.format(isoDate)
            val to = today.plusDays(WINDOW_DAYS).format(isoDate)
            val registeredIds = myPreRegisteredTournamentIds()
            val result = if (club != null) repository.getCalendar(club, from, to) else repository.getCalendarAllClubs(from, to)
            _state.value = result
                .map { events ->
                    val now = LocalDateTime.now()
                    HomeData(
                        upcoming = groupByEvent(events.filter { isUpcoming(it, now) })
                            .sortedBy { it.startDateTime }
                            .take(MAX_ITEMS),
                        registeredTournamentIds = registeredIds,
                    )
                }
                .toUiState()
        }
    }

    /** Una riga di calendario per ogni giorno di gioco di ciascun torneo: qui si
     * raggruppano in una sola voce sia i giorni dello stesso torneo sia, quando un
     * evento ha più tornei "fratelli" (stesso tournamentEventGroupId, es. "Open A"/
     * "Open B" o le categorie di un CIS), le righe di TUTTI i fratelli - altrimenti
     * ciascuno produrrebbe la propria card duplicata con lo stesso titolo (Titolo =
     * EventoNome quando ci sono fratelli, vedi TournamentCalendarPlanner lato
     * server). Gli eventi non-torneo restano raggruppati per idEvento. */
    private fun groupByEvent(events: List<CalendarEvent>): List<UpcomingEvent> =
        events
            .groupBy {
                it.tournamentEventGroupId?.let { g -> "g$g" }
                    ?: it.idTournament?.let { t -> "t$t" }
                    ?: it.idEvento?.let { e -> "e$e" }
                    ?: "c${it.id}"
            }
            .map { (key, rows) ->
                val sorted = rows.sortedBy { it.eventDateTime }
                val first = sorted.first()
                // Un torneo multi-giorno produce una riga di calendario per giorno di
                // gioco: senza distinctBy il conteggio iscritti verrebbe sommato più
                // volte per lo stesso torneo. Per i tornei "fratelli" (stesso evento)
                // invece si somma correttamente una volta per ciascuno.
                val tournamentRows = rows.filter { it.idTournament != null }.distinctBy { it.idTournament }
                UpcomingEvent(
                    key = key,
                    title = first.title ?: first.eventTypeDescription ?: "Evento",
                    startDateTime = first.eventDateTime,
                    endDateTime = sorted.last().eventDateTime,
                    startTime = first.startTime,
                    idTournament = first.idTournament,
                    tournamentIds = rows.mapNotNull { it.idTournament }.toSet(),
                    idEvento = first.idEvento,
                    tournamentBandoPath = first.tournamentBandoPath,
                    tournamentImmagineCopertinaPath = first.tournamentImmagineCopertinaPath,
                    organizzatore = first.tournamentOrganizzatore?.takeIf { it.isNotBlank() },
                    registeredPlayersCount = if (tournamentRows.isEmpty()) null else tournamentRows.sumOf { it.tournamentNPreRegisteredPlayers ?: 0 },
                    registrationsOpen = if (first.idTournament == null) null else isRegistrationOpen(first),
                )
            }

    private fun isRegistrationOpen(event: CalendarEvent): Boolean {
        val now = LocalDateTime.now()
        val inizio = event.tournamentInizioIscrizioni?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val fine = event.tournamentFineIscrizioni?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        return (inizio == null || !now.isBefore(inizio)) && (fine == null || !now.isAfter(fine))
    }

    private fun isUpcoming(event: CalendarEvent, now: LocalDateTime): Boolean =
        runCatching { LocalDateTime.parse(event.eventDateTime) }.getOrNull()?.isAfter(now) == true

    /** Url assoluto del bando dell'appuntamento, se ne ha uno - solo per gli EVENTI
     * non-torneo (idTournament null): un torneo apre sempre il proprio dettaglio
     * (TournamentDetailScreen), mai direttamente il bando. */
    suspend fun resolveBandoUrl(event: UpcomingEvent, club: String?): String? {
        event.tournamentBandoPath?.let { return NetworkModule.resolveAssetUrl(it) }
        val idEvento = event.idEvento ?: return null
        val bandoPath = club?.let { repository.getEventoBando(idEvento, it).getOrNull()?.bandoPath } ?: return null
        return NetworkModule.resolveAssetUrl(bandoPath)
    }

    private companion object {
        const val WINDOW_DAYS = 60L
        const val MAX_ITEMS = 40
        const val HISTORY_YEARS = 5L
    }
}
