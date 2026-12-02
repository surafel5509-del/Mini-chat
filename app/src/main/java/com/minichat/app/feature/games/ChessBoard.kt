package com.minichat.app.feature.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minichat.app.domain.model.ChessSquares

private val LightSquare = Color(0xFFF0E6CF)
private val DarkSquare = Color(0xFF6C8B62)
private val SelectedTint = Color(0x99F7D154)
private val LastMoveTint = Color(0x66F7D154)
private val CheckTint = Color(0x99E4572E)

private val WhitePieces = mapOf(
    "K" to "♔", "Q" to "♕", "R" to "♖", "B" to "♗", "N" to "♘", "P" to "♙",
)
private val BlackPieces = mapOf(
    "k" to "♚", "q" to "♛", "r" to "♜", "b" to "♝", "n" to "♞", "p" to "♟",
)

fun glyphFor(piece: String): String =
    WhitePieces[piece] ?: BlackPieces[piece] ?: ""

/**
 * Premium 8×8 board. It only renders server state and reports taps — legality, checks and
 * results are decided by the database, never by this composable.
 */
@Composable
fun ChessBoard(
    board: List<String>,
    selected: Int?,
    lastFrom: String?,
    lastTo: String?,
    checkSquare: Int?,
    interactive: Boolean,
    mySideIsWhite: Boolean,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val flipped = !mySideIsWhite
    val fontSize = with(LocalDensity.current) { 30.sp }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(DarkSquare),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            for (visualRank in 0 until 8) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    for (visualFile in 0 until 8) {
                        val rank = if (flipped) 7 - visualRank else visualRank
                        val file = if (flipped) 7 - visualFile else visualFile
                        val index = rank * 8 + file
                        val piece = board.getOrElse(index) { "" }
                        val isLight = (rank + file) % 2 == 0
                        val base = if (isLight) LightSquare else DarkSquare
                        val squareName = ChessSquares.nameOf(index)
                        val tint = when {
                            selected == index -> SelectedTint
                            lastFrom == squareName || lastTo == squareName -> LastMoveTint
                            checkSquare == index -> CheckTint
                            else -> Color.Transparent
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(base)
                                .then(
                                    if (tint != Color.Transparent) {
                                        Modifier.background(tint)
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(
                                    if (selected == index) {
                                        Modifier.border(2.dp, Color(0xFF1A1608), RoundedCornerShape(2.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable(enabled = interactive) { onSquareTap(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (piece.isNotEmpty()) {
                                Text(
                                    text = glyphFor(piece),
                                    fontSize = fontSize,
                                    color = if (piece == piece.uppercase()) Color(0xFF23231F) else Color(0xFF141414),
                                )
                            }
                            if (file == 0) {
                                Text(
                                    text = (8 - rank).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLight) DarkSquare else LightSquare.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(2.dp),
                                )
                            }
                            if (rank == 7) {
                                Text(
                                    text = ChessSquares.nameOf(index).take(1),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLight) DarkSquare else LightSquare.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Compact list of moves in "1. e2e4 e7e5" style. */
@Composable
fun MoveHistoryStrip(
    notations: List<String>,
    modifier: Modifier = Modifier,
) {
    val rows = notations.chunked(2)
    Column(modifier = modifier) {
        if (rows.isEmpty()) {
            Text(
                text = "No moves yet",
                style = MaterialTheme.typography.bodySmall,
                color = com.minichat.app.design.theme.MiniChatTheme.extra.textSecondary,
            )
            return@Column
        }
        rows.forEachIndexed { pairIndex, pair ->
            val number = pairIndex + 1
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(
                    text = "$number.",
                    style = MaterialTheme.typography.labelMedium,
                    color = com.minichat.app.design.theme.MiniChatTheme.extra.textSecondary,
                    modifier = Modifier.padding(end = 8.dp),
                )
                pair.forEachIndexed { index, move ->
                    Text(
                        text = move,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (index == pair.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
            }
        }
    }
}
