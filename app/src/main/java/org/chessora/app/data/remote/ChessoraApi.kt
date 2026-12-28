package org.chessora.app.data.remote

import org.chessora.app.data.remote.dto.BoardMember
import org.chessora.app.data.remote.dto.CalendarEvent
import org.chessora.app.data.remote.dto.ChatMessage
import org.chessora.app.data.remote.dto.CheckFideResultDto
import org.chessora.app.data.remote.dto.ClubDirectoryItem
import org.chessora.app.data.remote.dto.ClubRosterEntryDto
import org.chessora.app.data.remote.dto.ClubSearchResult
import org.chessora.app.data.remote.dto.CompletePlayerProfileRequestDto
import org.chessora.app.data.remote.dto.ConversationSummary
import org.chessora.app.data.remote.dto.EventType
import org.chessora.app.data.remote.dto.EmptyRequestBody
import org.chessora.app.data.remote.dto.EntrantDto
import org.chessora.app.data.remote.dto.EventoBandoInfo
import org.chessora.app.data.remote.dto.FidePlayerSearchResultDto
import org.chessora.app.data.remote.dto.ForgotPasswordRequestDto
import org.chessora.app.data.remote.dto.GoogleLoginRequestDto
import org.chessora.app.data.remote.dto.GoogleLoginResponseDto
import org.chessora.app.data.remote.dto.GoogleReviewsResponse
import org.chessora.app.data.remote.dto.MarkReadRequest
import org.chessora.app.data.remote.dto.MeDto
import org.chessora.app.data.remote.dto.SetMyClubRequestDto
import org.chessora.app.data.remote.dto.MessagingPlayerSettings
import org.chessora.app.data.remote.dto.PlayerAuthResponseDto
import org.chessora.app.data.remote.dto.PlayerLoginRequestDto
import org.chessora.app.data.remote.dto.RegisterResponseDto
import org.chessora.app.data.remote.dto.RegisterWithEmailRequestDto
import org.chessora.app.data.remote.dto.RegisterWithFideRequestDto
import org.chessora.app.data.remote.dto.ResendConfirmationRequestDto
import org.chessora.app.data.remote.dto.NetworkNewsItem
import org.chessora.app.data.remote.dto.NewsArticle
import org.chessora.app.data.remote.dto.OrganizerLoginResponseDto
import org.chessora.app.data.remote.dto.PerformanceHistoryDto
import org.chessora.app.data.remote.dto.NewsComment
import org.chessora.app.data.remote.dto.PlayerSearchResult
import org.chessora.app.data.remote.dto.RankingResponse
import org.chessora.app.data.remote.dto.SendMessageRequest
import org.chessora.app.data.remote.dto.StartClubConversationRequest
import org.chessora.app.data.remote.dto.SetMessagingPlayerSettingsRequest
import org.chessora.app.data.remote.dto.HideConversationsRequest
import org.chessora.app.data.remote.dto.BlockPlayerRequest
import org.chessora.app.data.remote.dto.BlockStatus
import org.chessora.app.data.remote.dto.SendAttachmentResult
import org.chessora.app.data.remote.dto.SetAppVersionRequest
import org.chessora.app.data.remote.dto.StartConversationResult
import org.chessora.app.data.remote.dto.StartDirectConversationRequest
import org.chessora.app.data.remote.dto.RegisterDeviceRequest
import org.chessora.app.data.remote.dto.ReportDeliveryRequest
import org.chessora.app.data.remote.dto.ReportUsageRequest
import org.chessora.app.data.remote.dto.ResolveClubResponse
import org.chessora.app.data.remote.dto.ShopHasProducts
import org.chessora.app.data.remote.dto.ShopProduct
import org.chessora.app.data.remote.dto.SiteSettings
import org.chessora.app.data.remote.dto.StandingsRow
import org.chessora.app.data.remote.dto.TournamentPrizes
import org.chessora.app.data.remote.dto.SubmitResultRequestDto
import org.chessora.app.data.remote.dto.TournamentViewStateDto
import org.chessora.app.data.remote.dto.TournamentPreRegistrationResult
import org.chessora.app.data.remote.dto.TournamentFeeInfo
import org.chessora.app.data.remote.dto.StartedPayment
import org.chessora.app.data.remote.dto.OnlinePaymentStatus
import org.chessora.app.data.remote.dto.RegisteredPlayer
import org.chessora.app.data.remote.dto.TournamentRound
import org.chessora.app.data.remote.dto.TournamentSummary
import org.chessora.app.data.remote.dto.VideoNewsItem
import org.chessora.app.data.remote.dto.LichessSettings
import org.chessora.app.data.remote.dto.PlayerGame
import org.chessora.app.data.remote.dto.SaveGameRequest
import org.chessora.app.data.remote.dto.SetChessComSettingsRequest
import org.chessora.app.data.remote.dto.SetLichessSettingsRequest
import org.chessora.app.data.remote.dto.SetVideoChannelPreferencesRequest
import org.chessora.app.data.remote.dto.VideoChannelPreference
import org.chessora.app.data.remote.dto.VideoFeedItem
import org.chessora.app.data.remote.dto.VideoRow
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Specchio 1:1 di docs/android-app-spec.md §6 (repository server Chessora,
 * https://api.chessora.org). La maggior parte degli endpoint qui sotto resta
 * pubblica/senza autenticazione, MA l'app ora HA un vero login (Google/ID FIDE/
 * email+password, vedi ui/auth/) - gli endpoint sotto "api/auth" e "api/me" (vedi
 * sezione dedicata) richiedono un Bearer token, allegato automaticamente
 * dall'interceptor in NetworkModule quando presente (vedi data/local/AuthSession.kt).
 * Se un endpoint nuovo viene aggiunto lato server, questa è la prima cosa da
 * estendere - dopodiché il DTO corrispondente in data/remote/dto/ e infine il
 * punto di chiamata in data/repository/ChessoraRepository.kt.
 *
 * Eccezione alla regola sopra: la sezione "Gestione tornei (organizzatore)" in fondo
 * chiama endpoint "…/admin" reali, ma con un SECONDO token (ruolo GestoreTornei/Admin,
 * ottenuto via la claim self-service api/tourn-organizers/claim - vedi
 * data/local/OrganizerSession.kt), passato esplicitamente come @Header("Authorization")
 * su ogni chiamata invece che tramite l'interceptor di default: non va MAI confuso con
 * il Bearer giocatore di cui sopra. Endpoint "api/platform/…" (admin di piattaforma,
 * tutt'altra cosa) restano invece fuori scope.
 */
interface ChessoraApi {

    // ---------- Autenticazione (ui/auth/) ----------

    /** Login con email o ID FIDE (numerico, come stringa) + password. */
    @POST("api/auth/player-login")
    suspend fun playerLogin(@Body request: PlayerLoginRequestDto): PlayerAuthResponseDto

    /** Verifica il Google ID token (non più uno scambio con Firebase) e
     * recupera/crea SUBITO l'account - auth.profileComplete=false segnala di
     * proseguire con completeProfile prima di considerarsi loggato del tutto. */
    @POST("api/auth/google")
    suspend fun loginWithGoogle(@Body request: GoogleLoginRequestDto): GoogleLoginResponseDto

    /** Secondo passo dopo un login Google con profilo incompleto - stesso account
     * già autenticato dal passo precedente (Bearer già valido). */
    @POST("api/me/complete-profile")
    suspend fun completeProfile(@Body request: CompletePlayerProfileRequestDto): PlayerAuthResponseDto

    /** Dati dell'account autenticato - usato per precompilare nome/cognome (da Google)
     * nel completamento profilo come utente della piattaforma. */
    @GET("api/me")
    suspend fun getMe(): MeDto

    /** Il socio di più circoli sceglie quale usare: diventa il circolo dell'account. */
    @PUT("api/me/club")
    suspend fun setMyClub(@Body request: SetMyClubRequestDto)

    /** "Elimina il mio account" (Impostazioni): cancella account e dati dell'app sul
     * server - obbligatorio per il Play Store. */
    @DELETE("api/me")
    suspend fun deleteMyAccount()

    /** ID FIDE valido ma non ancora associato a nessun utente - crea l'account,
     * richiede conferma email prima di poter accedere. */
    @POST("api/auth/register-fide")
    suspend fun registerWithFide(@Body request: RegisterWithFideRequestDto): RegisterResponseDto

    /** Account con sola email e password, inattivo finché non si conferma l'email. */
    @POST("api/auth/register-email")
    suspend fun registerWithEmail(@Body request: RegisterWithEmailRequestDto): RegisterResponseDto

    /** Null implicito (404) se idFide non esiste affatto in anagrafica FIDE - vedi
     * ChessoraRepository.checkFide, che lo traduce in Result<CheckFideResultDto?>. */
    @GET("api/auth/check-fide")
    suspend fun checkFide(@Query("idFide") idFide: Int): CheckFideResultDto

    /** Un solo campo di ricerca su anag.FidePlayers.Name - mai auto-selezione, il
     * client mostra sempre l'elenco per conferma esplicita. */
    @GET("api/auth/search-fide")
    suspend fun searchFide(@Query("q") query: String): List<FidePlayerSearchResultDto>

    /** Elenco soci di un circolo (selezione manuale del proprio nominativo quando
     * il club non è auto-risolvibile da orga.PlayerCard). */
    @GET("api/auth/club-roster")
    suspend fun getClubRoster(@Query("idClub") idClub: Int): List<ClubRosterEntryDto>

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequestDto)

    @POST("api/auth/resend-confirmation")
    suspend fun resendConfirmation(@Body request: ResendConfirmationRequestDto)

    /** Foto dell'utente autenticato (sostituisce le vecchie {idPlayer}/photo
     * scrivibili da chiunque) - la sola LETTURA di una foto (anche la propria)
     * resta pubblica su GET api/players/{idPlayer}/photo, vedi sotto. */
    @Multipart
    @POST("api/me/photo")
    suspend fun setMyPhoto(@Part photo: MultipartBody.Part)

    @DELETE("api/me/photo")
    suspend fun deleteMyPhoto()

    // ---------- Circoli ----------

    @GET("api/clubs/directory")
    suspend fun getClubDirectory(): List<ClubDirectoryItem>

    @GET("api/clubs/resolve")
    suspend fun resolveClubByCode(@Query("code") code: String): ResolveClubResponse

    // ---------- News ----------

    @GET("api/news")
    suspend fun getNews(@Query("club") club: String, @Query("limit") limit: Int = 30, @Query("search") search: String? = null): List<NewsArticle>

    /** Ultime [limit] news su tutti i circoli attivi - scheda News in "modalità
     * piattaforma" (nessun circolo scelto, vedi ui/onboarding/MembershipQuestionScreen.kt). */
    @GET("api/news/all-clubs")
    suspend fun getNewsAllClubs(@Query("limit") limit: Int = 30, @Query("search") search: String? = null): List<NewsArticle>

    /** Notizie FIDE/globali (filtro "Mondo") - separate dalle news di circolo sopra. */
    @GET("api/network-news")
    suspend fun getNetworkNews(@Query("limit") limit: Int = 30, @Query("search") search: String? = null): List<NetworkNewsItem>

    @GET("api/news/{idNews}/comments")
    suspend fun getNewsComments(@Path("idNews") idNews: Int): List<NewsComment>

    // ---------- Calendario ----------

    @GET("api/event-types")
    suspend fun getEventTypes(): List<EventType>

    /** [from]/[to] nel formato "yyyy-MM-dd", come richiesto dal server. [includeConcluded]
     * true (ricerca nello storico) restituisce anche i tornei conclusi. */
    @GET("api/calendar")
    suspend fun getCalendar(
        @Query("club") club: String,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("includeConcluded") includeConcluded: Boolean? = null,
    ): List<CalendarEvent>

    /** Bando di un evento non-torneo del calendario (il bando di un torneo è già
     * dentro CalendarEvent.tournamentBandoPath, non serve questa fetch). */
    @GET("api/eventi/{id}")
    suspend fun getEventoBando(
        @Path("id") id: Int,
        @Query("club") club: String,
    ): EventoBandoInfo

    /** Solo tornei, su tutti i circoli attivi - Home in "modalità piattaforma"
     * (nessun circolo scelto, vedi ui/onboarding/MembershipQuestionScreen.kt). */
    @GET("api/calendar/all-clubs")
    suspend fun getCalendarAllClubs(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("includeConcluded") includeConcluded: Boolean? = null,
    ): List<CalendarEvent>

    // ---------- Classifica ----------

    @GET("api/ranking/assoluta")
    suspend fun getRankingAssoluta(@Query("limit") limit: Int = 20): RankingResponse

    @GET("api/ranking/nazionale")
    suspend fun getRankingNazionale(@Query("limit") limit: Int = 20): RankingResponse

    @GET("api/ranking/circolo")
    suspend fun getRankingCircolo(@Query("club") club: String, @Query("limit") limit: Int = 20): RankingResponse

    // ---------- Direttivo ----------

    @GET("api/board/years")
    suspend fun getBoardYears(@Query("club") club: String): List<Int>

    @GET("api/board")
    suspend fun getBoard(@Query("club") club: String, @Query("year") year: Int? = null): List<BoardMember>

    // ---------- Negozio ----------

    @GET("api/shop/products")
    suspend fun getShopProducts(@Query("club") club: String): List<ShopProduct>

    @GET("api/shop/has-products")
    suspend fun getShopHasProducts(@Query("club") club: String): ShopHasProducts

    // ---------- Altro ----------

    @GET("api/google-reviews")
    suspend fun getGoogleReviews(@Query("club") club: String): GoogleReviewsResponse

    @GET("api/video-rows")
    suspend fun getVideoRows(@Query("club") club: String): List<VideoRow>

    /** Elenco unico per la sezione Video ridisegnata (ricerca + cartelle) - vedi
     * VideoFeedItem. [idPlayer] null (non ancora identificato) = nessuna preferenza
     * salvata, quindi tutti i canali. */
    @GET("api/video-feed")
    suspend fun getVideoFeed(@Query("club") club: String, @Query("idPlayer") idPlayer: Int?): List<VideoFeedItem>

    /** Come getVideoFeed ma su tutti i circoli attivi - sezione Video "nel desktop". */
    @GET("api/video-feed/all-clubs")
    suspend fun getVideoFeedAllClubs(@Query("idPlayer") idPlayer: Int?): List<VideoFeedItem>

    @GET("api/video-channel-preferences")
    suspend fun getVideoChannelPreferences(@Query("idPlayer") idPlayer: Int?): List<VideoChannelPreference>

    @PUT("api/video-channel-preferences")
    suspend fun setVideoChannelPreferences(@Body request: SetVideoChannelPreferencesRequest)

    /** Username Lichess configurato per "Scacchi Online" (vedi ui/performance/,
     * ui/settings/) - mai una password, Lichess non ne prevede una per app di terze
     * parti. */
    @GET("api/lichess-settings")
    suspend fun getLichessSettings(@Query("idPlayer") idPlayer: Int): LichessSettings

    @PUT("api/lichess-settings")
    suspend fun setLichessSettings(@Body request: SetLichessSettingsRequest)

    @PUT("api/lichess-settings/chesscom")
    suspend fun setChessComSettings(@Body request: SetChessComSettingsRequest)

    /** "Le mie partite" (vedi ui/mygames/) - elenco completo di un socio, caricato una
     * sola volta all'apertura schermo e filtrato lato client (vedi MyGamesViewModel);
     * [search] resta disponibile lato server ma non è usato da questa chiamata oggi. */
    @GET("api/games")
    suspend fun getMyGames(@Query("idPlayer") idPlayer: Int): List<PlayerGame>

    @POST("api/games")
    suspend fun saveMyGame(@Body request: SaveGameRequest): PlayerGame

    /** request.idPlayer deve essere il socio proprietario della partita (404 altrimenti). */
    @PUT("api/games/{id}")
    suspend fun updateMyGame(@Path("id") id: Int, @Body request: SaveGameRequest): PlayerGame

    @DELETE("api/games/{id}")
    suspend fun deleteMyGame(@Path("id") id: Int, @Query("idPlayer") idPlayer: Int)

    /** Allenamento (training/TrainingSync.kt): analisi ed esercizi del socio salvati anche sul
     * server (reinstallazione, cambio telefono, più dispositivi) + analisi condivise delle
     * partite online tra i soci. [since] = serverTime della sincronizzazione precedente. */
    @GET("api/training/sync")
    suspend fun trainingSync(
        @Query("idPlayer") idPlayer: Int,
        @Query("since") since: String?,
    ): org.chessora.app.data.remote.dto.TrainingSyncDto

    @POST("api/training/upload")
    suspend fun trainingUpload(@Body request: org.chessora.app.data.remote.dto.TrainingUploadRequest)

    @DELETE("api/training")
    suspend fun trainingDelete(@Query("idPlayer") idPlayer: Int)

    @POST("api/training/shared/lookup")
    suspend fun trainingSharedLookup(
        @Body request: org.chessora.app.data.remote.dto.SharedLookupRequest,
    ): List<org.chessora.app.data.remote.dto.SharedAnalysisDto>

    @POST("api/training/shared")
    suspend fun trainingSharedUpload(@Body request: org.chessora.app.data.remote.dto.SharedUploadRequest)

    /** "Importa da fotografia" (scoresheet/): lettura asincrona del formulario con Claude sul server -
     * si avvia, poi se ne chiede lo stato. La verifica delle mosse resta nell'app (chesslib). */
    @Multipart
    @POST("api/scoresheet/readings")
    suspend fun startScoresheetReading(@Part pages: List<MultipartBody.Part>): org.chessora.app.scoresheet.ScoresheetReadingCreated

    @GET("api/scoresheet/readings/{id}")
    suspend fun getScoresheetReading(@Path("id") id: String): org.chessora.app.scoresheet.ScoresheetReadingStatus

    @POST("api/scoresheet/readings/{id}/reread")
    suspend fun rereadScoresheet(
        @Path("id") id: String,
        @Body request: org.chessora.app.scoresheet.ScoresheetRereadRequest,
    ): org.chessora.app.scoresheet.ScoresheetReadingCreated

    @GET("api/video-news")
    suspend fun getVideoNews(@Query("club") club: String, @Query("limit") limit: Int = 20): List<VideoNewsItem>

    @GET("api/site-settings")
    suspend fun getSiteSettings(@Query("club") club: String): SiteSettings

    // ---------- Dati pubblici di un giocatore (per idPlayer) ----------

    /** Storico Elo per il grafico "Le mie performance" (ui/performance/). */
    @GET("api/players/{idPlayer}/performance")
    suspend fun getPlayerPerformance(@Path("idPlayer") idPlayer: Int): PerformanceHistoryDto

    // Nota: GET api/players/{idPlayer}/photo (lettura pubblica) non compare qui: è
    // consumata direttamente come URL immagine da Coil (vedi NetworkModule.resolveAssetUrl),
    // mai tramite una chiamata Retrofit - solo la SCRITTURA (api/me/photo sopra) passa da qui.

    /** Ruoli organizzativi pubblici del socio in questo circolo (es. "Responsabile dei
     * tornei") - usato per mostrare l'icona "Gestione tornei" in ui/session/SessionViewModel.kt,
     * nessun login richiesto (stesso livello di fiducia di /identify). */
    @GET("api/players/{idPlayer}/roles")
    suspend fun getPlayerRoles(@Path("idPlayer") idPlayer: Int, @Query("club") club: String): List<String>

    /** Versione dell'app per l'utente autenticato (vista soci/tesserati dell'amministrazione) -
     * indipendente dalla registrazione push, che non avviene con le notifiche spente. */
    @POST("api/me/app-version")
    suspend fun setAppVersion(@Body request: SetAppVersionRequest)

    /** Radice dell'Api, nessun dato: risponde 200 se il server è su. Durante una
     * pubblicazione (app_offline.htm su Aruba) risponde 503 - vedi isServerReachable. */
    @GET("/")
    suspend fun ping(): retrofit2.Response<okhttp3.ResponseBody>

    // ---------- Messaggi (ui/messaging/) ----------
    // Pubblici come tutto il resto: il chiamante fornisce il proprio idPlayer, già
    // noto dopo l'identificazione (vedi ui/identity/).

    @GET("api/messaging/conversations")
    suspend fun getConversations(@Query("idPlayer") idPlayer: Int): List<ConversationSummary>

    /** Storico notifiche push già ricevute (chat "Chessora", sola lettura) - chiamarlo
     * segna anche tutto come letto lato server. */
    @GET("api/messaging/chessora-thread")
    suspend fun getChessoraThread(@Query("idPlayer") idPlayer: Int): List<ChatMessage>

    @GET("api/messaging/conversations/{idConversation}/messages")
    suspend fun getConversationMessages(@Path("idConversation") idConversation: Int, @Query("idPlayer") idPlayer: Int): List<ChatMessage>

    @POST("api/messaging/conversations/direct")
    suspend fun startDirectConversation(@Body request: StartDirectConversationRequest): StartConversationResult

    /** Sola lettura (nessuna creazione) - idConversation è null se non esiste ancora
     * nessuna conversazione diretta tra i due soci. */
    @GET("api/messaging/conversations/direct")
    suspend fun findDirectConversation(@Query("fromIdPlayer") fromIdPlayer: Int, @Query("toIdPlayer") toIdPlayer: Int): StartConversationResult

    @POST("api/messaging/conversations/club")
    suspend fun startClubConversation(@Body request: StartClubConversationRequest): StartConversationResult

    @POST("api/messaging/conversations/{idConversation}/messages")
    suspend fun sendMessage(@Path("idConversation") idConversation: Int, @Body request: SendMessageRequest): ChatMessage

    @POST("api/messaging/conversations/{idConversation}/read")
    suspend fun markConversationRead(@Path("idConversation") idConversation: Int, @Body request: MarkReadRequest)

    @GET("api/messaging/search-players")
    suspend fun searchMessagingPlayers(@Query("query") query: String, @Query("idPlayer") idPlayer: Int): List<PlayerSearchResult>

    @GET("api/messaging/search-clubs")
    suspend fun searchMessagingClubs(@Query("query") query: String): List<ClubSearchResult>

    @GET("api/messaging/settings")
    suspend fun getMessagingSettings(@Query("idPlayer") idPlayer: Int): MessagingPlayerSettings

    @PUT("api/messaging/settings")
    suspend fun setMessagingSettings(@Body request: SetMessagingPlayerSettingsRequest)

    /** Foto o vocale: idConversation per una chat esistente, altrimenti toIdPlayer/idClub
     * per il primo messaggio (il server crea la conversazione). */
    @Multipart
    @POST("api/messaging/attachments")
    suspend fun sendAttachment(
        @Part("fromIdPlayer") fromIdPlayer: okhttp3.RequestBody,
        @Part("idConversation") idConversation: okhttp3.RequestBody?,
        @Part("toIdPlayer") toIdPlayer: okhttp3.RequestBody?,
        @Part("idClub") idClub: okhttp3.RequestBody?,
        @Part("kind") kind: okhttp3.RequestBody,
        @Part("durationMs") durationMs: okhttp3.RequestBody?,
        @Part file: okhttp3.MultipartBody.Part,
    ): SendAttachmentResult

    /** Cancella le conversazioni dal solo elenco del chiamante. */
    @POST("api/messaging/conversations/hide")
    suspend fun hideConversations(@Body request: HideConversationsRequest)

    @POST("api/messaging/blocks")
    suspend fun blockPlayer(@Body request: BlockPlayerRequest)

    @DELETE("api/messaging/blocks/{blockedIdPlayer}")
    suspend fun unblockPlayer(@Path("blockedIdPlayer") blockedIdPlayer: Int, @Query("idPlayer") idPlayer: Int)

    @GET("api/messaging/blocks/status")
    suspend fun getBlockStatus(@Query("idPlayer") idPlayer: Int, @Query("otherIdPlayer") otherIdPlayer: Int): BlockStatus

    // ---------- Tornei (dettaglio/iscrizione dalla Home, ui/tournaments/) ----------
    // Pubblici come tutto il resto: orga.TournamentRegistrations non ha una colonna
    // IdClub, quindi l'elenco è per costruzione già "tutti i circoli" - lo stesso
    // endpoint usato da tourn.chessora.org.

    @GET("api/tornei")
    suspend fun getTornei(): List<TournamentSummary>

    /** "Tornei in rete" (vesus.org + Chessora non pubblicati lì), paginati lato server.
     * periodo: "futuri" (da oggi in avanti) o "passati". */
    @GET("api/tornei/in-rete")
    suspend fun getNetworkTournaments(
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
        @Query("periodo") periodo: String? = "futuri",
        @Query("search") search: String? = null,
    ): org.chessora.app.data.remote.dto.NetworkTournamentsPage

    /** PREISCRIZIONE (non conferma di partecipazione) - richiede login (vedi ui/auth/),
     * l'identità è quella dell'utente autenticato (Bearer), mai passata nel corpo. Il
     * corpo vuoto è comunque necessario: IIS in produzione rifiuta con 411 "Length
     * Required" una POST senza alcun body/Content-Length (vedi EmptyRequestBody). */
    @POST("api/tornei/{id}/preiscrivi")
    suspend fun preRegisterForTournament(@Path("id") id: Int, @Body body: EmptyRequestBody = EmptyRequestBody()): TournamentPreRegistrationResult

    /** Tutti i tornei a cui l'utente autenticato risulta preiscritto - schermata
     * Iscrizioni e segno di spunta in Home. */
    @GET("api/tornei/mie-preiscrizioni")
    suspend fun getMyPreRegistrations(): List<TournamentSummary>

    /** Ritira una preiscrizione - stessa identità (Bearer) di preRegisterForTournament.
     * Serve anche per poter scegliere un altro torneo "fratello" dello stesso evento,
     * dato che se ne può scegliere uno solo per volta. */
    @DELETE("api/tornei/{id}/preiscrivi")
    suspend fun cancelPreRegistration(@Path("id") id: Int): TournamentPreRegistrationResult

    /** Quota del torneo per l'utente autenticato (calcolata dal server dalle fasce) e se il
     * circolo accetta Satispay - vedi PaymentDtos.kt. */
    @GET("api/pagamenti/torneo/{id}")
    suspend fun getTournamentFee(@Path("id") id: Int): TournamentFeeInfo

    /** Crea un pagamento Satispay per la quota ancora dovuta; l'importo lo decide il server. */
    @POST("api/pagamenti/torneo/{id}/satispay")
    suspend fun startTournamentSatispay(@Path("id") id: Int, @Body body: EmptyRequestBody = EmptyRequestBody()): StartedPayment

    /** Stato di un pagamento online dell'utente (il server lo rilegge da Satispay). */
    @GET("api/pagamenti/{id}")
    suspend fun getOnlinePayment(@Path("id") id: Int): OnlinePaymentStatus

    @GET("api/pagamenti/satispay/attivo")
    suspend fun getClubSatispayEnabled(@Query("club") club: String): org.chessora.app.data.remote.dto.ClubSatispayEnabled

    /** Elenco pubblico dei preiscritti a un torneo (nessuna autenticazione richiesta) -
     * stesso endpoint usato dalla lista iscritti su tourn.chessora.org. */
    @GET("api/tornei/{id}/iscritti")
    suspend fun getRegisteredPlayers(@Path("id") id: Int): List<RegisteredPlayer>

    /** Turni pubblicati di un torneo avviato (mai i turni ancora in bozza) - nessuna
     * autenticazione richiesta, stesso endpoint usato da abbinamenti-risultati.html sul
     * sito. */
    @GET("api/tornei/{id}/rounds")
    suspend fun getTournamentRounds(@Path("id") id: Int): List<TournamentRound>

    /** Classifica calcolata dai risultati inseriti (mai un punteggio "cotto" salvato per
     * turno) - nessuna autenticazione richiesta. */
    @GET("api/tornei/{id}/standings")
    suspend fun getTournamentStandings(@Path("id") id: Int): List<StandingsRow>

    /** Premi inseriti in "Crea torneo" (premi assoluti e fasce Elo) - pubblico, stessa
     * fonte della Premiazione di tourn.chessora.org. */
    @GET("api/tornei/{id}/premi")
    suspend fun getTournamentPrizes(@Path("id") id: Int): TournamentPrizes

    /** Ogni quanti millisecondi ricontrollare abbinamenti/risultati/classifica di questo
     * torneo (Club.PollingIntervalMs, configurabile per circolo dalla superamministrazione)
     * - nessuna autenticazione richiesta, riletto a ogni giro del polling (non solo
     * all'apertura) in PairingsScreen/TournamentManagerRoundsScreen. */
    @GET("api/tornei/{id}/polling-interval-ms")
    suspend fun getPollingIntervalMs(@Path("id") id: Int): Int

    // ---------- Notifiche push ----------

    @POST("api/devices/register")
    suspend fun registerDevice(@Body request: RegisterDeviceRequest)

    @POST("api/devices/usage")
    suspend fun reportUsage(@Body request: ReportUsageRequest)

    @POST("api/devices/messages/{idMessage}/delivered")
    suspend fun reportNotificationDelivered(@Path("idMessage") idMessage: Int, @Body request: ReportDeliveryRequest)

    @POST("api/devices/messages/{idMessage}/read")
    suspend fun reportNotificationRead(@Path("idMessage") idMessage: Int, @Body request: ReportDeliveryRequest)

    // ---------- Gestione tornei (organizzatore, ui/tournamentmanager/) ----------
    // Vedi il commento sull'interfaccia sopra: queste chiamate NON usano il Bearer
    // giocatore di default, ognuna passa esplicitamente il token organizzatore (vedi
    // ChessoraRepository.ensureOrganizerAuth/OrganizerSession).

    /** Self-service: chiunque abbia un account giocatore può ottenere il ruolo
     * organizzatore (GestoreTornei, o resta Admin se lo era già) - stesso endpoint/
     * comportamento di gestione-tornei.html sul sito. Usa il Bearer giocatore di
     * DEFAULT (nessun @Header qui): è il punto di passaggio da un token all'altro. */
    @POST("api/tourn-organizers/claim")
    suspend fun claimTournOrganizer(@Body body: EmptyRequestBody = EmptyRequestBody()): OrganizerLoginResponseDto

    /** "I miei tornei" lato organizzatore (tutti quelli del circolo/dell'utente, non solo
     * quelli InCorso: il filtro InCorso lo applica ChessoraRepository). */
    @GET("api/tornei/admin")
    suspend fun getOrganizedTournaments(@Header("Authorization") auth: String): List<TournamentSummary>

    /** Come getTournamentRounds sopra ma lato organizzatore: include anche i turni
     * Pending ancora in bozza, non solo i Published. */
    @GET("api/tornei/admin/{id}/rounds")
    suspend fun getOrganizerRounds(@Header("Authorization") auth: String, @Path("id") id: Int): List<TournamentRound>

    /** Iscritti effettivi - mostrati quando non c'è ancora nessun turno generato (vedi
     * ui/tournamentmanager/TournamentManagerRoundsScreen). */
    @GET("api/tornei/admin/{id}/entrants")
    suspend fun getEntrants(@Header("Authorization") auth: String, @Path("id") id: Int): List<EntrantDto>

    @POST("api/tornei/admin/{id}/rounds/generate")
    suspend fun generateRound(@Header("Authorization") auth: String, @Path("id") id: Int, @Body body: EmptyRequestBody = EmptyRequestBody()): TournamentRound

    @POST("api/tornei/admin/{id}/rounds/{roundId}/publish")
    suspend fun publishRound(@Header("Authorization") auth: String, @Path("id") id: Int, @Path("roundId") roundId: Int, @Body body: EmptyRequestBody = EmptyRequestBody())

    /** "Chiudi torneo": il torneo passa a Concluso (come "Concludi torneo" sul sito). */
    @POST("api/tornei/admin/{id}/conclude")
    suspend fun concludeTournament(@Header("Authorization") auth: String, @Path("id") id: Int, @Body body: EmptyRequestBody = EmptyRequestBody())

    @PUT("api/tornei/admin/{id}/pairings/{pairingId}/result")
    suspend fun submitOrganizerResult(@Header("Authorization") auth: String, @Path("id") id: Int, @Path("pairingId") pairingId: Int, @Body body: SubmitResultRequestDto)

    /** Su quale vista (abbinamenti/classifica provvisoria) è "puntato" questo torneo in
     * questo momento - condivisa col sito, vedi TournamentViewMode. */
    @GET("api/tornei/admin/{id}/view-state")
    suspend fun getTournamentViewState(@Header("Authorization") auth: String, @Path("id") id: Int): TournamentViewStateDto

    @PUT("api/tornei/admin/{id}/view-state")
    suspend fun setTournamentViewState(@Header("Authorization") auth: String, @Path("id") id: Int, @Body body: TournamentViewStateDto)
}
