package org.chessora.app.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.chessora.app.R
import androidx.compose.runtime.DisposableEffect
import org.chessora.app.data.local.ClubPreferences
import org.chessora.app.data.remote.NetworkModule
import org.chessora.app.data.remote.dto.SiteBranding
import org.chessora.app.ui.board.BoardScreen
import org.chessora.app.ui.club.ClubContactsScreen
import org.chessora.app.ui.club.ClubLocationScreen
import org.chessora.app.ui.club.ClubScreen
import org.chessora.app.ui.calendar.BandoViewerScreen
import org.chessora.app.ui.calendar.CalendarScreen
import org.chessora.app.ui.common.AutoSizeText
import org.chessora.app.ui.common.ChessoraCountBadge
import org.chessora.app.ui.common.chessoraViewModel
import org.chessora.app.ui.home.DesktopHomeCallbacks
import org.chessora.app.ui.home.EventsListScreen
import org.chessora.app.ui.auth.CompleteProfileScreen
import org.chessora.app.ui.auth.EmailPendingScreen
import org.chessora.app.ui.auth.ForgotPasswordScreen
import org.chessora.app.ui.auth.LoginEmailScreen
import org.chessora.app.ui.auth.LoginFideScreen
import org.chessora.app.ui.auth.LoginScreen
import org.chessora.app.ui.home.HomeScreen
import org.chessora.app.ui.messaging.ConversationScreen
import org.chessora.app.ui.messaging.MessagingListScreen
import org.chessora.app.ui.messaging.NewMessageScreen
import org.chessora.app.ui.language.LanguagePickerScreen
import org.chessora.app.ui.language.hasChosenLanguage
import org.chessora.app.ui.language.setAppLanguage
import org.chessora.app.ui.more.MoreScreen
import org.chessora.app.ui.news.NewsDetailScreen
import org.chessora.app.ui.news.NewsListScreen
import org.chessora.app.ui.onboarding.MembershipQuestionScreen
import org.chessora.app.ui.onboarding.OnboardingScreen
import org.chessora.app.ui.pairings.LiveTournamentDot
import org.chessora.app.ui.pairings.PairingsScreen
import org.chessora.app.ui.pairings.RoundPublishedOverlay
import org.chessora.app.push.RoundPublishedEvent
import org.chessora.app.push.TournamentRoundEvents
import org.chessora.app.ui.mygames.AddMyGameScreen
import org.chessora.app.ui.mygames.MyGameViewerScreen
import org.chessora.app.ui.mygames.MyGamesListScreen
import org.chessora.app.ui.chessclock.ChessClockScreen
import org.chessora.app.ui.performance.EloRatingType
import org.chessora.app.ui.performance.PerformanceScreen
import org.chessora.app.ui.performance.chesscom.ChessComGameViewerScreen
import org.chessora.app.ui.performance.lichess.LichessGameViewerScreen
import org.chessora.app.ui.profile.ProfilePhotoScreen
import org.chessora.app.ui.ranking.RankingScope
import org.chessora.app.ui.ranking.RankingScreen
import org.chessora.app.ui.registrations.RegistrationsScreen
import org.chessora.app.ui.session.SessionViewModel
import org.chessora.app.ui.settings.IconSettingsScreen
import org.chessora.app.ui.settings.SettingsScreen
import org.chessora.app.ui.settings.VideoChannelSettingsScreen
import org.chessora.app.ui.shop.ShopScreen
import org.chessora.app.ui.splash.SplashScreen
import org.chessora.app.ui.theme.ChessoraGold
import org.chessora.app.ui.tournamentmanager.TournamentManagerListScreen
import org.chessora.app.ui.tournamentmanager.TournamentManagerRoundsScreen
import org.chessora.app.ui.tournaments.TournamentDetailScreen
import org.chessora.app.ui.video.VideoScreen

