package org.chessora.app.ui.home

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.EventNote
import org.chessora.app.ui.help.HelpChoiceDialog
import org.chessora.app.ui.theme.ChessoraGold
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import org.chessora.app.ui.common.ClubLogoChip
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.chessora.app.R
import org.chessora.app.data.local.ClubPreferences
import org.chessora.app.data.remote.NetworkModule
import org.chessora.app.data.remote.dto.NewsArticle
import org.chessora.app.ui.common.BackgroundImageWithScrim
import org.chessora.app.ui.common.ChessoraCountBadge
import org.chessora.app.ui.common.UiState
import org.chessora.app.ui.common.UiStateContent
import org.chessora.app.ui.common.chessoraViewModel
import org.chessora.app.ui.pairings.LiveTournamentDot

/**
 * Voci di navigazione mostrate come icone quando l'utente ha scelto la
 * "Visualizzazione desktop" in Impostazioni (vedi ClubPreferences.displayMode) - stesse
 * destinazioni già raggiungibili da bottom bar/ui/more/MoreScreen.kt, solo un layout Home
 * alternativo: le singole schermate di destinazione restano invariate.
 */
data class DesktopHomeCallbacks(
    val onOpenEvents: () -> Unit,
    val onOpenCalendar: () -> Unit,
    val onOpenNews: () -> Unit,
    val onOpenRegistrations: () -> Unit,
    val onOpenMessaging: () -> Unit,
    val onOpenRanking: () -> Unit,
    val onOpenPerformance: () -> Unit,
    val onOpenMyGames: () -> Unit,
    val onOpenChessClock: () -> Unit,
    val onOpenClub: () -> Unit,
    val onOpenShop: () -> Unit,
    val onOpenVideo: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenHelpFeatures: () -> Unit,
    val onOpenHelpChangelog: () -> Unit,
    val onOpenTournamentManager: () -> Unit,
)

@Composable
fun HomeScreen(
    club: String?,
    onOpenTournament: (Int) -> Unit,
    desktop: DesktopHomeCallbacks,
    isPlatformMode: Boolean = false,
    registeredTournamentsCount: Int = 0,
    unreadMessagesCount: Int = 0,
    registeredTournamentStartingSoon: LocalDateTime? = null,
    hasTournamentInProgress: Boolean = false,
    /** Vedi DESKTOP_ICON_DESCRIPTORS - SessionViewModel.hasManageableTournaments: nasconde
     * l'icona "Gestione tornei" quando l'organizzatore self-service non ha nessun torneo
     * InCorso da gestire. */
    hasManageableTournaments: Boolean = false,
    /** Vedi DESKTOP_ICON_DESCRIPTORS - SessionViewModel.hasShopItems: nasconde l'icona
     * "Negozio" quando il circolo non ha ancora nessun articolo in vendita. */
    hasShopItems: Boolean = false,
    /** Logo del circolo (già risolto in URL assoluto) mostrato sull'icona "Il Circolo"
     * al posto di un'icona generica - null finché il circolo non ne ha caricato uno. */
    clubLogoUrl: String? = null,
) {
    val viewModel = chessoraViewModel { app -> HomeViewModel(app.repository, app.clubPreferences) }
    val displayMode by viewModel.displayMode.collectAsState()
    val desktopBackgroundUri by viewModel.desktopBackgroundUri.collectAsState()
    val desktopIconOrder by viewModel.desktopIconOrder.collectAsState()
    val desktopHiddenIcons by viewModel.desktopHiddenIcons.collectAsState()
    val showInfoShine by viewModel.showInfoShine.collectAsState()
    val useGraphicIcons by viewModel.useGraphicIcons.collectAsState()

    if (displayMode == ClubPreferences.DISPLAY_MODE_DESKTOP) {
        // Serve solo qui (non in modalità classica, dove EventsListScreen carica già gli
        // stessi dati con un ViewModel/istanza separata) - solo per sapere se l'evento
        // più vicino comincia a breve, per il conto alla rovescia sull'icona "Eventi"
        // (vedi DesktopHomeGrid/DesktopIconTile).
        val state by viewModel.state.collectAsState()
        LaunchedEffect(club) { viewModel.load(club) }
        val nextEventStart = (state as? UiState.Success)?.data?.upcoming?.firstOrNull()
            ?.let { runCatching { LocalDateTime.parse(it.startDateTime) }.getOrNull() }

        Box(modifier = Modifier.fillMaxSize()) {
            // Come SplashScreen: se l'utente non ha scelto un proprio sfondo da
            // Impostazioni, mostra quello incluso nell'app invece di lasciare la griglia
            // su sfondo vuoto.
            if (desktopBackgroundUri != null) {
                BackgroundImageWithScrim(uri = desktopBackgroundUri!!)
            } else {
                BackgroundImageWithScrim(painter = painterResource(R.drawable.desktop_background_default))
            }
            DesktopHomeGrid(
                desktop = desktop,
                isPlatformMode = isPlatformMode,
                iconOrder = desktopIconOrder,
                hiddenIcons = desktopHiddenIcons,
                onReorder = viewModel::setDesktopIconOrder,
                registeredTournamentsCount = registeredTournamentsCount,
                unreadMessagesCount = unreadMessagesCount,
                registeredTournamentStartingSoon = registeredTournamentStartingSoon,
                hasTournamentInProgress = hasTournamentInProgress,
                hasManageableTournaments = hasManageableTournaments,
                hasShopItems = hasShopItems,
                nextEventStart = nextEventStart,
                clubLogoUrl = clubLogoUrl,
                showInfoShine = showInfoShine,
                onInfoOpened = viewModel::markInfoSeen,
                useGraphicIcons = useGraphicIcons,
            )
        }
    } else {
        EventsListScreen(club = club, onOpenTournament = onOpenTournament)
    }
}

