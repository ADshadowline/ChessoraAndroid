package org.chessora.app.ui.tournaments

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.chessora.app.R
import org.chessora.app.data.remote.NetworkModule
import org.chessora.app.data.remote.dto.RegisteredPlayer
import org.chessora.app.data.remote.dto.TournamentFeeInfo
import org.chessora.app.data.remote.dto.TournamentSummary
import org.chessora.app.ui.common.UiStateContent
import org.chessora.app.ui.common.chessoraViewModel

private val SatispayRed = androidx.compose.ui.graphics.Color(0xFFFF3D00)
private val TIPOLOGIA_LABELS =mapOf(0 to "Individuale", 1 to "A squadre", 2 to "CIS")
private val TEMPO_LABELS = mapOf(0 to "Standard", 1 to "Rapid", 2 to "Blitz", 3 to "Corrispondenza")
private val dateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)

/** Dettaglio di un EVENTO (mai i singoli giorni di gioco - quelli restano solo nel
 * calendario) aperto dalla Home - mostra luogo, formato, link al sito/bando (condivisi
 * da tutto l'evento), e l'elenco dei tornei dell'evento (uno solo se non ha "fratelli")
 * tra cui scegliere UNA SOLA preiscrizione: richiede il login (vedi ui/auth/), l'identità
 * usata è sempre quella dell'utente autenticato, mai chiesta a mano qui. */