private data class BottomTab(val route: String, val labelRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val BOTTOM_TABS = listOf(
    BottomTab(ChessoraDestinations.HOME, R.string.nav_home, Icons.Default.Home),
    BottomTab(ChessoraDestinations.NEWS_LIST, R.string.nav_news, Icons.Default.Newspaper),
    BottomTab(ChessoraDestinations.REGISTRATIONS, R.string.nav_registrations, Icons.Default.HowToReg),
    BottomTab(ChessoraDestinations.MESSAGING, R.string.nav_messaging, Icons.AutoMirrored.Filled.Chat),
    BottomTab(ChessoraDestinations.MORE, R.string.nav_more, Icons.Default.MoreHoriz),
)

/**
 * Radice della navigazione dell'app. [SessionViewModel] è creato UNA VOLTA qui
 * (non dentro ogni schermata) e condiviso da tutto il grafo, cosi' il circolo
 * scelto e il branding sopravvivono al passaggio da una tab all'altra - vedi
 * ui/session/SessionViewModel.kt.
 *
 * onboarding è la prima destinazione se non è mai stato scelto un circolo,
 * altrimenti si parte direttamente da Home - la decisione avviene osservando
 * selectedClub (il publicCode), che diventa non-null non appena DataStore
 * emette il valore persistito (o rimane null per sempre se non è mai stato
 * scelto nulla).
 */
@Composable
fun ChessoraNavHost(pendingConversationId: Int? = null, pendingTournamentId: Int? = null, pendingTrainingRoute: String? = null) {
    val navController = rememberNavController()
    var unconsumedConversationId by remember { mutableStateOf(pendingConversationId) }
    var unconsumedTournamentId by remember { mutableStateOf(pendingTournamentId) }
    var unconsumedTrainingRoute by remember { mutableStateOf(pendingTrainingRoute) }
    val sessionViewModel = chessoraViewModel { app -> SessionViewModel(app.repository, app.clubPreferences, app.authPreferences) }
    val selectedClub by sessionViewModel.selectedClub.collectAsState()
    val identityResolved by sessionViewModel.identityResolved.collectAsState()
    val isLoggedIn by sessionViewModel.isLoggedIn.collectAsState()

    // Il token JWT non ha refresh in questa prima versione (vedi ui/auth/): un 401
    // qualunque invalida subito la sessione e riporta al login, da qualunque schermata
    // ci si trovi - l'interceptor OkHttp (data/remote/NetworkModule.kt) non ha accesso a
    // un NavController, quindi registra qui solo la callback.
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    DisposableEffect(Unit) {
        // L'interceptor OkHttp gira su un thread di rete, mai sul main thread: la
        // navigazione va per forza spostata li' con un Handler, altrimenti
        // navController.navigate lancerebbe (o si comporterebbe in modo indefinito).
        NetworkModule.onUnauthorized = {
            mainHandler.post {
                sessionViewModel.onUnauthorized()
                navController.navigate(ChessoraDestinations.AUTH_LOGIN) { popUpTo(0) }
            }
        }
        onDispose { NetworkModule.onUnauthorized = null }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // Utilizzo delle funzioni (scheda "App" della super-amministrazione): una schermata
    // aperta = un utilizzo della sua route (vedi analytics/UsageTracker.kt).
    val usageApp = LocalContext.current.applicationContext as org.chessora.app.ChessoraApplication
    LaunchedEffect(backStackEntry?.id) {
        org.chessora.app.analytics.UsageTracker.track(usageApp, backStackEntry?.destination?.route)
    }
    val displayMode by sessionViewModel.displayMode.collectAsState()
    // Nome del circolo e utente collegato restano visibili anche nei menu e nelle schermate
    // interne (richiesta esplicita), con l'icona Home per tornare alla Home dell'app.
    val showTopBar = currentRoute != null && currentRoute !in ChessoraDestinations.NO_TOP_BAR_ROUTES
    // In visualizzazione desktop la navigazione avviene tramite la griglia di icone della
    // Home (vedi ui/home/HomeScreen.kt), mai dalla bottom bar - nascosta su ogni schermata
    // (la barra superiore con branding/soci/Elo resta invece visibile).
    val showBottomBar = currentRoute in ChessoraDestinations.BOTTOM_BAR_ROUTES && displayMode != ClubPreferences.DISPLAY_MODE_DESKTOP

    // Instradamento automatico oltre lo SPLASH (che decide da solo la prima volta,
    // vedi il composable SPLASH sotto): se da ONBOARDING un circolo risulta già
    // scelto (riavvii a freddo, o back button di sistema durante l'identificazione),
    // salta in avanti fino al punto giusto - HOME solo se anche l'identità è già
    // risolta, altrimenti IDENTITY - senza mai far rivedere l'onboarding.
    LaunchedEffect(selectedClub, currentRoute) {
        if (selectedClub != null && currentRoute == ChessoraDestinations.ONBOARDING) {
            navController.navigate(ChessoraDestinations.HOME) {
                popUpTo(ChessoraDestinations.ONBOARDING) { inclusive = true }
            }
        }
    }

    // Tocco di una notifica di chat (vedi ChessoraFirebaseMessagingService,
    // MainActivity): appena l'app raggiunge una schermata stabile, apre subito
    // quella conversazione - una volta sola (unconsumedConversationId azzerato
    // subito dopo), cosi' un ritorno successivo a HOME non la riapre da capo.
    LaunchedEffect(currentRoute, unconsumedConversationId) {
        val idConversation = unconsumedConversationId
        if (idConversation != null && currentRoute in ChessoraDestinations.BOTTOM_BAR_ROUTES) {
            unconsumedConversationId = null
            navController.navigate(ChessoraDestinations.conversation(idConversation, isClubConversation = false, recipientId = 0, displayName = ""))
        }
    }

    // Tocco di una notifica "turno pubblicato" ricevuta ad app NON in primo piano (vedi
    // ChessoraFirebaseMessagingService/MainActivity) - stesso pattern di
    // unconsumedConversationId sopra, apre direttamente gli abbinamenti di quel torneo.
    LaunchedEffect(currentRoute, unconsumedTournamentId) {
        val idTournament = unconsumedTournamentId
        if (idTournament != null && currentRoute in ChessoraDestinations.BOTTOM_BAR_ROUTES) {
            unconsumedTournamentId = null
            navController.navigate(ChessoraDestinations.tournamentPairings(idTournament))
        }
    }

    // Tocco delle notifiche dell'allenamento (training/AnalysisWorker): "analisi completata"
    // apre Allenamento, "analisi in corso" apre Motore e analisi.
    LaunchedEffect(currentRoute, unconsumedTrainingRoute) {
        val route = unconsumedTrainingRoute
        if (route != null && currentRoute in ChessoraDestinations.BOTTOM_BAR_ROUTES) {
            unconsumedTrainingRoute = null
            navController.navigate(route)
        }
    }

    // Turno pubblicato mentre l'app era già in primo piano (vedi TournamentRoundEvents) -
    // mostrato subito come overlay a tutto schermo, indipendentemente da quale schermata
    // si stia guardando in quel momento (vedi il Box in fondo a questo composable).
    var roundPublishedEvent by remember { mutableStateOf<RoundPublishedEvent?>(null) }
    LaunchedEffect(Unit) {
        TournamentRoundEvents.events.collect { event -> roundPublishedEvent = event }
    }

    // Socio di più circoli nello stesso anno: chiede quale usare, solo su una schermata
    // stabile (mai sopra splash/login).
    val memberClubChoice by sessionViewModel.memberClubChoice.collectAsState()
    memberClubChoice?.let { clubs ->
        if (currentRoute in ChessoraDestinations.BOTTOM_BAR_ROUTES) {
            org.chessora.app.ui.session.MemberClubChoiceDialog(
                clubs = clubs,
                selectedClubCode = selectedClub,
                onChoose = { club -> sessionViewModel.chooseMemberClub(club) },
            )
        }
    }

    val branding by sessionViewModel.branding.collectAsState()
    val identifiedPlayerName by sessionViewModel.identifiedPlayerName.collectAsState()
    val identifiedIdFide by sessionViewModel.identifiedIdFide.collectAsState()
    val identifiedIdFsi by sessionViewModel.identifiedIdFsi.collectAsState()
    val isTournamentManager by sessionViewModel.isTournamentManager.collectAsState()
    val registeredTournamentsCount by sessionViewModel.registeredTournamentsCount.collectAsState()
    val registeredTournamentStartingSoon by sessionViewModel.registeredTournamentStartingSoon.collectAsState()
    val hasTournamentInProgress by sessionViewModel.hasTournamentInProgress.collectAsState()
    val hasManageableTournaments by sessionViewModel.hasManageableTournaments.collectAsState()
    val hasShopItems by sessionViewModel.hasShopItems.collectAsState()
    val unreadMessagesCount by sessionViewModel.unreadMessagesCount.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Simbolino Satispay nella barra con gli ID FIDE/FSI: il circolo scelto ha collegato Satispay.
    var clubHasSatispay by remember { mutableStateOf(false) }
    LaunchedEffect(selectedClub) {
        val club = selectedClub?.takeIf { it != ClubPreferences.PLATFORM_CLUB_CODE }
        clubHasSatispay = club != null &&
            (context.applicationContext as org.chessora.app.ChessoraApplication).repository.isClubSatispayEnabled(club).getOrNull() == true
    }

    // Un torneo può essere (pre)iscritto/ritirato da TournamentDetailScreen, un
    // ViewModel diverso da questo: senza un refresh esplicito il badge sull'icona
    // "Iscrizioni ai tornei" (sotto e in HomeScreen) resterebbe indietro finché non si
    // riavvia l'app - ricaricarlo a ogni cambio di rotta lo mantiene corretto appena si
    // torna su una qualunque schermata dopo aver toccato una preiscrizione.
    LaunchedEffect(currentRoute) {
        sessionViewModel.refreshRegisteredTournamentsCount()
        sessionViewModel.refreshUnreadMessagesCount()
        sessionViewModel.refreshManageableTournaments()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            if (showTopBar) {
                ClubBrandingTopBar(
                    branding = branding,
                    identifiedPlayerName = identifiedPlayerName,
                    identifiedIdFide = identifiedIdFide,
                    identifiedIdFsi = identifiedIdFsi,
                    clubHasSatispay = clubHasSatispay,
                    isTournamentManager = isTournamentManager,
                    // Nessun login/gestione nativa in app (nessun account con password
                    // esiste qui) - apre il wizard nel browser, dove il gestore usa le sue
                    // credenziali separate (create dall'admin del circolo).
                    onManageTournamentsClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.chessora.org/wizard/")))
                    },
                    onHomeClick = if (currentRoute == ChessoraDestinations.HOME) null else {
                        {
                            navController.navigate(ChessoraDestinations.HOME) {
                                popUpTo(ChessoraDestinations.HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    onEngineClick = { navController.navigate(ChessoraDestinations.TRAINING_ENGINE) { launchSingleTop = true } },
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BOTTOM_TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                val badgeCount = when (tab.route) {
                                    ChessoraDestinations.REGISTRATIONS -> registeredTournamentsCount
                                    ChessoraDestinations.MESSAGING -> unreadMessagesCount
                                    else -> 0
                                }
                                // Un torneo InCorso ha priorità sul semplice conteggio: il
                                // pallino lampeggiante segnala qualcosa da guardare ORA
                                // (abbinamenti/classifica), più urgente di un numero statico.
                                if (tab.route == ChessoraDestinations.REGISTRATIONS && hasTournamentInProgress) {
                                    BadgedBox(badge = { LiveTournamentDot(size = 8.dp) }) {
                                        Icon(tab.icon, contentDescription = null)
                                    }
                                } else if (badgeCount > 0) {
                                    BadgedBox(badge = { ChessoraCountBadge(badgeCount) }) {
                                        Icon(tab.icon, contentDescription = null)
                                    }
                                } else {
                                    Icon(tab.icon, contentDescription = null)
                                }
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            // Si parte sempre dallo SPLASH (intro animata, puramente decorativa):
            // decide lui, una volta sola al termine dell'animazione, se andare a
            // ONBOARDING, IDENTITY o HOME in base allo stato già noto - vedi sotto.
            startDestination = ChessoraDestinations.SPLASH,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(ChessoraDestinations.SPLASH) {
                val clubLogoUrl = NetworkModule.resolveAssetUrl(branding?.logoImage)
                val splashBackgroundUri by sessionViewModel.splashBackgroundUri.collectAsState()
                val appRepository = (androidx.compose.ui.platform.LocalContext.current.applicationContext as org.chessora.app.ChessoraApplication).repository
                // Se il primo controllo è fallito, i dati di sessione (branding, identità)
                // caricati all'avvio vanno ricaricati quando il server torna su.
                val serverWasDown = remember { mutableStateOf(false) }
                val checkServer: suspend () -> Boolean = {
                    val reachable = appRepository.isServerReachable()
                    if (!reachable) serverWasDown.value = true
                    else if (serverWasDown.value) sessionViewModel.onServerBackOnline()
                    reachable
                }
                SplashScreen(clubLogoUrl = clubLogoUrl, backgroundUri = splashBackgroundUri, checkServer = checkServer, onFinished = {
                    // Al primissimo avvio in assoluto (nessuna lingua mai scelta) si passa
                    // PRIMA dal selettore lingua, ancora prima del login - vedi
                    // ui/language/AppLanguage.hasChosenLanguage e postLoginDestination sotto
                    // per il resto della logica di instradamento (invariata).
                    val target = if (!hasChosenLanguage()) {
                        ChessoraDestinations.LANGUAGE_PICKER
                    } else {
                        postLoginDestination(isLoggedIn, selectedClub)
                    }
                    navController.navigate(target) {
                        popUpTo(ChessoraDestinations.SPLASH) { inclusive = true }
                    }
                })
            }
            composable(ChessoraDestinations.LANGUAGE_PICKER) {
                LanguagePickerScreen(onSelected = { tag ->
                    setAppLanguage(tag)
                    // setAppLanguage ricrea MainActivity da sé (vedi il commento lì) prima
                    // ancora che questa navigate() abbia effetto - innocuo, la nuova
                    // istanza riparte da SPLASH e rientra qui sotto con hasChosenLanguage()
                    // ormai true, saltando dritto alla destinazione giusta.
                    navController.navigate(postLoginDestination(isLoggedIn, selectedClub)) {
                        popUpTo(ChessoraDestinations.LANGUAGE_PICKER) { inclusive = true }
                    }
                })
            }
            composable(ChessoraDestinations.AUTH_LOGIN) {
                LoginScreen(
                    onLoggedIn = {
                        sessionViewModel.onLoggedIn()
                        navController.navigate(ChessoraDestinations.SPLASH) { popUpTo(0) }
                    },
                    onNeedsProfile = { navController.navigate(ChessoraDestinations.AUTH_COMPLETE_PROFILE) },
                    onLoginEmail = { navController.navigate(ChessoraDestinations.AUTH_LOGIN_EMAIL) },
                )
            }
            composable(ChessoraDestinations.AUTH_LOGIN_EMAIL) {
                LoginEmailScreen(
                    onLoggedIn = {
                        sessionViewModel.onLoggedIn()
                        navController.navigate(ChessoraDestinations.SPLASH) { popUpTo(0) }
                    },
                    onNeedsProfile = { navController.navigate(ChessoraDestinations.AUTH_COMPLETE_PROFILE) },
                    onRegistered = { email ->
                        navController.navigate(ChessoraDestinations.emailPending(email)) {
                            popUpTo(ChessoraDestinations.AUTH_LOGIN)
                        }
                    },
                    onForgotPassword = { navController.navigate(ChessoraDestinations.AUTH_FORGOT_PASSWORD) },
                )
            }
            composable(ChessoraDestinations.AUTH_LOGIN_FIDE) {
                LoginFideScreen(
                    onLoggedIn = {
                        sessionViewModel.onLoggedIn()
                        navController.navigate(ChessoraDestinations.SPLASH) { popUpTo(0) }
                    },
                    onRegistered = { email ->
                        navController.navigate(ChessoraDestinations.emailPending(email)) {
                            popUpTo(ChessoraDestinations.AUTH_LOGIN)
                        }
                    },
                )
            }
            composable(ChessoraDestinations.AUTH_FORGOT_PASSWORD) {
                ForgotPasswordScreen()
            }
            composable(ChessoraDestinations.AUTH_COMPLETE_PROFILE) {
                CompleteProfileScreen(onDone = {
                    sessionViewModel.onLoggedIn()
                    navController.navigate(ChessoraDestinations.SPLASH) { popUpTo(0) }
                })
            }
            composable(
                ChessoraDestinations.AUTH_EMAIL_PENDING,
                arguments = listOf(navArgument("email") { type = NavType.StringType }),
            ) { backStack ->
                val encodedEmail = backStack.arguments?.getString("email") ?: return@composable
                EmailPendingScreen(
                    email = java.net.URLDecoder.decode(encodedEmail, "UTF-8"),
                    onBackToLogin = { navController.navigate(ChessoraDestinations.AUTH_LOGIN) { popUpTo(0) } },
                )
            }
            composable(ChessoraDestinations.MEMBERSHIP_QUESTION) {
                MembershipQuestionScreen(
                    onHasClub = { navController.navigate(ChessoraDestinations.ONBOARDING) },
                    onNoClub = {
                        sessionViewModel.selectClub(ClubPreferences.PLATFORM_CLUB_CODE)
                        navController.navigate(ChessoraDestinations.HOME) {
                            popUpTo(ChessoraDestinations.MEMBERSHIP_QUESTION) { inclusive = true }
                        }
                    },
                )
            }
            composable(ChessoraDestinations.ONBOARDING) {
                OnboardingScreen(onClubSelected = { club ->
                    sessionViewModel.selectClub(club)
                    navController.navigate(ChessoraDestinations.HOME) {
                        popUpTo(ChessoraDestinations.ONBOARDING) { inclusive = true }
                    }
                })
            }
            composable(ChessoraDestinations.HOME) {
                RequireClub(selectedClub) {
                    HomeScreen(
                        // null = eventi di tutti i circoli attivi, non solo del circolo
                        // scelto - "Eventi"/Home classica mostrano sempre tutti i circoli,
                        // quelli del solo circolo selezionato sono ora dentro "Il Circolo"
                        // (vedi CLUB_EVENTS).
                        club = null,
                        onOpenTournament = { idTournament -> navController.navigate(ChessoraDestinations.tournamentDetail(idTournament)) },
                        isPlatformMode = selectedClub == ClubPreferences.PLATFORM_CLUB_CODE,
                        registeredTournamentsCount = registeredTournamentsCount,
                        unreadMessagesCount = unreadMessagesCount,
                        registeredTournamentStartingSoon = registeredTournamentStartingSoon,
                        hasTournamentInProgress = hasTournamentInProgress,
                        hasManageableTournaments = hasManageableTournaments,
                        hasShopItems = hasShopItems,
                        desktop = DesktopHomeCallbacks(
                            onOpenEvents = { navController.navigate(ChessoraDestinations.EVENTS) },
                            onOpenCalendar = { navController.navigate(ChessoraDestinations.CALENDAR) },
                            onOpenNews = { navController.navigate(ChessoraDestinations.NEWS_LIST) },
                            onOpenRegistrations = { navController.navigate(ChessoraDestinations.REGISTRATIONS) },
                            onOpenMessaging = { navController.navigate(ChessoraDestinations.MESSAGING) },
                            onOpenRanking = { navController.navigate(ChessoraDestinations.RANKING) },
                            onOpenPerformance = { navController.navigate(ChessoraDestinations.MY_GAME_MENU) },
                            onOpenMyGames = { navController.navigate(ChessoraDestinations.MY_GAMES) },
                            // Icona "Utilità" (id storico "chessClock"): menu orologio + combinazione 960.
                            onOpenChessClock = { navController.navigate(ChessoraDestinations.UTILITIES) },
                            onOpenClub = { navController.navigate(ChessoraDestinations.CLUB) },
                            onOpenShop = { navController.navigate(ChessoraDestinations.SHOP) },
                            onOpenVideo = { navController.navigate(ChessoraDestinations.VIDEO) },
                            onOpenSettings = { navController.navigate(ChessoraDestinations.SETTINGS) },
                            onOpenHelpFeatures = { navController.navigate(ChessoraDestinations.HELP_FEATURES) },
                            onOpenHelpChangelog = { navController.navigate(ChessoraDestinations.HELP_CHANGELOG) },
                            onOpenTournamentManager = { navController.navigate(ChessoraDestinations.TOURNAMENT_MANAGER_LIST) },
                        ),
                        clubLogoUrl = NetworkModule.resolveAssetUrl(branding?.logoImage),
                    )
                }
            }
            composable(ChessoraDestinations.EVENTS) {
                RequireClub(selectedClub) {
                    EventsListScreen(
                        club = null, // Sempre tutti i circoli - vedi CLUB_EVENTS per quelli del solo circolo.
                        onOpenTournament = { idTournament -> navController.navigate(ChessoraDestinations.tournamentDetail(idTournament)) },
                    )
                }
            }
            composable(
                ChessoraDestinations.TOURNAMENT_DETAIL,
                arguments = listOf(navArgument("idTournament") { type = NavType.IntType }),
            ) { backStack ->
                val idTournament = backStack.arguments?.getInt("idTournament") ?: return@composable
                TournamentDetailScreen(
                    idTournament = idTournament,
                    onLogin = { navController.navigate(ChessoraDestinations.AUTH_LOGIN) },
                    onMessagePlayer = { idPlayer, displayName -> openDirectConversation(scope, sessionViewModel, navController, idPlayer, displayName) },
                    onOpenResults = { id -> navController.navigate(ChessoraDestinations.tournamentPairings(id)) },
                )
            }
            composable(ChessoraDestinations.NEWS_LIST) {
                RequireClub(selectedClub) {
                    NewsListScreen(
                        club = null, // Sempre tutti i circoli - vedi CLUB_NEWS per quelle del solo circolo.
                        onNewsClick = { navController.navigate(ChessoraDestinations.newsDetail(it, club = null)) },
                        mergeAllSources = true, // Un solo elenco: tutti i circoli + news FIDE/globali, ordinate per data.
                    )
                }
            }
            composable(
                ChessoraDestinations.NEWS_DETAIL,
                arguments = listOf(navArgument("idNews") { type = NavType.IntType }, navArgument("club") { type = NavType.StringType }),
            ) { backStack ->
                val idNews = backStack.arguments?.getInt("idNews") ?: return@composable
                val encodedClub = backStack.arguments?.getString("club")
                val club = encodedClub?.takeIf { it != "_all_" }?.let { java.net.URLDecoder.decode(it, "UTF-8") }
                RequireClub(selectedClub) {
                    NewsDetailScreen(club = club, idNews = idNews)
                }
            }
            composable(ChessoraDestinations.CALENDAR) {
                RequireClub(selectedClub) {
                    CalendarScreen(
                        club = null, // Sempre tutti i circoli - vedi CLUB_CALENDAR per quello del solo circolo.
                        onOpenBando = { url -> navController.navigate(ChessoraDestinations.bandoViewer(url)) },
                    )
                }
            }
            composable(
                ChessoraDestinations.BANDO_VIEWER,
                arguments = listOf(navArgument("url") { type = NavType.StringType }),
            ) { backStack ->
                val encodedUrl = backStack.arguments?.getString("url") ?: return@composable
                BandoViewerScreen(url = java.net.URLDecoder.decode(encodedUrl, "UTF-8"))
            }
            composable(
                ChessoraDestinations.PERFORMANCE,
                arguments = listOf(
                    navArgument("focus") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { backStack ->
                val focus = EloRatingType.fromRouteValue(backStack.arguments?.getString("focus"))
                PerformanceScreen(
                    onIdentify = { navController.navigate(ChessoraDestinations.AUTH_LOGIN) },
                    focus = focus,
                    onOpenSettings = { navController.navigate(ChessoraDestinations.SETTINGS) },
                    onOpenLichessGame = { gameId -> navController.navigate(ChessoraDestinations.lichessGameViewer(gameId)) },
                    onOpenChessComGame = { gameId -> navController.navigate(ChessoraDestinations.chessComGameViewer(gameId)) },
                    section = backStack.arguments?.getString("section"),
                )
            }
            composable(ChessoraDestinations.MY_GAME_MENU) {
                org.chessora.app.ui.performance.MyGameMenuScreen(
                    onOpenElo = { navController.navigate(ChessoraDestinations.performance(section = "elo")) },
                    onOpenMyGames = { navController.navigate(ChessoraDestinations.MY_GAMES) },
                    onOpenOnlineGames = { navController.navigate(ChessoraDestinations.performance(section = "online")) },
                    onOpenTraining = { navController.navigate(ChessoraDestinations.TRAINING) },
                    onOpenOpenings = { navController.navigate(ChessoraDestinations.TRAINING_OPENINGS) },
                    onOpenEngine = { navController.navigate(ChessoraDestinations.TRAINING_ENGINE) },
                )
            }
            composable(ChessoraDestinations.TRAINING) {
                org.chessora.app.ui.training.TrainingHomeScreen(
                    onOpenQuiz = { navController.navigate(ChessoraDestinations.TRAINING_QUIZ) },
                    onOpenPuzzle = { theme -> navController.navigate(ChessoraDestinations.trainingPuzzle(theme)) },
                    onOpenOpenings = { navController.navigate(ChessoraDestinations.TRAINING_OPENINGS) },
                    onOpenEngine = { navController.navigate(ChessoraDestinations.TRAINING_ENGINE) },
                    onOpenLichessGame = { gameId -> navController.navigate(ChessoraDestinations.lichessGameViewer(gameId)) },
                )
            }
            composable(ChessoraDestinations.TRAINING_QUIZ) {
                org.chessora.app.ui.training.QuizScreen(onBack = { navController.popBackStack() })
            }
            composable(
                ChessoraDestinations.TRAINING_PUZZLE,
                arguments = listOf(navArgument("theme") { type = NavType.StringType }),
            ) { backStack ->
                org.chessora.app.ui.training.PuzzleScreen(initialTheme = backStack.arguments?.getString("theme") ?: "daily")
            }
            composable(ChessoraDestinations.TRAINING_OPENINGS) {
                org.chessora.app.ui.training.OpeningsScreen(onOpenEngine = { navController.navigate(ChessoraDestinations.TRAINING_ENGINE) })
            }
            composable(ChessoraDestinations.TRAINING_ENGINE) {
                org.chessora.app.ui.training.EngineSettingsScreen()
            }
            composable(ChessoraDestinations.MY_GAMES) {
                MyGamesListScreen(
                    onIdentify = { navController.navigate(ChessoraDestinations.AUTH_LOGIN) },
                    onAddGame = { navController.navigate(ChessoraDestinations.MY_GAMES_ADD) },
                    onImportPhoto = { navController.navigate(ChessoraDestinations.MY_GAMES_IMPORT_PHOTO) },
                    onOpenGame = { id -> navController.navigate(ChessoraDestinations.myGameViewer(id)) },
                    // PDF già in PendingChatShare: si sceglie il destinatario e la chat lo invia.
                    onShareToChat = { navController.navigate(ChessoraDestinations.NEW_MESSAGE) },
                )
            }
            composable(ChessoraDestinations.CHESS_CLOCK) {
                ChessClockScreen(onBack = { navController.popBackStack() })
            }
            composable(ChessoraDestinations.UTILITIES) {
                org.chessora.app.ui.utilities.UtilitiesMenuScreen(
                    onOpenClock = { navController.navigate(ChessoraDestinations.CHESS_CLOCK) },
                    onOpenChess960 = { navController.navigate(ChessoraDestinations.CHESS960) },
                )
            }
            composable(ChessoraDestinations.CHESS960) {
                org.chessora.app.ui.utilities.Chess960Screen()
            }
            composable(ChessoraDestinations.MY_GAMES_ADD) {
                AddMyGameScreen(onSaved = { navController.popBackStack() })
            }
            composable(ChessoraDestinations.MY_GAMES_IMPORT_PHOTO) {
                org.chessora.app.ui.mygames.ScoresheetImportScreen(
                    onContinue = { navController.navigate(ChessoraDestinations.MY_GAMES_ADD_FROM_PHOTO) },
                )
            }
            composable(ChessoraDestinations.MY_GAMES_ADD_FROM_PHOTO) {
                // Salvata la partita si torna all'elenco, saltando la schermata della foto.
                AddMyGameScreen(fromPhoto = true, onSaved = { navController.popBackStack(ChessoraDestinations.MY_GAMES, inclusive = false) })
            }
            composable(
                ChessoraDestinations.MY_GAME_VIEWER,
                arguments = listOf(navArgument("id") { type = NavType.IntType }),
            ) { backStack ->
                val id = backStack.arguments?.getInt("id") ?: return@composable
                MyGameViewerScreen(
                    gameId = id,
                    onEdit = { gameId -> navController.navigate(ChessoraDestinations.myGameEdit(gameId)) },
                    onDeleted = { navController.popBackStack() },
                )
            }
            composable(
                ChessoraDestinations.MY_GAME_EDIT,
                arguments = listOf(navArgument("id") { type = NavType.IntType }),
            ) { backStack ->
                val id = backStack.arguments?.getInt("id") ?: return@composable
                AddMyGameScreen(gameId = id, onSaved = { navController.popBackStack() })
            }
            composable(
                ChessoraDestinations.LICHESS_GAME_VIEWER,
                arguments = listOf(navArgument("gameId") { type = NavType.StringType }),
            ) { backStack ->
                val gameId = backStack.arguments?.getString("gameId") ?: return@composable
                LichessGameViewerScreen(gameId = gameId)
            }
            composable(
                ChessoraDestinations.CHESSCOM_GAME_VIEWER,
                arguments = listOf(navArgument("gameId") { type = NavType.StringType }),
            ) { backStack ->
                val gameId = backStack.arguments?.getString("gameId") ?: return@composable
                ChessComGameViewerScreen(gameId = gameId)
            }
            composable(ChessoraDestinations.PROFILE_PHOTO) {
                ProfilePhotoScreen(onIdentify = { navController.navigate(ChessoraDestinations.AUTH_LOGIN) })
            }
            composable(ChessoraDestinations.REGISTRATIONS) {
                // Le iscrizioni ai tornei (orga.TournamentPlayerRegistrations) non sono
                // legate a un circolo - a differenza delle altre schermate qui, non
                // serve RequireClub: funziona identica anche in modalità piattaforma.
                RegistrationsScreen(
                    onIdentify = { navController.navigate(ChessoraDestinations.AUTH_LOGIN) },
                    // Un torneo InCorso non è più raggiungibile per (dis)iscriversi -
                    // porta invece ad abbinamenti/classifica (vedi ui/pairings/).
                    onOpenTournament = { idTournament, isInProgress ->
                        val route = if (isInProgress) ChessoraDestinations.tournamentPairings(idTournament) else ChessoraDestinations.tournamentDetail(idTournament)
                        navController.navigate(route)
                    },
                )
            }
            composable(
                ChessoraDestinations.TOURNAMENT_PAIRINGS,
                arguments = listOf(navArgument("idTournament") { type = NavType.IntType }),
            ) { backStack ->
                val idTournament = backStack.arguments?.getInt("idTournament") ?: return@composable
                PairingsScreen(idTournament = idTournament)
            }
            composable(ChessoraDestinations.TOURNAMENT_MANAGER_LIST) {
                TournamentManagerListScreen(
                    onOpenTournament = { idTournament, turni -> navController.navigate(ChessoraDestinations.tournamentManagerRounds(idTournament, turni)) },
                )
            }
            composable(
                ChessoraDestinations.TOURNAMENT_MANAGER_ROUNDS,
                arguments = listOf(
                    navArgument("idTournament") { type = NavType.IntType },
                    navArgument("turni") { type = NavType.IntType },
                ),
            ) { backStack ->
                val idTournament = backStack.arguments?.getInt("idTournament") ?: return@composable
                val turni = backStack.arguments?.getInt("turni") ?: 0
                TournamentManagerRoundsScreen(idTournament = idTournament, totalRounds = turni)
            }
            composable(ChessoraDestinations.RANKING) {
                // Solo Nazionale/Assoluta - la classifica di Circolo è ora dentro "Il
                // Circolo" (vedi CLUB_RANKING), non più duplicata qui.
                RankingScreen(club = null, scopes = listOf(RankingScope.NAZIONALE, RankingScope.ASSOLUTA))
            }
            composable(ChessoraDestinations.MESSAGING) {
                MessagingListScreen(
                    onOpenConversation = { conversation ->
                        navController.navigate(
                            // recipientId = l'altro socio per le dirette: serve alla chat per
                            // sapere subito se c'è un blocco (invio disabilitato).
                            ChessoraDestinations.conversation(conversation.idConversation, conversation.isClubConversation, conversation.otherIdPlayer ?: 0, conversation.displayName),
                        )
                    },
                    onNewMessage = { navController.navigate(ChessoraDestinations.NEW_MESSAGE) },
                    onIdentify = { navController.navigate(ChessoraDestinations.AUTH_LOGIN) },
                )
            }
            composable(ChessoraDestinations.NEW_MESSAGE) {
                NewMessageScreen(
                    onSelectPlayer = { idPlayer, displayName ->
                        navController.navigate(ChessoraDestinations.conversation(-1, isClubConversation = false, recipientId = idPlayer, displayName = displayName)) {
                            popUpTo(ChessoraDestinations.MESSAGING)
                        }
                    },
                    onSelectClub = { idClub, displayName ->
                        navController.navigate(ChessoraDestinations.conversation(-1, isClubConversation = true, recipientId = idClub, displayName = displayName)) {
                            popUpTo(ChessoraDestinations.MESSAGING)
                        }
                    },
                )
            }
            composable(
                ChessoraDestinations.CONVERSATION,
                arguments = listOf(
                    navArgument("idConversation") { type = NavType.IntType },
                    navArgument("isClubConversation") { type = NavType.BoolType },
                    navArgument("recipientId") { type = NavType.IntType },
                    navArgument("displayName") { type = NavType.StringType },
                ),
            ) { backStack ->
                val idConversation = backStack.arguments?.getInt("idConversation") ?: return@composable
                val isClubConversation = backStack.arguments?.getBoolean("isClubConversation") ?: false
                val recipientId = backStack.arguments?.getInt("recipientId") ?: 0
                val encodedName = backStack.arguments?.getString("displayName") ?: ""
                val displayName = java.net.URLDecoder.decode(encodedName, "UTF-8")
                ConversationScreen(idConversation = idConversation, isClubConversation = isClubConversation, recipientId = recipientId, displayName = displayName)
            }
            composable(ChessoraDestinations.MORE) {
                MoreScreen(
                    onCalendarClick = { navController.navigate(ChessoraDestinations.CALENDAR) },
                    onRankingClick = { navController.navigate(ChessoraDestinations.RANKING) },
                    onPerformanceClick = { navController.navigate(ChessoraDestinations.MY_GAME_MENU) },
                    onChessClockClick = { navController.navigate(ChessoraDestinations.CHESS_CLOCK) },
                    onClubClick = { navController.navigate(ChessoraDestinations.CLUB) },
                    onShopClick = { navController.navigate(ChessoraDestinations.SHOP) },
                    onVideoClick = { navController.navigate(ChessoraDestinations.VIDEO) },
                    onSettingsClick = { navController.navigate(ChessoraDestinations.SETTINGS) },
                    isPlatformMode = selectedClub == ClubPreferences.PLATFORM_CLUB_CODE,
                    clubLogoUrl = NetworkModule.resolveAssetUrl(branding?.logoImage),
                )
            }
            composable(ChessoraDestinations.CLUB) {
                RequireClub(selectedClub) { club ->
                    ClubScreen(
                        club = club,
                        onOpenDirettivo = { navController.navigate(ChessoraDestinations.BOARD) },
                        onOpenStatuto = { url -> navController.navigate(ChessoraDestinations.bandoViewer(url)) },
                        onOpenContatti = { navController.navigate(ChessoraDestinations.CLUB_CONTACTS) },
                        onOpenLocation = { navController.navigate(ChessoraDestinations.CLUB_LOCATION) },
                        onOpenEvents = { navController.navigate(ChessoraDestinations.CLUB_EVENTS) },
                        onOpenCalendar = { navController.navigate(ChessoraDestinations.CLUB_CALENDAR) },
                        onOpenVideo = { navController.navigate(ChessoraDestinations.CLUB_VIDEO) },
                        onOpenNews = { navController.navigate(ChessoraDestinations.CLUB_NEWS) },
                        onOpenRanking = { navController.navigate(ChessoraDestinations.CLUB_RANKING) },
                    )
                }
            }
            composable(ChessoraDestinations.CLUB_CONTACTS) {
                RequireClub(selectedClub) { club -> ClubContactsScreen(club = club) }
            }
            composable(ChessoraDestinations.CLUB_LOCATION) {
                RequireClub(selectedClub) { club -> ClubLocationScreen(club = club) }
            }
            composable(ChessoraDestinations.CLUB_EVENTS) {
                RequireClub(selectedClub) { club ->
                    EventsListScreen(
                        club = club,
                        onOpenTournament = { idTournament -> navController.navigate(ChessoraDestinations.tournamentDetail(idTournament)) },
                    )
                }
            }
            composable(ChessoraDestinations.CLUB_CALENDAR) {
                RequireClub(selectedClub) { club ->
                    CalendarScreen(
                        club = club,
                        onOpenBando = { url -> navController.navigate(ChessoraDestinations.bandoViewer(url)) },
                    )
                }
            }
            composable(ChessoraDestinations.CLUB_VIDEO) {
                RequireClub(selectedClub) { club -> VideoScreen(club = club) }
            }
            composable(ChessoraDestinations.CLUB_NEWS) {
                RequireClub(selectedClub) { club ->
                    NewsListScreen(
                        club = club,
                        onNewsClick = { navController.navigate(ChessoraDestinations.newsDetail(it, club = club)) },
                        // mergeAllSources = false (default): solo le news di questo circolo.
                    )
                }
            }
            composable(ChessoraDestinations.CLUB_RANKING) {
                RequireClub(selectedClub) { club -> RankingScreen(club = club, scopes = listOf(RankingScope.CIRCOLO)) }
            }
            composable(ChessoraDestinations.BOARD) {
                RequireClub(selectedClub) { club ->
                    BoardScreen(
                        club = club,
                        onOpenConversation = { idPlayer, displayName -> openDirectConversation(scope, sessionViewModel, navController, idPlayer, displayName) },
                    )
                }
            }
            composable(ChessoraDestinations.SHOP) {
                RequireClub(selectedClub) { club -> ShopScreen(club = club) }
            }
            composable(ChessoraDestinations.VIDEO) {
                // Sempre tutti i circoli - vedi CLUB_VIDEO per quelli del solo circolo.
                RequireClub(selectedClub) { VideoScreen(club = null) }
            }
            composable(ChessoraDestinations.SETTINGS) {
                SettingsScreen(
                    club = selectedClub,
                    identifiedPlayerName = identifiedPlayerName,
                    onChangeClub = {
                        // Azzera PRIMA il circolo in memoria (SessionViewModel.clearSelectedClub):
                        // se selectedClub fosse ancora quello vecchio quando arriviamo su
                        // ONBOARDING, la guardia più sopra (pensata solo per i riavvii a
                        // freddo con circolo già scelto) rimbalzerebbe subito indietro senza
                        // far vedere il selettore.
                        sessionViewModel.clearSelectedClub()
                        navController.navigate(ChessoraDestinations.ONBOARDING) {
                            popUpTo(0) // svuota tutto il back stack: si riparte da zero col nuovo circolo
                        }
                    },
                    onLogout = {
                        sessionViewModel.logout()
                        navController.navigate(ChessoraDestinations.AUTH_LOGIN) { popUpTo(0) }
                    },
                    onAccountDeleted = {
                        // Account già cancellato sul server: azzera tutto il locale (anche
                        // l'identità del socio, a differenza di "Esci") e torna al login.
                        sessionViewModel.resetAllSettings()
                        navController.navigate(ChessoraDestinations.AUTH_LOGIN) { popUpTo(0) }
                    },
                    onResetSettings = {
                        sessionViewModel.resetAllSettings()
                        navController.navigate(ChessoraDestinations.AUTH_LOGIN) { popUpTo(0) }
                    },
                    onOpenProfilePhoto = { navController.navigate(ChessoraDestinations.PROFILE_PHOTO) },
                    onOpenIconSettings = { navController.navigate(ChessoraDestinations.ICON_SETTINGS) },
                    onOpenVideoChannelSettings = { navController.navigate(ChessoraDestinations.VIDEO_CHANNEL_SETTINGS) },
                )
            }
            composable(ChessoraDestinations.ICON_SETTINGS) {
                IconSettingsScreen(isPlatformMode = selectedClub == ClubPreferences.PLATFORM_CLUB_CODE)
            }
            composable(ChessoraDestinations.VIDEO_CHANNEL_SETTINGS) {
                VideoChannelSettingsScreen()
            }
            composable(ChessoraDestinations.HELP_FEATURES) {
                org.chessora.app.ui.help.HelpFeaturesScreen()
            }
            composable(ChessoraDestinations.HELP_CHANGELOG) {
                org.chessora.app.ui.help.HelpChangelogScreen()
            }
        }
    }
    roundPublishedEvent?.let { event ->
        RoundPublishedOverlay(event = event, onDismiss = { roundPublishedEvent = null })
    }
    }
}

/** Dove andare dopo SPLASH (o dopo aver scelto la lingua al primo avvio): accesso
 * obbligatorio (vedi ui/auth/), AUTH_LOGIN prima di tutto se non già loggati.
 * selectedClub viene già valorizzato da AuthSessionPersister quando il login risolve un
 * circolo (socio riconosciuto) - se resta null dopo un login riuscito, l'utente non è
 * socio di alcun circolo e sceglie solo quale contenuto sfogliare
 * (MembershipQuestionScreen). */
private fun postLoginDestination(isLoggedIn: Boolean, selectedClub: String?): String = when {
    !isLoggedIn -> ChessoraDestinations.AUTH_LOGIN
    selectedClub == null -> ChessoraDestinations.MEMBERSHIP_QUESTION
    else -> ChessoraDestinations.HOME
}

/** Apre la messaggistica con [idPlayer]: se esiste già una conversazione diretta la apre
 * (storico incluso), altrimenti apre il flusso "nuovo messaggio" (idConversation = -1,
 * come prima) - usato sia dal Direttivo sia dall'elenco iscritti di un torneo, cosi' non
 * si crea mai una seconda chat con la stessa persona per errore. */
private fun openDirectConversation(
    scope: kotlinx.coroutines.CoroutineScope,
    sessionViewModel: SessionViewModel,
    navController: androidx.navigation.NavController,
    idPlayer: Int,
    displayName: String,
) {
    scope.launch {
        val existing = sessionViewModel.resolveDirectConversationId(idPlayer)
        navController.navigate(ChessoraDestinations.conversation(existing ?: -1, isClubConversation = false, recipientId = idPlayer, displayName = displayName))
    }
}

/**
 * Barra in alto con nome e logo del circolo scelto (docs/android-app-spec.md
 * §4: "Aspetto dell'app adattato al tema/branding del circolo scelto"). Mostra
 * solo il nome del brand Chessora finché [branding] non è ancora stato
 * caricato da GET /api/site-settings (vedi SessionViewModel.loadBranding). Il
 * numero soci è mostrato tra parentesi subito dopo il nome del circolo (es.
 * "Circolo Scacchi Torino (125 soci)"), non più in una riga separata.
 *
 * Sotto la barra, allineato a sinistra: il nome dell'utente loggato (se valorizzato,
 * vedi ui/auth/) - i punteggi Elo non sono più mostrati qui (restano in "Andamento
 * Elo", raggiungibile da Altro/griglia desktop).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ClubBrandingTopBar(
    branding: SiteBranding?,
    identifiedPlayerName: String? = null,
    identifiedIdFide: Int? = null,
    identifiedIdFsi: Int? = null,
    clubHasSatispay: Boolean = false,
    isTournamentManager: Boolean = false,
    onManageTournamentsClick: () -> Unit = {},
    /** Icona Home a sinistra del nome del circolo: null sulla Home stessa (non serve). */
    onHomeClick: (() -> Unit)? = null,
    /** Tocco dell'indicatore "motore in funzione" (analisi in background, vedi training/). */
    onEngineClick: () -> Unit = {},
) {
    Column {
        TopAppBar(
            actions = { org.chessora.app.ui.training.EngineRunningIndicator(onClick = onEngineClick) },
            navigationIcon = {
                if (onHomeClick != null) {
                    // Icona Home dentro un cerchio con una leggera ombra (su richiesta esplicita).
                    androidx.compose.material3.Surface(
                        onClick = onHomeClick,
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shadowElevation = 4.dp,
                        tonalElevation = 2.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ChessoraGold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .padding(start = 8.dp, end = 4.dp)
                            .size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Home,
                                contentDescription = stringResource(R.string.nav_home_app),
                                tint = ChessoraGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            },
            title = {
                val clubName = branding?.let { "${it.namePrefix}${it.nameHighlight}" }?.takeIf { it.isNotBlank() }
                val title = clubName ?: stringResource(R.string.app_name)
                // Mai a capo su due righe (vedi AutoSizeText): un nome circolo lungo si
                // restringe invece di spezzarsi. Niente più icona/logo davanti al nome
                // (rimosso su richiesta esplicita, era il navigationIcon di questo
                // TopAppBar), né il numero di soci (rimosso su richiesta esplicita).
                AutoSizeText(title)
            },
        )
        if (identifiedPlayerName != null) {
            // Barra a piena larghezza (da bordo a bordo, non più un chip arrotondato
            // inserito con margini) alta poco più del testo che contiene - su
            // richiesta esplicita.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(start = 16.dp, end = 16.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IdentifiedBadgeContent(
                    name = identifiedPlayerName,
                    idFide = identifiedIdFide,
                    idFsi = identifiedIdFsi,
                    modifier = Modifier.weight(1f),
                )
                if (clubHasSatispay) SatispayMark()
                if (isTournamentManager) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = stringResource(R.string.manage_tournaments),
                        tint = ChessoraGold,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .clickable(onClick = onManageTournamentsClick)
                            .padding(6.dp),
                    )
                }
            }
        }
    }
}

/** Simbolino "il circolo accetta Satispay": il simbolo ufficiale (res/drawable/ic_satispay.xml)
 * su un tondo bianco, che lo stacca dallo sfondo colorato della barra con gli ID FIDE/FSI. */
@Composable
private fun SatispayMark() {
    // Al tocco: finestra che spiega che dall'app si può pagare con Satispay.
    var showInfo by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .padding(start = 2.dp)
            .clickable { showInfo = true }
            .padding(4.dp)
            .size(20.dp)
            .background(androidx.compose.ui.graphics.Color.White, androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_satispay),
            contentDescription = stringResource(R.string.club_satispay_enabled),
            modifier = Modifier.size(14.dp),
        )
    }
    if (showInfo) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showInfo = false },
            icon = {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_satispay),
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                )
            },
            title = { Text(stringResource(R.string.satispay_info_title)) },
            text = { Text(stringResource(R.string.satispay_info_text)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showInfo = false }) {
                    Text(stringResource(R.string.satispay_info_ok))
                }
            },
        )
    }
}