/** Elenco eventi in ordine cronologico - contenuto della Home in visualizzazione classica
 * (vedi [HomeScreen]), raggiungibile anche dalla griglia di icone (route EVENTS, tile
 * "Eventi") quando la Home è in visualizzazione desktop. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun EventsListScreen(club: String?, onOpenTournament: (Int) -> Unit) {
    val viewModel = chessoraViewModel { app -> HomeViewModel(app.repository, app.clubPreferences) }
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    // Dal desktop (club == null, tutti i circoli) in coda agli eventi compaiono anche i
    // tornei in rete; da "Il Circolo" > Eventi (club valorizzato) solo quelli del circolo.
    val withNetwork = club == null
    val listState = rememberLazyListState()

    LaunchedEffect(club) { viewModel.load(club) }
    // Tornare qui dal dettaglio di un torneo (dopo una (pre)iscrizione/ritiro) non
    // ricrea questo ViewModel - senza questo, il segno di spunta resterebbe quello di
    // prima di aver toccato "Preiscriviti"/"Ritira".
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshRegisteredIds() }

    // Schede "Da giocare" / "Passati": i passati vengono dallo storico (tornei conclusi
    // compresi), caricato la prima volta che si apre la scheda.
    val history by viewModel.history.collectAsState()
    var showPast by rememberSaveable(club) { mutableStateOf(false) }
    val searching = query.isNotBlank()
    LaunchedEffect(showPast, club) { if (showPast) viewModel.loadHistory(club) }

    UiStateContent(state = state, onRetry = { viewModel.load(club) }) { data ->
        // Da giocare: prossimi eventi in ordine cronologico. Passati: finiti prima di oggi,
        // dal più recente al più vecchio. La ricerca filtra la scheda aperta.
        val today = remember { LocalDate.now() }
        val past = remember(history, today) {
            history?.filter { e ->
                val end = runCatching { LocalDateTime.parse(e.endDateTime).toLocalDate() }.getOrNull()
                end != null && end.isBefore(today)
            }
        }
        val filtered = remember(data.upcoming, past, showPast, query) {
            (if (showPast) past.orEmpty() else data.upcoming)
                .filter { !searching || it.title.contains(query.trim(), ignoreCase = true) }
        }
        val loadingPast = showPast && history == null
        val network = if (withNetwork && !showPast) rememberNetworkEvents(query, listState) else null
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                SegmentedButton(
                    selected = !showPast,
                    onClick = { showPast = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) { Text(stringResource(R.string.events_tab_upcoming)) }
                SegmentedButton(
                    selected = showPast,
                    onClick = { showPast = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) { Text(stringResource(R.string.events_tab_past)) }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                placeholder = { Text(stringResource(R.string.home_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
            )
            if (loadingPast) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            } else if (filtered.isEmpty() && network == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            query.isNotBlank() -> stringResource(R.string.home_no_results)
                            showPast -> stringResource(R.string.events_no_past)
                            else -> stringResource(R.string.home_no_upcoming)
                        }
                    )
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    item(key = "club-header") {
                        Text(
                            stringResource(if (showPast) R.string.events_past_header else R.string.home_upcoming_appointments),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    if (filtered.isEmpty()) {
                        item(key = "club-empty") {
                            Text(
                                when {
                                    query.isNotBlank() -> stringResource(R.string.home_no_results)
                                    showPast -> stringResource(R.string.events_no_past)
                                    else -> stringResource(R.string.home_no_upcoming)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    itemsIndexed(filtered, key = { _, event -> event.key }) { index, event ->
                        AppointmentCard(
                            event = event,
                            isNext = index == 0 && query.isBlank() && !showPast,
                            // Desktop (Tornei&Eventi, club == null) e passati: niente conto alla rovescia.
                            showCountdown = !withNetwork && !showPast,
                            isRegistered = event.tournamentIds.any { it in data.registeredTournamentIds },
                            onClick = {
                                val idTournament = event.idTournament
                                if (idTournament != null) {
                                    onOpenTournament(idTournament)
                                } else {
                                    scope.launch {
                                        val bandoUrl = viewModel.resolveBandoUrl(event, club)
                                        if (bandoUrl != null) {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(bandoUrl)))
                                        } else {
                                            Toast.makeText(context, context.getString(R.string.home_no_bando), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                        )
                    }
                    network?.let { (netVm, netState) ->
                        networkEventsSection(netVm, netState) { url ->
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                }
            }
        }
    }
}

private data class DesktopIcon(
    val id: String,
    val labelRes: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
    /** Numero mostrato come badge sull'icona (0 = nessun badge) - solo "Iscrizioni ai
     * tornei" ne ha uno per ora, vedi DesktopHomeGrid. */
    val badgeCount: Int = 0,
    /** Orario del torneo preiscritto/evento più vicino, se esiste - il conto alla
     * rovescia (mm:ss) sull'icona compare da solo quando si entra nell'ultima ora prima
     * dell'inizio (vedi [rememberIconCountdownText] su DesktopIconTile), non subito al
     * passaggio di questo valore da null a non-null. */
    val countdownTarget: LocalDateTime? = null,
    /** True per "I miei tornei" quando almeno un torneo preiscritto è InCorso - mostra il
     * pallino verde lampeggiante (vedi ui/pairings/LiveTournamentDot), stesso linguaggio
     * visivo di tourn.chessora.org per un torneo live. */
    val showLiveDot: Boolean = false,
    /** Se non null, mostrata al posto di [icon] (usata solo per "Il Circolo": il logo
     * del circolo invece di un'icona generica, vedi DesktopIconTile). */
    val iconUrl: String? = null,
    /** Immagine illustrata (Impostazioni → "Usa grafica", vedi [GRAPHIC_ICONS]) mostrata al
     * posto di [icon]; null = icona vettoriale. */
    val graphicRes: Int? = null,
)

