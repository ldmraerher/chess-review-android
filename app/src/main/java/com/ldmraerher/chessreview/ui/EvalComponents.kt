package com.ldmraerher.chessreview.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldmraerher.chessreview.chess.AnalyzedMove
import com.ldmraerher.chessreview.chess.EngineEval
import com.ldmraerher.chessreview.chess.MoveClassification
import kotlin.math.roundToInt

@Composable
fun EvalBarView(eval: EngineEval, flipped: Boolean, modifier: Modifier = Modifier) {
    val targetFrac = eval.barWhiteFraction.toFloat()
    val whiteFrac by animateFloatAsState(targetValue = targetFrac, label = "evalBar")

    Box(
        modifier = modifier
            .width(24.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, Color.White.opacityCompat(0.12f), RoundedCornerShape(4.dp))
    ) {
        Column(Modifier.fillMaxSize()) {
            if (flipped) {
                Box(Modifier.fillMaxWidth().weight(maxOf(0.03f, whiteFrac)).background(Color(0xFFF0EFEC)))
                Box(Modifier.fillMaxWidth().weight(maxOf(0.03f, 1f - whiteFrac)).background(Color(0xFF2B2926)))
            } else {
                Box(Modifier.fillMaxWidth().weight(maxOf(0.03f, 1f - whiteFrac)).background(Color(0xFF2B2926)))
                Box(Modifier.fillMaxWidth().weight(maxOf(0.03f, whiteFrac)).background(Color(0xFFF0EFEC)))
            }
        }

        val showBottom = if (flipped) whiteFrac < 0.5f else whiteFrac >= 0.5f
        val textColor = if (whiteFrac >= 0.5f) Color(0xFF24221F) else Color.White

        Text(
            text = eval.formattedLabel,
            color = textColor,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = Modifier
                .align(if (showBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(vertical = 3.dp)
        )
    }
}

@Composable
fun EvalGraphView(
    moves: List<AnalyzedMove>,
    currentPlyIndex: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF23211E))
            .border(1.dp, Color.White.opacityCompat(0.10f), RoundedCornerShape(8.dp))
            .pointerInput(moves.size) {
                detectTapGestures { offset ->
                    if (moves.isEmpty()) return@detectTapGestures
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val idx = (frac * moves.size).roundToInt() - 1
                    onSelectPly(idx.coerceIn(-1, moves.size - 1))
                }
            }
            .pointerInput(moves.size) {
                detectHorizontalDragGestures { change, _ ->
                    if (moves.isEmpty()) return@detectHorizontalDragGestures
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val idx = (frac * moves.size).roundToInt() - 1
                    onSelectPly(idx.coerceIn(-1, moves.size - 1))
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h / 2f
            val total = maxOf(1, moves.size)

            drawLine(
                color = Color.White.copy(alpha = 0.18f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )

            if (moves.isNotEmpty()) {
                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * (1f - EngineEval.START.barWhiteFraction.toFloat()))
                    for ((idx, m) in moves.withIndex()) {
                        val x = w * (idx + 1).toFloat() / total.toFloat()
                        val y = h * (1f - m.evalAfter.barWhiteFraction.toFloat())
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.88f), Color.White.copy(alpha = 0.50f)))
                )

                for (m in moves) {
                    if (m.classification in listOf(
                            MoveClassification.BLUNDER,
                            MoveClassification.MISTAKE,
                            MoveClassification.BRILLIANT,
                            MoveClassification.GREAT
                        )
                    ) {
                        val x = w * (m.ply + 1).toFloat() / total.toFloat()
                        val y = h * (1f - m.evalAfter.barWhiteFraction.toFloat())
                        drawCircle(color = Color.White, radius = 5.5f, center = Offset(x, y))
                        drawCircle(color = m.classification.color, radius = 4.2f, center = Offset(x, y))
                    }
                }

                val clamped = currentPlyIndex.coerceIn(-1, moves.size - 1)
                val curX = w * (clamped + 1).toFloat() / total.toFloat()
                drawLine(
                    color = Color(0xFF81B64C),
                    start = Offset(curX, 0f),
                    end = Offset(curX, h),
                    strokeWidth = 4f
                )
            }
        }
    }
}

private fun Color.opacityCompat(alpha: Float): Color = copy(alpha = alpha)
