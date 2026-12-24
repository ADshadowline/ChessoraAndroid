package org.chessora.app.ui.training

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import org.chessora.app.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import org.chessora.app.training.AnalysisWorker

private val EngineGold = Color(0xFFE6B800)

/**
 * Piccolo indicatore nella barra in alto (sempre visibile): compare mentre il motore
 * analizza le partite in background (training/AnalysisWorker), con l'icona che pulsa e
 * l'avanzamento "3/12", e resta visibile ("In attesa") se "Analizza ora" è in coda per
 * ripartire. Toccandolo si apre "Motore e analisi".
 */
@Composable
fun EngineRunningIndicator(onClick: () -> Unit) {
    val context = LocalContext.current
    val wm = remember { WorkManager.getInstance(context) }
    val now by remember { wm.getWorkInfosForUniqueWorkFlow(AnalysisWorker.NOW_NAME) }.collectAsState(initial = emptyList())
    val periodic by remember { wm.getWorkInfosForUniqueWorkFlow(AnalysisWorker.PERIODIC_NAME) }.collectAsState(initial = emptyList())
    val running = (now + periodic).firstOrNull { it.state == WorkInfo.State.RUNNING }
    // "Analizza ora" interrotta (es. app chiusa) o in attesa di rete: è in coda e ripartirà.
    val waiting = running == null && now.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
    if (running == null && !waiting) return

    val done = running?.progress?.getInt(AnalysisWorker.PROGRESS_DONE, -1) ?: -1
    val total = running?.progress?.getInt(AnalysisWorker.PROGRESS_TOTAL, -1) ?: -1
    val pulse by rememberInfiniteTransition(label = "engine").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
        label = "enginePulse",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, EngineGold.copy(alpha = 0.7f)),
        modifier = Modifier.padding(end = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            // Immagine del "pensatore" al posto dell'icona del processore (scelta dell'utente).
            Image(
                painter = painterResource(R.drawable.engine_thinker),
                contentDescription = "Motore di analisi in funzione",
                modifier = Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).alpha(if (waiting) 0.5f else pulse),
            )
            Text(
                when {
                    waiting -> " In attesa"
                    total > 0 -> " ${done.coerceAtLeast(0)}/$total"
                    else -> " Analisi"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = EngineGold,
            )
        }
    }
}