/** Icone illustrate per "Usa grafica", per id (stessi id di DESKTOP_ICON_DESCRIPTORS, più
 * le tessere fisse in basso). "board" (Il Circolo) non c'è: mostra già il logo del circolo. */
private val GRAPHIC_ICONS = mapOf(
    "events" to R.drawable.gfx_icon_events,
    "calendar" to R.drawable.gfx_icon_calendar,
    "news" to R.drawable.gfx_icon_news,
    "registrations" to R.drawable.gfx_icon_registrations,
    "ranking" to R.drawable.gfx_icon_ranking,
    "performance" to R.drawable.gfx_icon_performance,
    "myGames" to R.drawable.gfx_icon_my_games,
    "chessClock" to R.drawable.gfx_icon_chess_clock,
    "shop" to R.drawable.gfx_icon_shop,
    // Icona con il volto di Alessio Boraso sospesa in attesa della sua autorizzazione: per ora
    // sempre la scacchiera (l'immagine è in ChessoraAndroid/design/pending/gfx_icon_video.png).
    "video" to R.drawable.gfx_icon_video_alt,
    "tournamentManager" to R.drawable.gfx_icon_tournament_manager,
    "messaging" to R.drawable.gfx_icon_messaging,
    "settings" to R.drawable.gfx_icon_settings,
    "info" to R.drawable.gfx_icon_info,
)

/**
 * Descrittore statico di una icona della griglia Home desktop - id stabile usato per
 * persistere ordine/visibilità (vedi ClubPreferences.desktopIconOrder/desktopHiddenIcons)
 * e per l'elenco riordinabile di ui/settings/IconSettingsScreen.kt. Messaggi e
 * Impostazioni NON compaiono qui: restano ancorate agli angoli in basso per scelta
 * esplicita, non fanno parte dell'ordine/visibilità personalizzabile.
 */
data class DesktopIconDescriptor(
    val id: String,
    val labelRes: Int,
    val icon: ImageVector,
    /** true = l'icona non ha senso in "modalità piattaforma" (nessun circolo scelto,
     * vedi ClubPreferences.isPlatformMode) e viene sempre esclusa in quel caso, a
     * prescindere da ordine/visibilità salvati. */
    val hiddenInPlatformMode: Boolean = false,
)

val DESKTOP_ICON_DESCRIPTORS = listOf(
    DesktopIconDescriptor("events", R.string.desktop_icon_events, Icons.AutoMirrored.Filled.EventNote),
    DesktopIconDescriptor("calendar", R.string.more_calendar, Icons.Default.CalendarMonth, hiddenInPlatformMode = true),
    DesktopIconDescriptor("news", R.string.nav_news, Icons.Default.Newspaper),
    DesktopIconDescriptor("registrations", R.string.nav_registrations, Icons.Default.HowToReg),
    DesktopIconDescriptor("ranking", R.string.nav_ranking, Icons.Default.Leaderboard),
    // "Il mio gioco": apre il menu con Andamento Elo, partite di persona ("Le mie partite",
    // non più un'icona a sé) e partite online - vedi ui/performance/MyGameMenuScreen.kt.
    DesktopIconDescriptor("performance", R.string.more_performance, Icons.AutoMirrored.Filled.ShowChart),
    // "Utilità" (prima "Orologio", id invariato per non perdere ordine/visibilità salvati):
    // apre il menu con orologio e combinazione 960 - vedi ui/utilities/.
    DesktopIconDescriptor("chessClock", R.string.desktop_icon_utilities, Icons.Default.Timer),
    DesktopIconDescriptor("board", R.string.nav_club, Icons.Default.Groups, hiddenInPlatformMode = true),
    DesktopIconDescriptor("shop", R.string.desktop_icon_shop, Icons.Default.ShoppingCart, hiddenInPlatformMode = true),
    DesktopIconDescriptor("video", R.string.desktop_icon_video, Icons.Default.PlayCircle, hiddenInPlatformMode = true),
    // Self-service (claim automatica al primo apertura, vedi ChessoraRepository.
    // ensureOrganizerAuth) - ha senso anche in modalità piattaforma, quindi nessun
    // hiddenInPlatformMode. Da non confondere con l'icona trofeo di isTournamentManager
    // in ChessoraNavHost (ruolo "Responsabile dei tornei", apre il wizard: tutt'altro).
    DesktopIconDescriptor("tournamentManager", R.string.nav_tournament_manager, Icons.AutoMirrored.Filled.Assignment),
)

