package org.chessora.app.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Specchio di OnlinePaymentService.TournamentFeeInfo (GET api/pagamenti/torneo/{id}): quota
 * del torneo per l'utente autenticato, calcolata dal server dalle fasce di prezzo. [due] è
 * quanto resta da versare; [satispayAvailable] false = il circolo non ha collegato Satispay
 * (o l'organizzatore ha segnato che non paga).
 */
@Serializable
data class TournamentFeeInfo(
    val satispayAvailable: Boolean = false,
    val amount: Double? = null,
    val currency: String = "EUR",
    val alreadyPaid: Double = 0.0,
    val due: Double = 0.0,
    val isEntrant: Boolean = false,
    val notPaid: Boolean = false,
    val paymentPending: Boolean = false,
)

/** POST api/pagamenti/torneo/{id}/satispay: pagamento creato, da aprire in [paymentUrl]
 * (pagina Satispay, mai in una WebView: l'app Satispay la intercetta). */
@Serializable
data class StartedPayment(
    val id: Int,
    val paymentUrl: String,
    val amount: Double,
    val currency: String = "EUR",
)

/** GET api/pagamenti/satispay/attivo?club=...: il circolo ha collegato Satispay. */
@Serializable
data class ClubSatispayEnabled(val enabled: Boolean = false)

/** GET api/pagamenti/{id}: stato riletto dal server presso Satispay. */
@Serializable
data class OnlinePaymentStatus(
    val id: Int,
    val status: String,
    val amount: Double = 0.0,
    val currency: String = "EUR",
    val purpose: String = "",
    val referenceId: Int = 0,
    val applied: Boolean = false,
) {
    val isAccepted: Boolean get() = status == "ACCEPTED"
    val isCanceled: Boolean get() = status == "CANCELED"
}
