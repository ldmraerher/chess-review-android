package com.ldmraerher.chessreview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.ldmraerher.chessreview.chess.ChessPiece
import com.ldmraerher.chessreview.chess.PieceColor
import com.ldmraerher.chessreview.chess.PieceType

@Composable
fun ChessPieceView(piece: ChessPiece, size: Dp, modifier: Modifier = Modifier) {
    val fillColor = if (piece.color == PieceColor.WHITE) Color(0xFFFAF8F0) else Color(0xFF2E2C29)
    val strokeColor = if (piece.color == PieceColor.WHITE) Color(0xFF2B2926) else Color(0xFF121110)
    val detailColor = if (piece.color == PieceColor.WHITE) Color(0xFF363430) else Color(0xFFC8C5BF)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val mainStroke = Stroke(width = maxOf(2f, w * 0.044f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val detailStroke = Stroke(width = maxOf(1.6f, w * 0.032f), cap = StrokeCap.Round, join = StrokeJoin.Round)

        val body = Path()
        val detail = Path()
        when (piece.type) {
            PieceType.PAWN -> buildPawn(w, h, body, detail)
            PieceType.ROOK -> buildRook(w, h, body, detail)
            PieceType.KNIGHT -> buildKnight(w, h, body, detail)
            PieceType.BISHOP -> buildBishop(w, h, body, detail)
            PieceType.QUEEN -> buildQueen(w, h, body, detail)
            PieceType.KING -> buildKing(w, h, body, detail)
        }
        drawPath(body, color = fillColor, style = Fill)
        drawPath(body, color = strokeColor, style = mainStroke)
        drawPath(detail, color = detailColor, style = detailStroke)
    }
}

private fun buildPawn(w: Float, h: Float, body: Path, detail: Path) {
    body.addOval(Rect(w * 0.35f, h * 0.16f, w * 0.65f, h * 0.40f))
    body.moveTo(w * 0.38f, h * 0.40f)
    body.lineTo(w * 0.62f, h * 0.40f)
    body.quadraticTo(w * 0.60f, h * 0.56f, w * 0.68f, h * 0.72f)
    body.lineTo(w * 0.75f, h * 0.78f)
    body.lineTo(w * 0.75f, h * 0.87f)
    body.lineTo(w * 0.25f, h * 0.87f)
    body.lineTo(w * 0.25f, h * 0.78f)
    body.lineTo(w * 0.32f, h * 0.72f)
    body.quadraticTo(w * 0.40f, h * 0.56f, w * 0.38f, h * 0.40f)
    body.close()

    detail.moveTo(w * 0.34f, h * 0.43f); detail.lineTo(w * 0.66f, h * 0.43f)
    detail.moveTo(w * 0.28f, h * 0.78f); detail.lineTo(w * 0.72f, h * 0.78f)
}

private fun buildRook(w: Float, h: Float, body: Path, detail: Path) {
    body.moveTo(w * 0.26f, h * 0.16f)
    body.lineTo(w * 0.36f, h * 0.16f); body.lineTo(w * 0.36f, h * 0.24f)
    body.lineTo(w * 0.45f, h * 0.24f); body.lineTo(w * 0.45f, h * 0.16f)
    body.lineTo(w * 0.55f, h * 0.16f); body.lineTo(w * 0.55f, h * 0.24f)
    body.lineTo(w * 0.64f, h * 0.24f); body.lineTo(w * 0.64f, h * 0.16f)
    body.lineTo(w * 0.74f, h * 0.16f); body.lineTo(w * 0.74f, h * 0.32f)
    body.lineTo(w * 0.66f, h * 0.38f); body.lineTo(w * 0.66f, h * 0.70f)
    body.lineTo(w * 0.76f, h * 0.77f); body.lineTo(w * 0.76f, h * 0.87f)
    body.lineTo(w * 0.24f, h * 0.87f); body.lineTo(w * 0.24f, h * 0.77f)
    body.lineTo(w * 0.34f, h * 0.70f); body.lineTo(w * 0.34f, h * 0.38f)
    body.lineTo(w * 0.26f, h * 0.32f)
    body.close()

    detail.moveTo(w * 0.34f, h * 0.38f); detail.lineTo(w * 0.66f, h * 0.38f)
    detail.moveTo(w * 0.34f, h * 0.70f); detail.lineTo(w * 0.66f, h * 0.70f)
    detail.moveTo(w * 0.27f, h * 0.78f); detail.lineTo(w * 0.73f, h * 0.78f)
}

private fun buildKnight(w: Float, h: Float, body: Path, detail: Path) {
    body.moveTo(w * 0.26f, h * 0.87f)
    body.lineTo(w * 0.76f, h * 0.87f); body.lineTo(w * 0.76f, h * 0.77f)
    body.quadraticTo(w * 0.79f, h * 0.56f, w * 0.74f, h * 0.34f)
    body.quadraticTo(w * 0.69f, h * 0.18f, w * 0.56f, h * 0.14f)
    body.lineTo(w * 0.50f, h * 0.11f); body.lineTo(w * 0.45f, h * 0.19f)
    body.quadraticTo(w * 0.31f, h * 0.25f, w * 0.22f, h * 0.45f)
    body.quadraticTo(w * 0.20f, h * 0.53f, w * 0.29f, h * 0.54f)
    body.lineTo(w * 0.45f, h * 0.46f)
    body.quadraticTo(w * 0.52f, h * 0.56f, w * 0.34f, h * 0.72f)
    body.lineTo(w * 0.26f, h * 0.77f)
    body.close()

    detail.addOval(Rect(w * 0.38f, h * 0.30f, w * 0.44f, h * 0.36f))
    detail.moveTo(w * 0.29f, h * 0.78f); detail.lineTo(w * 0.73f, h * 0.78f)
}

private fun buildBishop(w: Float, h: Float, body: Path, detail: Path) {
    body.addOval(Rect(w * 0.44f, h * 0.11f, w * 0.56f, h * 0.21f))
    body.moveTo(w * 0.50f, h * 0.21f)
    body.quadraticTo(w * 0.70f, h * 0.34f, w * 0.67f, h * 0.52f)
    body.quadraticTo(w * 0.66f, h * 0.63f, w * 0.62f, h * 0.70f)
    body.lineTo(w * 0.76f, h * 0.78f); body.lineTo(w * 0.76f, h * 0.87f)
    body.lineTo(w * 0.24f, h * 0.87f); body.lineTo(w * 0.24f, h * 0.78f)
    body.lineTo(w * 0.38f, h * 0.70f)
    body.quadraticTo(w * 0.34f, h * 0.63f, w * 0.33f, h * 0.52f)
    body.quadraticTo(w * 0.30f, h * 0.34f, w * 0.50f, h * 0.21f)
    body.close()

    detail.moveTo(w * 0.43f, h * 0.45f); detail.lineTo(w * 0.57f, h * 0.45f)
    detail.moveTo(w * 0.50f, h * 0.37f); detail.lineTo(w * 0.50f, h * 0.53f)
    detail.moveTo(w * 0.37f, h * 0.70f); detail.lineTo(w * 0.63f, h * 0.70f)
    detail.moveTo(w * 0.27f, h * 0.78f); detail.lineTo(w * 0.73f, h * 0.78f)
}

private fun buildQueen(w: Float, h: Float, body: Path, detail: Path) {
    val tips = listOf(0.18f to 0.28f, 0.33f to 0.21f, 0.50f to 0.17f, 0.67f to 0.21f, 0.82f to 0.28f)
    for ((tx, ty) in tips) {
        body.addOval(Rect(w * (tx - 0.035f), h * (ty - 0.035f), w * (tx + 0.035f), h * (ty + 0.035f)))
    }
    body.moveTo(w * 0.20f, h * 0.33f); body.lineTo(w * 0.33f, h * 0.52f)
    body.lineTo(w * 0.34f, h * 0.26f); body.lineTo(w * 0.46f, h * 0.48f)
    body.lineTo(w * 0.50f, h * 0.22f); body.lineTo(w * 0.54f, h * 0.48f)
    body.lineTo(w * 0.66f, h * 0.26f); body.lineTo(w * 0.67f, h * 0.52f)
    body.lineTo(w * 0.80f, h * 0.33f); body.lineTo(w * 0.70f, h * 0.71f)
    body.lineTo(w * 0.77f, h * 0.78f); body.lineTo(w * 0.77f, h * 0.87f)
    body.lineTo(w * 0.23f, h * 0.87f); body.lineTo(w * 0.23f, h * 0.78f)
    body.lineTo(w * 0.30f, h * 0.71f)
    body.close()

    detail.moveTo(w * 0.30f, h * 0.70f); detail.lineTo(w * 0.70f, h * 0.70f)
    detail.moveTo(w * 0.26f, h * 0.78f); detail.lineTo(w * 0.74f, h * 0.78f)
}

private fun buildKing(w: Float, h: Float, body: Path, detail: Path) {
    body.moveTo(w * 0.50f, h * 0.29f)
    body.quadraticTo(w * 0.70f, h * 0.26f, w * 0.79f, h * 0.44f)
    body.quadraticTo(w * 0.80f, h * 0.58f, w * 0.70f, h * 0.71f)
    body.lineTo(w * 0.77f, h * 0.78f); body.lineTo(w * 0.77f, h * 0.87f)
    body.lineTo(w * 0.23f, h * 0.87f); body.lineTo(w * 0.23f, h * 0.78f)
    body.lineTo(w * 0.30f, h * 0.71f)
    body.quadraticTo(w * 0.20f, h * 0.58f, w * 0.21f, h * 0.44f)
    body.quadraticTo(w * 0.30f, h * 0.26f, w * 0.50f, h * 0.29f)
    body.close()

    detail.moveTo(w * 0.50f, h * 0.11f); detail.lineTo(w * 0.50f, h * 0.28f)
    detail.moveTo(w * 0.41f, h * 0.18f); detail.lineTo(w * 0.59f, h * 0.18f)
    detail.moveTo(w * 0.50f, h * 0.31f); detail.lineTo(w * 0.50f, h * 0.69f)
    detail.moveTo(w * 0.30f, h * 0.70f); detail.lineTo(w * 0.70f, h * 0.70f)
    detail.moveTo(w * 0.26f, h * 0.78f); detail.lineTo(w * 0.74f, h * 0.78f)
}