/** Applica ordine personalizzato e icone nascoste (vedi ClubPreferences) all'elenco di
 * default: un id salvato ma non più tra [defaults] (es. modalità piattaforma) viene
 * ignorato, uno nuovo non ancora salvato in [order] viene accodato in fondo. */
private fun applyIconPreferences(
    defaults: List<DesktopIconDescriptor>,
    order: List<String>,
    hidden: Set<String>,
): List<DesktopIconDescriptor> {
    val visible = defaults.filter { it.id !in hidden }
    if (order.isEmpty()) return visible
    val byId = visible.associateBy { it.id }
    return order.mapNotNull { byId[it] } + visible.filter { it.id !in order }
}

private fun callbackFor(id: String, desktop: DesktopHomeCallbacks): (() -> Unit)? = when (id) {
    "events" -> desktop.onOpenEvents
    "calendar" -> desktop.onOpenCalendar
    "news" -> desktop.onOpenNews
    "registrations" -> desktop.onOpenRegistrations
    "ranking" -> desktop.onOpenRanking
    "performance" -> desktop.onOpenPerformance
    "myGames" -> desktop.onOpenMyGames
    "chessClock" -> desktop.onOpenChessClock
    "board" -> desktop.onOpenClub
    "shop" -> desktop.onOpenShop
    "video" -> desktop.onOpenVideo
    "tournamentManager" -> desktop.onOpenTournamentManager
    else -> null
}

private const val DESKTOP_GRID_COLUMNS = 3
private val DESKTOP_GRID_SPACING = 12.dp

/**
 * Griglia riordinabile trascinando le icone con un dito (tieni premuto e sposta), pensata
 * per sentirsi come la Home di Android: al tocco prolungato una piccola vibrazione
 * ([HapticFeedbackType.LongPress]) conferma la presa, l'icona trascinata si "alza"
 * (zoom + ombra, entrambi animati con la stessa molla vivace) e SEGUE LIBERAMENTE IL DITO
 * per tutta la durata del trascinamento (nessun riordino delle altre icone finché non la
 * rilasci - restano ferme, a differenza di una versione precedente che le "spostava"
 * già durante il trascinamento). Solo al rilascio si calcola la cella più vicina
 * (riga/colonna a partire dalla posizione ATTUALE dell'icona, clampate separatamente ai
 * bordi della griglia così un rilascio vicino al bordo non "sborda" mai nella riga sopra/
 * sotto per un riporto della divisione intera) e l'icona vi si "sistema" con una piccola
 * molla ([spring]), mentre le altre scorrono nella loro nuova posizione con
 * un'animazione fluida ([Modifier.animateItem]). Il nuovo ordine viene persistito solo al
 * rilascio ([onReorder]).
 */
