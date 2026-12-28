package com.ldmraerher.chessreview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldmraerher.chessreview.chess.*
import kotlin.math.hypot

data class BoardArrow(
    val from: Int,
    val to: Int,
    val color: Color,
    val alpha: Float = 0.88f,
    val scale: Float = 1f
)

@Composable
fun ChessBoardView(
    boardSize: Dp,
    position: ChessPosition,
    fenKey: String,
    theme: BoardTheme,
    flipped: Boolean,
    lastMove: ChessMove?,
    badgeSquare: Int?,
    badgeClassification: MoveClassification?,
    hintSquare: Int?,
    arrows: List<BoardArrow>,
    interactiveEnabled: Boolean,
    onUserMove: (ChessMove) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSquare by remember(fenKey) { mutableStateOf<Int?>(null) }
    var pendingPromo by remember(fenKey) { mutableStateOf<Pair<Int, Int>?>(null) }

    val legalFromSelected = remember(fenKey, selectedSquare, interactiveEnabled) {
        val sel = selectedSquare
        if (sel != null && interactiveEnabled) position.legalMoves().filter { it.from == sel }
        else emptyList()
    }

    val kingInCheckSq = remember(fenKey) {
        if (position.isInCheck(position.sideToMove)) position.kingSquare(position.sideToMove) else null
    }

    val sqSize: Dp = boardSize / 8f
    val sqPx = with(LocalDensity.current) { sqSize.toPx() }

    Box(
        modifier = modifier
            .size(boardSize)
            .shadow(8.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
    ) {
        Column(modifier = Modifier.size(boardSize)) {
            for (vRow in 0..7) {
                Row(modifier = Modifier.height(sqSize)) {
                    for (vCol in 0..7) {
                        val sq = if (flipped) vRow * 8 + (7 - vCol) else (7 - vRow) * 8 + vCol
                        val isLight = ((sq % 8) + (sq / 8)) % 2 == 1
                        val isLast = lastMove?.from == sq || lastMove?.to == sq
                        val isSelected = selectedSquare == sq
                        val isHint = hintSquare == sq
                        val isChecked = kingInCheckSq == sq
                        val isLegalDest = legalFromSelected.any { it.to == sq }
                        val piece = position.squares[sq]

                        Box(
                            modifier = Modifier
                                .size(sqSize)
                                .background(if (isLight) theme.lightColor else theme.darkColor)
                                .clickable(enabled = interactiveEnabled) {
                                    if (selectedSquare != null) {
                                        val matching = position.legalMoves().filter { it.from == selectedSquare && it.to == sq }
                                        val first = matching.firstOrNull()
                                        if (first != null) {
                                            if (matching.size > 1 || first.promotion != null) {
                                                pendingPromo = selectedSquare!! to sq
                                            } else {
                                                selectedSquare = null
                                                onUserMove(first)
                                            }
                                            return@clickable
                                        }
                                    }
                                    selectedSquare = if (piece != null && piece.color == position.sideToMove && selectedSquare != sq) sq else null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLast) {
                                Box(Modifier.fillMaxSize().background(Color(0xFFF6F659).copy(alpha = 0.45f)))
                            }
                            if (isSelected) {
                                Box(Modifier.fillMaxSize().background(Color(0xFFFAD840).copy(alpha = 0.55f)))
                            }
                            if (isHint) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF81B64C).copy(alpha = 0.28f))
                                        .border(2.5.dp, Color(0xFF81B64C))
                                )
                            }
                            if (isChecked) {
                                Box(
                                    Modifier.fillMaxSize().background(
                                        Brush.radialGradient(listOf(Color.Red.copy(alpha = 0.82f), Color.Transparent))
                                    )
                                )
                            }

                            if (vCol == 0) {
                                Text(
                                    text = "${(sq / 8) + 1}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLight) theme.darkColor else theme.lightColor,
                                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                                )
                            }
                            if (vRow == 7) {
                                Text(
                                    text = ('a'.code + (sq % 8)).toChar().toString(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLight) theme.darkColor else theme.lightColor,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                                )
                            }

                            if (piece != null) {
                                ChessPieceView(piece = piece, size = sqSize * 0.86f)
                            }

                            if (isLegalDest) {
                                if (piece != null) {
                                    Box(
                                        Modifier
                                            .fillMaxSize(0.88f)
                                            .border(3.dp, Color.Black.copy(alpha = 0.26f), CircleShape)
                                    )
                                } else {
                                    Box(
                                        Modifier
                                            .size(sqSize * 0.30f)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.24f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (arrows.isNotEmpty()) {
            Canvas(modifier = Modifier.size(boardSize)) {
                for (arrow in arrows) {
                    val fromPt = squareCenter(arrow.from, flipped, sqPx)
                    val toPt = squareCenter(arrow.to, flipped, sqPx)
                    val dx = toPt.x - fromPt.x
                    val dy = toPt.y - fromPt.y
                    val len = hypot(dx, dy)
                    if (len < 2f) continue

                    val ux = dx / len; val uy = dy / len
                    val px = -uy; val py = ux
                    val headLen = sqPx * 0.42f * arrow.scale
                    val headW = sqPx * 0.54f * arrow.scale
                    val shaftW = sqPx * 0.20f * arrow.scale
                    val start = Offset(fromPt.x + ux * (shaftW * 0.4f), fromPt.y + uy * (shaftW * 0.4f))
                    val neck = Offset(toPt.x - ux * headLen, toPt.y - uy * headLen)

                    val path = Path().apply {
                        moveTo(start.x + px * shaftW / 2f, start.y + py * shaftW / 2f)
                        lineTo(neck.x + px * shaftW / 2f, neck.y + py * shaftW / 2f)
                        lineTo(neck.x + px * headW / 2f, neck.y + py * headW / 2f)
                        lineTo(toPt.x, toPt.y)
                        lineTo(neck.x - px * headW / 2f, neck.y - py * headW / 2f)
                        lineTo(neck.x - px * shaftW / 2f, neck.y - py * shaftW / 2f)
                        lineTo(start.x - px * shaftW / 2f, start.y - py * shaftW / 2f)
                        close()
                    }
                    drawPath(path, color = arrow.color.copy(alpha = arrow.alpha))
                }
            }
        }

        if (badgeSquare != null && badgeClassification != null) {
            val f = badgeSquare % 8
            val r = badgeSquare / 8
            val col = if (flipped) (7 - f) else f
            val row = if (flipped) r else (7 - r)
            val badgeDp = maxOf(18.dp, sqSize * 0.44f)
            val xOff = minOf(boardSize - badgeDp, sqSize * col.toFloat() + sqSize - badgeDp * 0.72f)
            val yOff = maxOf(0.dp, sqSize * row.toFloat() - badgeDp * 0.14f)

            Box(
                modifier = Modifier
                    .offset(x = xOff, y = yOff)
                    .size(badgeDp)
                    .clip(CircleShape)
                    .background(badgeClassification.color)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeClassification.badgeText,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        pendingPromo?.let { (fromSq, toSq) ->
            Box(
                modifier = Modifier
                    .size(boardSize)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { pendingPromo = null },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF262421))
                        .padding(12.dp)
                ) {
                    for (pt in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF383530))
                                .clickable {
                                    pendingPromo = null
                                    selectedSquare = null
                                    onUserMove(ChessMove(fromSq, toSq, pt))
                                }
                                .padding(6.dp)
                        ) {
                            ChessPieceView(piece = ChessPiece(position.sideToMove, pt), size = sqSize * 0.85f)
                        }
                    }
                }
            }
        }
    }
}

private fun squareCenter(sq: Int, flipped: Boolean, sqPx: Float): Offset {
    val f = sq % 8
    val r = sq / 8
    val col = if (flipped) (7 - f) else f
    val row = if (flipped) r else (7 - r)
    return Offset((col + 0.5f) * sqPx, (row + 0.5f) * sqPx)
}
