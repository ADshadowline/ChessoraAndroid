package org.chessora.app.ui.analysis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Frasi di prova, una diversa a ogni tocco di "Prova la voce". */
private val SAMPLES = listOf(
    Triple("Oh no!", VoiceMood.ALARM, "Mossa 23: donna d 5 è un errore grave. Lascia la donna senza difesa. Il Nero risponde cavallo prende d 5 e passa in netto vantaggio."),
    Triple("Bellissima!", VoiceMood.PRAISE, "Torre prende e 7 è l'unica mossa che vince. Ora il re nero è senza riparo, e il Bianco ha un attacco decisivo."),
    Triple("Mmh.", VoiceMood.CAUTION, "Alfiere g 5 è un'imprecisione. Meglio arroccare subito: il re al centro può diventare un bersaglio."),
    Triple("Ecco il resoconto della partita!", VoiceMood.CALM, "Il Bianco ha giocato con precisione dell'ottantadue per cento. Il momento decisivo è stato alla mossa 31."),
)

/**
 * Impostazioni del commento vocale delle partite analizzate (stesse preferenze del dialogo
 * "Analisi computer"): attivo, voce femminile o maschile, lettura espressiva, velocità e voci
 * online. Con un pulsante per ascoltare subito il risultato.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var s by remember { mutableStateOf(AnalysisSettings.load(context)) }
    val voice = remember { mutableStateOf<MoveVoice?>(null) }
    var sample by remember { mutableStateOf(0) }
    DisposableEffect(Unit) { onDispose { voice.value?.shutdown() } }

    fun update(next: AnalysisSettings) {
        s = next
        // Si riparte dalle preferenze salvate per non toccare i parametri del motore.
        AnalysisSettings.save(
            context,
            AnalysisSettings.load(context).copy(
                voiceOn = next.voiceOn, voiceMale = next.voiceMale, voiceExpressive = next.voiceExpressive,
                voiceRate = next.voiceRate, voiceOnline = next.voiceOnline,
            ),
        )
        voice.value?.let { AnalysisSettings.applyVoice(it, next) }
    }

    fun test() {
        val v = voice.value ?: MoveVoice(context).also { voice.value = it }
        AnalysisSettings.applyVoice(v, s)
        val (interjection, mood, text) = SAMPLES[sample % SAMPLES.size]
        sample++
        v.speak(text, mood, interjection)
    }

    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Commento vocale delle partite", fontWeight = FontWeight.Bold)
                    Text("Una voce legge la spiegazione delle mosse nell'analisi della partita.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = s.voiceOn, onCheckedChange = { update(s.copy(voiceOn = it)) })
            }
            if (s.voiceOn) {
                Text("Voce", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!s.voiceMale, { update(s.copy(voiceMale = false)) }, { Text("♀ Femminile") })
                    FilterChip(s.voiceMale, { update(s.copy(voiceMale = true)) }, { Text("♂ Maschile") })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Lettura espressiva", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Esclamazioni, tono acceso sugli errori e sulle belle mosse, pause tra le frasi.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(checked = s.voiceExpressive, onCheckedChange = { update(s.copy(voiceExpressive = it)) })
                }
                Text("Velocità", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnalysisSettings.VOICE_RATES.forEach { r ->
                        val label = when (r) {
                            85 -> "Lenta"
                            95 -> "Calma"
                            105 -> "Normale"
                            115 -> "Svelta"
                            else -> "Rapida"
                        }
                        FilterChip(s.voiceRate == r, { update(s.copy(voiceRate = r)) }, { Text(label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Voci di qualità superiore (online)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Con la connessione usa le voci di rete di Google, più naturali; senza rete quelle del telefono.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(checked = s.voiceOnline, onCheckedChange = { update(s.copy(voiceOnline = it)) })
                }
                OutlinedButton(onClick = { test() }, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("Prova la voce")
                }
                Text(
                    "Se manca la voce maschile o femminile, installa le voci italiane di \"Servizi di sintesi vocale di Google\" dalle impostazioni di Android (Sintesi vocale).",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