@Composable
private fun DesktopHomeGrid(
    desktop: DesktopHomeCallbacks,
    isPlatformMode: Boolean,
    iconOrder: List<String>,
    hiddenIcons: Set<String>,
    onReorder: (List<String>) -> Unit,
    registeredTournamentsCount: Int = 0,
    unreadMessagesCount: Int = 0,
    /** Orario del torneo preiscritto più vicino se è OGGI (il conto alla rovescia vero e
     * proprio scatta solo nell'ultima ora, vedi DesktopIcon.countdownTarget) - vedi
     * SessionViewModel.registeredTournamentStartingSoon. */
    registeredTournamentStartingSoon: LocalDateTime? = null,
    /** Vedi DesktopIcon.showLiveDot - SessionViewModel.hasTournamentInProgress. */
    hasTournamentInProgress: Boolean = false,
    /** Orario dell'evento più vicino in calendario, qualunque esso sia - vedi
     * HomeScreen (che lo risolve solo in modalità desktop, dove EventsListScreen non è
     * montata e non lo caricherebbe altrimenti). */
    nextEventStart: LocalDateTime? = null,
    /** Vedi HomeScreen - SessionViewModel.hasManageableTournaments: "tournamentManager"
     * compare solo se true, indipendentemente da ordine/nascondimento salvati (a
     * differenza di hiddenInPlatformMode, questo dipende da un dato caricato, non da una
     * modalità fissa). */
    hasManageableTournaments: Boolean = false,
    /** Vedi HomeScreen - SessionViewModel.hasShopItems: "shop" compare solo se true,
     * stesso spirito di [hasManageableTournaments]. */
    hasShopItems: Boolean = false,
    /** Vedi HomeScreen - il logo del circolo mostrato sull'icona "Il Circolo" (id
     * "board") al posto di un'icona generica. */
    clubLogoUrl: String? = null,
    /** Vedi HomeViewModel.showInfoShine / markInfoSeen. */
    showInfoShine: Boolean = false,
    onInfoOpened: () -> Unit = {},
    /** Impostazioni → "Usa grafica": vedi [GRAPHIC_ICONS]. */
    useGraphicIcons: Boolean = true,
) {
    // Icona "Video": la scelta a caso tra due grafiche è sospesa (vedi GRAPHIC_ICONS["video"]).
    val videoAlt = false
    fun graphicFor(id: String): Int? = when {
        !useGraphicIcons -> null
        else -> GRAPHIC_ICONS[id]
    }
    // Messaggi e Impostazioni sono ancorate agli angoli in basso (sinistra/destra), non
    // parte della griglia scorrevole - posizione fissa richiesta esplicitamente, non
    // riordinabili/nascondibili da Impostazioni > Icone Home.
    val baseIcons = remember(desktop, isPlatformMode, iconOrder, hiddenIcons, registeredTournamentsCount, registeredTournamentStartingSoon, hasTournamentInProgress, nextEventStart, hasManageableTournaments, hasShopItems, clubLogoUrl, useGraphicIcons, videoAlt) {
        val defaults = DESKTOP_ICON_DESCRIPTORS
            .filter { !(isPlatformMode && it.hiddenInPlatformMode) }
            .filter { it.id != "tournamentManager" || hasManageableTournaments }
            .filter { it.id != "shop" || hasShopItems }
        applyIconPreferences(defaults, iconOrder, hiddenIcons).mapNotNull { descriptor ->
            callbackFor(descriptor.id, desktop)?.let { onClick ->
                val badgeCount = if (descriptor.id == "registrations") registeredTournamentsCount else 0
                val countdownTarget = when (descriptor.id) {
                    "registrations" -> registeredTournamentStartingSoon
                    // Niente conto alla rovescia su Tornei&Eventi (su richiesta).
                    else -> null
                }
                val showLiveDot = descriptor.id == "registrations" && hasTournamentInProgress
                val iconUrl = if (descriptor.id == "board") clubLogoUrl else null
                DesktopIcon(descriptor.id, descriptor.labelRes, descriptor.icon, onClick, badgeCount, countdownTarget, showLiveDot, iconUrl, graphicFor(descriptor.id))
            }
        }
    }
    // Durante un trascinamento è questa lista, non [baseIcons], a decidere l'ordine
    // mostrato a schermo (aggiornata subito, prima che il DataStore confermi la
    // scrittura - altrimenti l'icona trascinata "scatterebbe" indietro al rilascio).
    var icons by remember(baseIcons) { mutableStateOf(baseIcons) }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var cellStepPx by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val spacingPx = with(density) { DESKTOP_GRID_SPACING.toPx() }
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val liftSpec = remember { spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(DESKTOP_GRID_COLUMNS),
            modifier = Modifier
                .weight(1f)
                .padding(16.dp)
                .onSizeChanged { size ->
                    val cellWidthPx = (size.width - spacingPx * (DESKTOP_GRID_COLUMNS - 1)) / DESKTOP_GRID_COLUMNS
                    cellStepPx = cellWidthPx + spacingPx
                },
            horizontalArrangement = Arrangement.spacedBy(DESKTOP_GRID_SPACING),
            verticalArrangement = Arrangement.spacedBy(DESKTOP_GRID_SPACING),
        ) {
            items(icons, key = { it.id }) { entry ->
                val isDragging = draggingId == entry.id
                // Un Animatable (non un semplice mutableStateOf) perché al rilascio l'offset
                // residuo deve tornare a zero con una piccola animazione (animateTo) invece di
                // scattare - durante il trascinamento attivo si usa invece snapTo, che non
                // anima: il dito deve essere seguito senza alcun ritardo percepibile.
                val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
                val scale by animateFloatAsState(if (isDragging) 1.08f else 1f, animationSpec = liftSpec, label = "desktopIconScale")
                val elevation by animateFloatAsState(if (isDragging) 12f else 0f, animationSpec = liftSpec, label = "desktopIconElevation")

                DesktopIconTile(
                    entry,
                    modifier = Modifier
                        .then(if (isDragging) Modifier else Modifier.animateItem())
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = elevation
                            translationX = offset.value.x
                            translationY = offset.value.y
                        }
                        .zIndex(if (isDragging) 1f else 0f)
                        .pointerInput(entry.id, icons) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingId = entry.id
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDrag = { change, amount ->
                                    // Nessun calcolo di cella qui: durante il trascinamento l'icona segue
                                    // il dito liberamente, punto e basta - il riordino avviene solo al
                                    // rilascio (onDragEnd).
                                    change.consume()
                                    coroutineScope.launch { offset.snapTo(offset.value + amount) }
                                },
                                onDragEnd = {
                                    draggingId = null
                                    val finalOffset = offset.value
                                    val step = cellStepPx
                                    val currentIndex = icons.indexOfFirst { it.id == entry.id }
                                    // Compenso da applicare con snapTo PRIMA della molla verso zero (nella
                                    // stessa coroutine, per garantire l'ordine: Animatable ammette una sola
                                    // operazione alla volta, un secondo launch separato potrebbe intrecciarsi).
                                    var settleFrom = finalOffset
                                    if (step > 0f && currentIndex != -1) {
                                        // Riga/colonna ATTUALI dell'icona trascinata, non un indice piatto: il
                                        // target è calcolato clampando riga e colonna separatamente ai bordi
                                        // della griglia, cosi' un rilascio vicino al bordo non "sborda" mai
                                        // nella riga sopra/sotto per effetto del riporto della divisione intera.
                                        val currentRow = currentIndex / DESKTOP_GRID_COLUMNS
                                        val currentCol = currentIndex % DESKTOP_GRID_COLUMNS
                                        val colDelta = (finalOffset.x / step).roundToInt()
                                        val rowDelta = (finalOffset.y / step).roundToInt()
                                        val maxRow = icons.lastIndex / DESKTOP_GRID_COLUMNS
                                        val targetCol = (currentCol + colDelta).coerceIn(0, DESKTOP_GRID_COLUMNS - 1)
                                        val targetRow = (currentRow + rowDelta).coerceIn(0, maxRow)
                                        val targetIndex = (targetRow * DESKTOP_GRID_COLUMNS + targetCol).coerceIn(0, icons.lastIndex)
                                        if (targetIndex != currentIndex) {
                                            icons = icons.toMutableList().apply { add(targetIndex, removeAt(currentIndex)) }
                                            // La cella è cambiata: la molla deve partire dalla posizione visiva
                                            // attuale (dove il dito l'ha lasciata) rispetto alla NUOVA cella,
                                            // altrimenti l'icona scatterebbe di colpo prima di animare.
                                            settleFrom = finalOffset - Offset(x = (targetCol - currentCol) * step, y = (targetRow - currentRow) * step)
                                        }
                                        onReorder(icons.map { it.id })
                                    }
                                    coroutineScope.launch {
                                        offset.snapTo(settleFrom)
                                        offset.animateTo(Offset.Zero, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                    }
                                },
                                onDragCancel = {
                                    draggingId = null
                                    coroutineScope.launch { offset.animateTo(Offset.Zero) }
                                },
                            )
                        },
                )
            }
        }
        var showHelpDialog by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Più piccole delle icone della griglia sopra - restano comunque ancorate
            // agli angoli, solo più discrete.
            DesktopIconTile(
                DesktopIcon("messaging", R.string.nav_messaging, Icons.AutoMirrored.Filled.Chat, desktop.onOpenMessaging, unreadMessagesCount, graphicRes = graphicFor("messaging")),
                modifier = Modifier.weight(1f, fill = false).widthIn(max = 104.dp),
                compact = true,
            )
            // Info in mezzo (la lingua, che prima stava qui come bandierina, ora si
            // cambia da Impostazioni): apre la scelta tra "cosa puoi fare" e novità.
            InfoTile(
                graphicRes = graphicFor("info"),
                showShine = showInfoShine,
                onClick = {
                    onInfoOpened()
                    showHelpDialog = true
                },
                modifier = Modifier.weight(1f, fill = false).widthIn(max = 104.dp),
            )
            DesktopIconTile(
                DesktopIcon("settings", R.string.settings_title, Icons.Default.Settings, desktop.onOpenSettings, graphicRes = graphicFor("settings")),
                modifier = Modifier.weight(1f, fill = false).widthIn(max = 104.dp),
                compact = true,
            )
        }
        if (showHelpDialog) {
            HelpChoiceDialog(
                onOpenFeatures = desktop.onOpenHelpFeatures,
                onOpenChangelog = desktop.onOpenHelpChangelog,
                onDismiss = { showHelpDialog = false },
            )
        }
    }
}

