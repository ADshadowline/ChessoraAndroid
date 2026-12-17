package org.chessora.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Riceve chessora://pagamento?id=N (aperto da www.chessora.org/app/pagamento.html, la
 * redirect_url che Satispay apre a pagamento concluso) e riporta in primo piano l'app
 * così com'era, senza creare una seconda MainActivity nel task del browser. L'esito lo
 * controlla poi la schermata del torneo al suo ON_RESUME (TournamentDetailViewModel.
 * checkPendingPayment), il server resta l'unica fonte di verità sullo stato.
 */
class PaymentReturnActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        )
        finish()
    }
}