@Composable
fun TournamentDetailScreen(
    idTournament: Int,
    onLogin: () -> Unit,
    onMessagePlayer: (idPlayer: Int, displayName: String) -> Unit,
    onOpenResults: (idTournament: Int) -> Unit,
) {
    val viewModel = chessoraViewModel { app -> TournamentDetailViewModel(app.repository, app.clubPreferences) }
    val state by viewModel.state.collectAsState()
    val registering by viewModel.registering.collectAsState()
    val registeredPlayers by viewModel.registeredPlayers.collectAsState()
    val loadingRegisteredPlayers by viewModel.loadingRegisteredPlayers.collectAsState()
    val fees by viewModel.fees.collectAsState()
    val paying by viewModel.paying.collectAsState()
    val context = LocalContext.current
    val paidMessage = stringResource(R.string.payment_satispay_success)
    val canceledMessage = stringResource(R.string.payment_satispay_canceled)

    LaunchedEffect(idTournament) { viewModel.load(idTournament) }
    // Rientro dalla pagina/app Satispay (anche tramite chessora://pagamento, vedi
    // PaymentReturnActivity): se c'era un pagamento in sospeso se ne controlla l'esito.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.checkPendingPayment { paid ->
            Toast.makeText(context, if (paid) paidMessage else canceledMessage, Toast.LENGTH_LONG).show()
        }
    }

    UiStateContent(state = state, onRetry = { viewModel.load(idTournament) }) { data ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            EventHeaderCard(
                tournament = data.tournament,
                eventoNome = data.eventoNome,
                isAuthenticated = data.isLoggedIn,
                onOpenLink = { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
            )
            Text(
                if (data.options.size > 1) stringResource(R.string.tournament_choose_one) else stringResource(R.string.tournament_section_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
            )
            data.options.forEach { option ->
                TournamentOptionCard(
                    option = option,
                    registering = registering,
                    isAuthenticated = data.isLoggedIn,
                    disabledByOther = data.hasAnyRegistration && !option.isRegistered,
                    registrants = registeredPlayers[option.tournament.id],
                    loadingRegistrants = option.tournament.id in loadingRegisteredPlayers,
                    onShowRegistrants = { viewModel.loadRegisteredPlayersIfNeeded(option.tournament.id) },
                    onMessagePlayer = onMessagePlayer,
                    onOpenResults = { onOpenResults(option.tournament.id) },
                    onRegister = {
                        viewModel.register(
                            option.tournament.id,
                            onNeedsLogin = onLogin,
                            onError = { error -> Toast.makeText(context, error, Toast.LENGTH_SHORT).show() },
                        )
                    },
                    onCancel = {
                        viewModel.cancelRegistration(option.tournament.id) { error ->
                            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                val fee = fees[option.tournament.id]
                if (option.isRegistered && fee != null) {
                    FeePaymentCard(
                        fee = fee,
                        paying = paying,
                        onPay = {
                            viewModel.payWithSatispay(
                                option.tournament.id,
                                openUrl = { url ->
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                },
                                onError = { error -> Toast.makeText(context, error, Toast.LENGTH_LONG).show() },
                            )
                        },
                    )
                }
            }
        }
    }
}

/** Informazioni condivise da tutto l'evento (identiche per ogni torneo "fratello", vedi
 * VesusTournamentRequestService/TournamentRegistrationService.AddTorneoAsync lato server
 * che le copia dal torneo "anchor"): luogo, formato generale, link al sito/bando. La
 * preiscrizione vera e propria è nelle card sotto, una per torneo. */
@Composable
private fun EventHeaderCard(
    tournament: TournamentSummary,
    eventoNome: String,
    isAuthenticated: Boolean,
    onOpenLink: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistPill(TIPOLOGIA_LABELS[tournament.tipologiaTorneo] ?: "Torneo")
                AssistPill(tournament.federazione)
            }
            Text(
                eventoNome,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                formatRange(tournament.inizio, tournament.fine),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            val luogo = listOfNotNull(tournament.sede, tournament.localita, tournament.provincia).joinToString(", ")
            if (luogo.isNotBlank()) {
                Text(luogo, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
            }

            val paginaWeb = tournament.paginaWeb
            val bandoUrl = tournament.bandoPath?.let { NetworkModule.resolveAssetUrl(it) }
            if (paginaWeb != null || bandoUrl != null) {
                Row(modifier = Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (paginaWeb != null) {
                        OutlinedButton(onClick = { onOpenLink(paginaWeb) }) { Text(stringResource(R.string.tournament_website)) }
                    }
                    if (bandoUrl != null) {
                        OutlinedButton(onClick = { onOpenLink(bandoUrl) }) { Text(stringResource(R.string.tournament_download_bando)) }
                    }
                }
            }

            if (!isAuthenticated) {
                Text(
                    stringResource(R.string.tournament_identify_to_register),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun AssistPill(text: String) {
    if (text.isBlank()) return
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/** Una card per ciascun torneo dell'evento (uno solo se non ha "fratelli"): nome, tipo/
 * tempo di gioco, contatore preiscritti, e l'azione di preiscrizione/ritiro. Se il
 * chiamante è già preiscritto a un ALTRO torneo dello stesso evento
 * ([disabledByOther]), il pulsante "Preiscriviti" è disabilitato con una nota - un solo
 * torneo per evento, va ritirata la preiscrizione corrente per sceglierne un altro. */
@Composable
private fun TournamentOptionCard(
    option: TournamentEventOption,
    registering: Boolean,
    isAuthenticated: Boolean,
    disabledByOther: Boolean,
    registrants: List<RegisteredPlayer>?,
    loadingRegistrants: Boolean,
    onShowRegistrants: () -> Unit,
    onMessagePlayer: (idPlayer: Int, displayName: String) -> Unit,
    onOpenResults: () -> Unit,
    onRegister: () -> Unit,
    onCancel: () -> Unit,
) {
    val tournament = option.tournament
    val count = tournament.nPreRegisteredPlayers ?: 0
    val unlimited = tournament.limiteIscrizioni <= 0
    val full = !unlimited && count >= tournament.limiteIscrizioni
    val registrationWindow = registrationWindowStatus(tournament)
    // Torneo avviato (InCorso/Concluso): niente più (dis)iscrizioni, come su tourn si
    // passa a turni, risultati, classifica e probabilità (vedi ui/pairings/PairingsScreen).
    val started = registrationWindow == RegistrationWindow.STARTED
    var registrantsExpanded by remember(tournament.id) { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(tournament.nome, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistPill(TIPOLOGIA_LABELS[tournament.tipologiaTorneo] ?: "")
                AssistPill(formatTempo(tournament))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // weight: il testo va a capo nello spazio che resta, il pulsante tiene la sua
                // larghezza (senza, una nota lunga come "Preiscritto a un altro torneo di
                // questo evento" lo schiacciava in una pillola vuota).
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        // Torneo avviato/concluso: il server conta i giocatori in gara.
                        if (started) stringResource(R.string.tournament_participants_count, count)
                        else if (unlimited) stringResource(R.string.tournament_registered_count, count)
                        else stringResource(R.string.tournament_registered_count_limit, count, tournament.limiteIscrizioni),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            started && tournament.lifecycleStatus == 2 -> stringResource(R.string.tournament_registration_concluded)
                            started -> stringResource(R.string.tournament_registration_started)
                            option.isRegistered && registrationWindow == RegistrationWindow.CLOSED ->
                                stringResource(R.string.tournament_already_registered) + " · " + stringResource(R.string.tournament_registration_closed)
                            option.isRegistered -> stringResource(R.string.tournament_already_registered)
                            disabledByOther -> stringResource(R.string.tournament_registered_other_option)
                            registrationWindow == RegistrationWindow.NOT_YET_OPEN -> stringResource(R.string.tournament_registration_not_open_yet)
                            registrationWindow == RegistrationWindow.CLOSED -> stringResource(R.string.tournament_registration_closed)
                            full -> stringResource(R.string.tournament_seats_full)
                            unlimited -> stringResource(R.string.tournament_seats_unlimited)
                            else -> stringResource(R.string.tournament_seats_available)
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                when {
                    started -> Button(onClick = onOpenResults) {
                        Text(stringResource(R.string.tournament_results_standings))
                    }
                    option.isRegistered -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        // Iscrizioni scadute: non ci si può più ritirare (il server lo rifiuterebbe).
                        if (registrationWindow == RegistrationWindow.OPEN) {
                            OutlinedButton(onClick = onCancel, enabled = !registering) {
                                Text(stringResource(R.string.tournament_cancel_registration))
                            }
                        }
                    }
                    else -> Button(
                        onClick = onRegister,
                        enabled = isAuthenticated.not() || (!full && !registering && !disabledByOther && registrationWindow == RegistrationWindow.OPEN),
                    ) {
                        Text(if (registering) stringResource(R.string.tournament_registering) else stringResource(R.string.tournament_register))
                    }
                }
            }

            TextButton(
                onClick = {
                    registrantsExpanded = !registrantsExpanded
                    if (registrantsExpanded) onShowRegistrants()
                },
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Text(
                    if (registrantsExpanded) stringResource(R.string.tournament_hide_registrants)
                    else stringResource(R.string.tournament_show_registrants),
                )
            }
            AnimatedVisibility(visible = registrantsExpanded) {
                RegistrantsList(registrants = registrants, loading = loadingRegistrants, onMessagePlayer = onMessagePlayer)
            }
        }
    }
}

/** Quota d'iscrizione del torneo a cui si è preiscritti: importo calcolato dal server, già
 * versato, e "Paga con Satispay" se il circolo ha collegato Satispay e resta qualcosa da
 * pagare. Nascosta se non c'è nessuna quota da mostrare. */
@Composable
private fun FeePaymentCard(fee: TournamentFeeInfo, paying: Boolean, onPay: () -> Unit) {
    val amount = fee.amount
    if (amount == null && fee.alreadyPaid <= 0.0) return
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (amount != null) {
                Text(
                    stringResource(R.string.payment_fee_amount, formatMoney(amount, fee.currency)),
                    fontWeight = FontWeight.Bold,
                )
            }
            when {
                fee.notPaid -> Text(stringResource(R.string.payment_fee_exempt), style = MaterialTheme.typography.bodySmall)
                fee.due <= 0.0 && fee.alreadyPaid > 0.0 -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                    Text(stringResource(R.string.payment_fee_paid), style = MaterialTheme.typography.bodyMedium)
                }
                else -> {
                    if (fee.alreadyPaid > 0.0) {
                        Text(
                            stringResource(R.string.payment_fee_partial, formatMoney(fee.alreadyPaid, fee.currency), formatMoney(fee.due, fee.currency)),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (fee.paymentPending) {
                        Text(stringResource(R.string.payment_fee_pending), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                    if (fee.satispayAvailable && fee.due > 0.0) {
                        // Colori di Satispay: rosso del marchio (#FF3D00, lo stesso di res/drawable/
                        // ic_satispay.xml) con il simbolo e il testo in bianco.
                        Button(
                            onClick = onPay,
                            enabled = !paying,
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = SatispayRed,
                                contentColor = androidx.compose.ui.graphics.Color.White,
                                disabledContainerColor = SatispayRed.copy(alpha = 0.6f),
                                disabledContentColor = androidx.compose.ui.graphics.Color.White,
                            ),
                            modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
                        ) {
                            if (paying) {
                                CircularProgressIndicator(
                                    color = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.padding(end = 10.dp).size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    androidx.compose.ui.res.painterResource(R.drawable.ic_satispay),
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.padding(end = 10.dp).size(18.dp),
                                )
                            }
                            Text(stringResource(R.string.payment_pay_satispay, formatMoney(fee.due, fee.currency)), fontWeight = FontWeight.Bold)
                        }
                    } else if (fee.due > 0.0) {
                        Text(stringResource(R.string.payment_fee_on_site), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

private fun formatMoney(value: Double, currency: String): String {
    val symbol = if (currency.equals("EUR", ignoreCase = true)) "€" else currency
    return "$symbol " + String.format(Locale.ITALY, "%.2f", value)
}

@Composable
private fun RegistrantsList(registrants: List<RegisteredPlayer>?, loading: Boolean, onMessagePlayer: (idPlayer: Int, displayName: String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
        when {
            loading || registrants == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.padding(end = 10.dp).size(16.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.tournament_loading_registrants))
            }
            registrants.isEmpty() -> Text(stringResource(R.string.tournament_no_registrants), style = MaterialTheme.typography.bodySmall)
            else -> registrants.forEachIndexed { index, player ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .then(
                            if (player.idPlayer != null) {
                                Modifier.clickable { onMessagePlayer(player.idPlayer, player.name) }
                            } else {
                                Modifier
                            },
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(player.name, style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                player.idFide ?: stringResource(R.string.tournament_registrant_no_idfide),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            RegistrationSourceIcon(player.source)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (player.idPlayer != null) {
                            Icon(
                                Icons.AutoMirrored.Filled.Chat,
                                contentDescription = stringResource(R.string.tournament_message_player),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp).size(18.dp),
                            )
                        }
                        Text("${player.rating}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** Simbolino accanto all'ID FIDE: dove è stata fatta la preiscrizione (app, tourn o Vesus).
 * Niente simbolo se non si sa (preiscrizioni più vecchie). */
@Composable
private fun RegistrationSourceIcon(source: String?) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val modifier = Modifier.padding(start = 6.dp).size(14.dp)
    when (source) {
        "app" -> Icon(Icons.Filled.PhoneAndroid, contentDescription = stringResource(R.string.tournament_source_app), tint = tint, modifier = modifier)
        "tourn" -> Icon(Icons.Filled.Language, contentDescription = stringResource(R.string.tournament_source_tourn), tint = tint, modifier = modifier)
        "organizer" -> Icon(Icons.Filled.HowToReg, contentDescription = stringResource(R.string.tournament_source_organizer), tint = tint, modifier = modifier)
        "vesus" -> Box(
            modifier = modifier.border(1.dp, tint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("V", color = tint, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { contentDescription = "Vesus" })
        }
    }
}

private enum class RegistrationWindow { OPEN, NOT_YET_OPEN, CLOSED, STARTED }

/** Ci si può iscrivere solo nella finestra inizioIscrizioni/fineIscrizioni del torneo, e
 * mai una volta che il torneo è InCorso/Concluso (controllato PRIMA delle date, stesso
 * ordine di TournamentRegistrationService.CheckRegistrationWindow e di
 * torneo-dettaglio.html/registrationWindowStatus sul sito) - l'enforcement reale resta
 * lato server, questo è solo per non mostrare abilitato un pulsante "Preiscriviti" che
 * fallirebbe comunque. LocalDateTime, non Instant: il server invia orari locali "a muro",
 * stesso trattamento di inizio/fine torneo (vedi formatRange sotto). */
private fun registrationWindowStatus(tournament: TournamentSummary): RegistrationWindow {
    if (tournament.lifecycleStatus != 0) return RegistrationWindow.STARTED
    val now = LocalDateTime.now()
    val inizio = tournament.inizioIscrizioni?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    if (inizio != null && now < inizio) return RegistrationWindow.NOT_YET_OPEN
    val fine = tournament.fineIscrizioni?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    if (fine != null && now > fine) return RegistrationWindow.CLOSED
    return RegistrationWindow.OPEN
}

private fun formatTempo(tournament: TournamentSummary): String {
    val minuti = tournament.tempoMinuti
    if (minuti != null) {
        val incremento = tournament.tempoIncremento ?: 0
        return "$minuti+$incremento"
    }
    return TEMPO_LABELS[tournament.tipologiaTempo] ?: ""
}

private fun formatRange(inizioIso: String, fineIso: String): String {
    val inizio = runCatching { LocalDateTime.parse(inizioIso) }.getOrNull() ?: return inizioIso
    val fine = runCatching { LocalDateTime.parse(fineIso) }.getOrNull()
    val startLabel = inizio.toLocalDate().format(dateFormatter).replaceFirstChar { it.uppercase() }
    if (fine == null || fine.toLocalDate() == inizio.toLocalDate()) return startLabel
    val endLabel = fine.toLocalDate().format(dateFormatter)
    return "$startLabel – $endLabel"
}