/** Tile "Info" della riga in basso: icona "i" bianca su un cerchio dorato sfumato. Se
 * [showShine] (prima apertura dopo un aggiornamento, finché non viene toccata - vedi
 * HomeViewModel.showInfoShine) ci passa sopra periodicamente un riflesso di luce
 * diagonale per attirare l'attenzione sulle novità. */
@Composable
private fun InfoTile(showShine: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, graphicRes: Int? = null) {
    val shape = CardDefaults.shape
    Card(onClick = onClick, shape = shape, modifier = modifier.aspectRatio(1f).clip(shape).infoShine(showShine)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (graphicRes != null) {
                Image(painterResource(graphicRes), contentDescription = null, modifier = Modifier.size(GRAPHIC_COMPACT_SIZE))
            } else Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFFF3D27A), ChessoraGold, Color(0xFFB8860B)))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "i",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                )
            }
            Text(
                stringResource(R.string.info_tile_label),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** Riflesso di luce: una banda chiara diagonale attraversa il contenuto da sinistra a
 * destra in 1,4 s, poi pausa di 2,2 s, all'infinito. Disegnato SOPRA il contenuto
 * (drawWithContent) e ritagliato dalla forma della card (clip prima di questo modifier). */
private fun Modifier.infoShine(enabled: Boolean): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "infoShine")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1400, delayMillis = 2200, easing = LinearEasing)),
        label = "infoShineProgress",
    )
    drawWithContent {
        drawContent()
        // Banda verticale (gradiente orizzontale) ruotata di 20°: parte del tutto fuori a
        // sinistra e finisce del tutto fuori a destra, così durante la pausa non resta
        // nessuna velatura visibile.
        val band = size.width * 0.45f
        val x = -size.width * 0.5f - band + (size.width * 2f + 2 * band) * progress
        rotate(degrees = 20f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent),
                    startX = x - band / 2,
                    endX = x + band / 2,
                ),
                topLeft = Offset(-size.width, -size.height),
                size = androidx.compose.ui.geometry.Size(size.width * 3, size.height * 3),
            )
        }
    }
}