@Composable
private fun IdentifiedBadgeContent(name: String, idFide: Int? = null, idFsi: Int? = null, modifier: Modifier = Modifier) {
    // Il nome può arrivare in due formati (vedi AuthSessionPersister): "Cognome, Nome"
    // per un socio risolto da anagrafica FIDE, "Nome Cognome" per un amatoriale
    // (nome/cognome digitati alla registrazione) - senza distinguerli, il primo formato
    // mostrava "Cognome," (con la virgola, tagliato) invece del vero nome proprio.
    val trimmed = name.trim()
    val firstName = if (trimmed.contains(',')) {
        trimmed.substringAfter(',').trim().substringBefore(' ').ifBlank { trimmed.substringBefore(',') }
    } else {
        trimmed.substringBefore(' ')
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = firstName,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(start = 6.dp),
        )
        // ID FIDE e tessera FSI, se presenti, accanto al nome (su una riga, mai a capo).
        val ids = listOfNotNull(idFide?.let { "FIDE $it" }, idFsi?.let { "FSI $it" }).joinToString(" · ")
        if (ids.isNotEmpty()) {
            Text(
                text = "· $ids",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}


/**
 * Piccola guardia usata da ogni schermata che richiede un circolo scelto:
 * se per qualche motivo si arriva qui con club ancora null (es. onboarding
 * saltato con back button di sistema), mostra semplicemente nulla invece di
 * far crashare la schermata - in pratica non dovrebbe mai succedere perché la
 * navigazione verso queste route parte sempre da un punto che ha già un
 * circolo scelto, ma è una rete di sicurezza a basso costo.
 */
@Composable
private fun RequireClub(club: String?, content: @Composable (String) -> Unit) {
    if (club != null) content(club)
}
