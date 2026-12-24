package org.chessora.app.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import org.chessora.app.ui.chessboard.ChessBoardView

/**
 * Stato di una scacchiera di allenamento: parte da una posizione qualsiasi, accetta solo mosse
 * legali del lato che deve muovere quando [interactive] è true, e permette alla schermata di
 * giocare mosse "dell'avversario" ([playUci]) o di tornare indietro ([undo]).
 */
class TrainingBoardState(startFen: String) {
    private val board = Board().apply { loadFromFen(startFen) }
    var fen by mutableStateOf(board.fen)
        private set
    var selected by mutableStateOf<Square?>(null)
        private set
    var lastMove by mutableStateOf<Pair<Square, Square>?>(null)
        private set
    var pendingPromotion by mutableStateOf<List<Move>?>(null)
        private set
    var interactive by mutableStateOf(true)

    val sideToMove: Side get() = board.sideToMove
    val isMated: Boolean get() = board.isMated

    fun reset(newFen: String) {
        board.loadFromFen(newFen)
        fen = board.fen
        selected = null
        lastMove = null
        pendingPromotion = null
    }

    /** Gioca una mossa UCI ("e2e4", "e7e8q"); false se non è legale. */
    fun playUci(uci: String): Boolean {
        val move = board.legalMoves().firstOrNull { it.toString().equals(uci, ignoreCase = true) } ?: return false
        apply(move)
        return true
    }

    fun undo() {
        runCatching { board.undoMove() }
        fen = board.fen
        selected = null
        lastMove = null
    }

    fun legalFrom(square: Square): Set<Square> = board.legalMoves().filter { it.from == square }.map { it.to }.toSet()

    internal fun tap(square: Square, onUserMove: (String) -> Unit) {
        if (!interactive || pendingPromotion != null) return
        val sel = selected
        if (sel == null || sel == square) {
            selected = if (sel == null && isOwn(square)) square else null
            return
        }
        val candidates = board.legalMoves().filter { it.from == sel && it.to == square }
        when {
            candidates.isEmpty() -> selected = if (isOwn(square)) square else null
            candidates.size == 1 -> {
                apply(candidates[0])
                onUserMove(candidates[0].toString())
            }
            else -> pendingPromotion = candidates
        }
    }

    internal fun promote(type: PieceType, onUserMove: (String) -> Unit) {
        val move = pendingPromotion?.firstOrNull { it.promotion?.pieceType == type } ?: return
        pendingPromotion = null
        apply(move)
        onUserMove(move.toString())
    }

    internal fun cancelPromotion() {
        pendingPromotion = null
        selected = null
    }

    private fun apply(move: Move) {
        board.doMove(move)
        fen = board.fen
        lastMove = move.from to move.to
        selected = null
    }

    private fun isOwn(square: Square): Boolean {
        val piece = board.getPiece(square)
        return piece != Piece.NONE && piece.pieceSide == board.sideToMove
    }
}

@Composable
fun rememberTrainingBoardState(key: Any?, fen: String): TrainingBoardState = remember(key) { TrainingBoardState(fen) }

/** Scacchiera di allenamento: [flipped] = vista dal Nero; [onUserMove] riceve la mossa UCI
 * appena giocata dal socio (già eseguita sulla scacchiera). [marker] colora una casella
 * (verde = giusto, rosso = sbagliato) per un riscontro immediato. */
@Composable
fun TrainingBoard(
    state: TrainingBoardState,
    flipped: Boolean,
    onUserMove: (String) -> Unit,
    modifier: Modifier = Modifier,
    marker: Pair<Square, Color>? = null,
) {
    val dots = state.selected?.let { state.legalFrom(it) } ?: emptySet()
    Box(modifier = modifier.fillMaxWidth().aspectRatio(1f)) {
        ChessBoardView(fen = state.fen, flipped = flipped, modifier = Modifier.fillMaxWidth())
        Column(modifier = Modifier.fillMaxSize()) {
            for (displayRank in 0..7) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (displayFile in 0..7) {
                        val rank = if (flipped) 7 - displayRank else displayRank
                        val file = if (flipped) 7 - displayFile else displayFile
                        val square = Square.valueOf("${'A' + file}${8 - rank}")
                        val last = state.lastMove
                        val highlight = when {
                            marker?.first == square -> marker.second
                            last != null && (square == last.first || square == last.second) -> LastMoveColor
                            else -> Color.Transparent
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(highlight)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    state.tap(square, onUserMove)
                                },
                        ) {
                            when {
                                square == state.selected -> Box(Modifier.fillMaxSize().border(3.dp, SelectionColor))
                                square in dots -> Box(Modifier.size(16.dp).clip(CircleShape).background(DotColor))
                            }
                        }
                    }
                }
            }
        }
    }
    if (state.pendingPromotion != null) {
        AlertDialog(
            onDismissRequest = { state.cancelPromotion() },
            title = { Text("Promozione") },
            text = {
                Column {
                    listOf(PieceType.QUEEN to "Donna", PieceType.ROOK to "Torre", PieceType.BISHOP to "Alfiere", PieceType.KNIGHT to "Cavallo").forEach { (t, label) ->
                        TextButton(onClick = { state.promote(t, onUserMove) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { state.cancelPromotion() }) { Text("Annulla") } },
        )
    }
}

private val LastMoveColor = Color(0x66F6E05E)
private val SelectionColor = Color(0xCCFFC107)
private val DotColor = Color(0x992E7D32)
val CorrectColor = Color(0x8843A047)
val WrongColor = Color(0x88E53935)

/** Casella d'arrivo di una mossa UCI. */
fun uciTarget(uci: String): Square? = runCatching { Square.valueOf(uci.substring(2, 4).uppercase()) }.getOrNull()