@Composable
private fun DesktopIconTile(entry: DesktopIcon, modifier: Modifier = Modifier, compact: Boolean = false) {
    val iconSize = if (compact) 24.dp else 36.dp
    val labelStyle = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
    Card(onClick = entry.onClick, modifier = modifier.aspectRatio(1f)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Un torneo InCorso ha priorità sul semplice conteggio preiscrizioni: il
            // pallino lampeggiante segnala qualcosa da guardare ORA (abbinamenti/
            // classifica), più urgente di un numero statico.
            if (entry.showLiveDot) {
                BadgedBox(badge = { LiveTournamentDot(size = 10.dp) }) {
                    TileIcon(entry, iconSize)
                }
            } else if (entry.badgeCount > 0) {
                BadgedBox(badge = { ChessoraCountBadge(entry.badgeCount) }) {
                    TileIcon(entry, iconSize)
                }
            } else {
                TileIcon(entry, iconSize)
            }
            entry.countdownTarget?.let { target ->
                val countdownText = rememberIconCountdownText(target)
                if (countdownText != null) {
                    Text(
                        countdownText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Text(
                stringResource(entry.labelRes),
                style = labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // Meno spazio sopra quando l'icona è già grande (logo del circolo, vedi
                // TileIcon) - lascia posto alla scritta invece di spingerla fuori dal
                // riquadro.
                modifier = Modifier.padding(top = if (entry.iconUrl != null || entry.graphicRes != null) 2.dp else 8.dp),
            )
        }
    }
}

@Composable
private fun TileIcon(entry: DesktopIcon, size: androidx.compose.ui.unit.Dp) {
    if (entry.iconUrl != null) {
        // Il logo del circolo (icona "Il Circolo") si vede meglio grande - più delle
        // icone vettoriali generiche, su richiesta esplicita. offset() (non padding:
        // padding non ammette valori negativi, va in crash - BUG REALE trovato in
        // produzione il 28/09/2026, l'app non partiva più) lo sposta verso l'alto nel
        // riquadro, lasciando spazio sotto per la scritta (che altrimenti, con
        // un'icona così grande, finiva tagliata fuori dal riquadro - vedi anche il
        // padding ridotto sopra la Text in DesktopIconTile). Intero, mai ritagliato in un
        // cerchio (i loghi con scritte perdevano metà del testo), largo quasi quanto la
        // tessera: i loghi dei siti sono spesso orizzontali (PoliTO è 2:1).
        ClubLogoChip(
            url = entry.iconUrl,
            modifier = Modifier.offset(y = (-6).dp).fillMaxWidth(0.88f).height(size * 1.6f),
        )
    } else if (entry.graphicRes != null) {
        // Illustrazione a colori: più grande dell'icona vettoriale, ha dettagli da vedere.
        Image(painterResource(entry.graphicRes), contentDescription = null, modifier = Modifier.size(size * 1.6f))
    } else {
        Icon(entry.icon, contentDescription = null, modifier = Modifier.size(size))
    }
}

/** Dimensione dell'illustrazione nelle tessere piccole in basso (24dp × 1.6, come TileIcon). */
private val GRAPHIC_COMPACT_SIZE = 38.dp

/** Conto alla rovescia mm:ss verso [target], visibile SOLO nell'ultima ora prima
 * dell'orario (null altrimenti - né troppo presto né a evento già iniziato, vedi
 * DesktopIconTile). Ricalcolato ogni secondo mentre l'icona è a schermo, cosi' compare
 * da solo appena si entra nella finestra di un'ora senza bisogno di ricomporre la
 * schermata da un'altra causa. */
@Composable
private fun rememberIconCountdownText(target: LocalDateTime): String? {
    var text by remember(target) { mutableStateOf<String?>(null) }
    LaunchedEffect(target) {
        while (true) {
            val remaining = Duration.between(LocalDateTime.now(), target)
            text = if (!remaining.isNegative && remaining.seconds <= 3600) {
                "%02d:%02d".format(remaining.seconds / 60, remaining.seconds % 60)
            } else {
                null
            }
            if (remaining.isNegative) break
            delay(1000)
        }
    }
    return text
}

@Composable
private fun AppointmentCard(event: UpcomingEvent, isNext: Boolean, isRegistered: Boolean, onClick: () -> Unit, showCountdown: Boolean = true) {
    val imageUrl = NetworkModule.resolveAssetUrl(event.tournamentImmagineCopertinaPath)
    // Con un'immagine di sfondo il testo va forzato chiaro (leggibile sopra lo scrim
    // scuro sempre applicato) invece di seguire il tema/i colori "isNext" di sotto.
    val onImageColor = Color.White
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        colors = if (imageUrl != null) {
            CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = onImageColor)
        } else if (isNext) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Box {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.45f)))
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        event.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    when {
                        isRegistered -> Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.home_registered_check),
                            tint = if (imageUrl != null) onImageColor else MaterialTheme.colorScheme.primary,
                        )
                        // Un lucchetto sostituisce il segno di spunta quando le iscrizioni
                        // non sono (ancora, o più) aperte - non ha senso mostrarlo se il
                        // chiamante è già preiscritto (caso sopra).
                        event.registrationsOpen == false -> Icon(
                            Icons.Default.Lock,
                            contentDescription = stringResource(R.string.home_registrations_locked),
                            tint = if (imageUrl != null) onImageColor else MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Text(formatEventRange(event), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
                if (event.organizzatore != null || event.registeredPlayersCount != null) {
                    Row(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        event.organizzatore?.let {
                            Text(
                                stringResource(R.string.home_organizer, it),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        event.registeredPlayersCount?.let {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(
                                    stringResource(R.string.home_registered_players_count, it),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                            }
                        }
                    }
                }
                // Conto alla rovescia solo negli Eventi del circolo, non in Tornei&Eventi del
                // desktop (su richiesta) - vedi showCountdown in EventsListScreen.
                if (isNext && showCountdown) {
                    CountdownTimer(event.startDateTime)
                }
            }
        }
    }
}

/**
 * Conto alla rovescia "d'impatto" per il prossimo appuntamento: sempre tutte e
 * quattro le unità (giorni/ore/minuti/secondi), ciascuna in un riquadro con
 * numero grande - non solo una riga di testo piccola, come richiesto.
 */
@Composable
private fun CountdownTimer(eventDateTime: String) {
    val target = remember(eventDateTime) { runCatching { LocalDateTime.parse(eventDateTime) }.getOrNull() } ?: return
    var days by remember(eventDateTime) { mutableStateOf(0L) }
    var hours by remember(eventDateTime) { mutableStateOf(0L) }
    var minutes by remember(eventDateTime) { mutableStateOf(0L) }
    var seconds by remember(eventDateTime) { mutableStateOf(0L) }
    var expired by remember(eventDateTime) { mutableStateOf(false) }

    LaunchedEffect(eventDateTime) {
        while (true) {
            val duration = Duration.between(LocalDateTime.now(), target)
            if (duration.isNegative) {
                expired = true
                break
            }
            days = duration.toDays()
            hours = duration.toHours() % 24
            minutes = duration.toMinutes() % 60
            seconds = duration.seconds % 60
            delay(1000)
        }
    }

    if (expired) return

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CountdownUnit(value = days, label = stringResource(R.string.home_countdown_days), modifier = Modifier.weight(1f))
        CountdownUnit(value = hours, label = stringResource(R.string.home_countdown_hours), modifier = Modifier.weight(1f))
        CountdownUnit(value = minutes, label = stringResource(R.string.home_countdown_minutes), modifier = Modifier.weight(1f))
        CountdownUnit(value = seconds, label = stringResource(R.string.home_countdown_seconds), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CountdownUnit(value: Long, label: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary)
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = value.toString().padStart(2, '0'),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

private val eventDateFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.ITALIAN)

private fun formatEventRange(event: UpcomingEvent): String {
    val start = runCatching { LocalDateTime.parse(event.startDateTime) }.getOrNull()
    val end = runCatching { LocalDateTime.parse(event.endDateTime) }.getOrNull()
    val startLabel = start?.toLocalDate()?.format(eventDateFormatter)?.replaceFirstChar { it.uppercase() } ?: event.startDateTime
    val withTime = if (event.startTime.isNotBlank()) "$startLabel, ore ${event.startTime}" else startLabel
    if (end == null || start == null || end.toLocalDate() == start.toLocalDate()) return withTime
    val endLabel = end.toLocalDate().format(eventDateFormatter)
    return "$startLabel – $endLabel"
}

@Composable
fun NewsSummaryCard(article: NewsArticle, onClick: () -> Unit) {
    val imageUrl = NetworkModule.resolveAssetUrl(article.image)
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = if (imageUrl != null) 12.dp else 0.dp)) {
                Text(article.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                if (article.excerpt.isNotBlank()) {
                    Text(article.excerpt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
