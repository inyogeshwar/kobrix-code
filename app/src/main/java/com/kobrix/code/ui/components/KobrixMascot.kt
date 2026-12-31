package com.kobrix.code.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kobrix.code.core.model.MascotState
import kotlinx.coroutines.delay

/**
 * Vector anime chibi developer mascot anchored above the composer bar.
 * Transitions seamlessly across IDLE (waving), THINKING (? mark),
 * CODING (laptop </>), and CELEBRATING (stars & relaxed smile).
 */
@Composable
fun KobrixMascot(
    state: MascotState,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val inf = rememberInfiniteTransition(label = "mascot")
    val bob by inf.animateFloat(
        initialValue = -1.0f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val waveAngle = if (state == MascotState.CODING || state == MascotState.CELEBRATING) {
        inf.animateFloat(
            initialValue = -10f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "wave"
        ).value
    } else 4f
    val pulse = if (state == MascotState.THINKING || state == MascotState.CELEBRATING) {
        inf.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pulse"
        ).value
    } else 1f
    val blinking = false

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val yOff = bob * (h / 84f)

        val outline = Color(0xFF1E1412)
        val hairBase = Color(0xFF4F2B1D)
        val hairShade = Color(0xFF391D13)
        val skin = Color(0xFFFFDFCA)
        val blush = Color(0xFFF99CA8)
        val hoodie = Color(0xFF18181C)
        val crimson = Color(0xFFE11D48)

        // Subtle shadow at feet on composer top edge
        drawOval(
            color = Color.Black.copy(alpha = 0.14f),
            topLeft = Offset(w * 0.24f, h * 0.89f),
            size = Size(w * 0.52f, h * 0.08f)
        )

        // Shoes & legs
        drawRoundRect(
            color = Color(0xFF27272D),
            topLeft = Offset(w * 0.35f, h * 0.78f + yOff * 0.3f),
            size = Size(w * 0.11f, h * 0.13f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = Color(0xFF27272D),
            topLeft = Offset(w * 0.54f, h * 0.78f + yOff * 0.3f),
            size = Size(w * 0.11f, h * 0.13f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Crimson sneaker accents
        drawRoundRect(
            color = crimson,
            topLeft = Offset(w * 0.34f, h * 0.85f),
            size = Size(w * 0.13f, h * 0.065f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = crimson,
            topLeft = Offset(w * 0.53f, h * 0.85f),
            size = Size(w * 0.13f, h * 0.065f),
            cornerRadius = CornerRadius(8f, 8f)
        )

        // Hoodie torso
        drawRoundRect(
            color = hoodie,
            topLeft = Offset(w * 0.30f, h * 0.54f + yOff * 0.6f),
            size = Size(w * 0.40f, h * 0.28f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(w * 0.30f, h * 0.54f + yOff * 0.6f),
            size = Size(w * 0.40f, h * 0.28f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = w * 0.02f)
        )
        // Crimson hoodie collar trim + </> emblem
        drawLine(
            color = crimson,
            start = Offset(w * 0.38f, h * 0.57f + yOff * 0.6f),
            end = Offset(w * 0.62f, h * 0.57f + yOff * 0.6f),
            strokeWidth = w * 0.03f,
            cap = StrokeCap.Round
        )

        // Left & right arms depending on state
        if (state == MascotState.IDLE) {
            // Left arm waving up
            rotate(degrees = waveAngle, pivot = Offset(w * 0.31f, h * 0.58f + yOff * 0.6f)) {
                drawRoundRect(
                    color = hoodie,
                    topLeft = Offset(w * 0.16f, h * 0.44f + yOff * 0.6f),
                    size = Size(w * 0.14f, h * 0.17f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawCircle(
                    color = skin,
                    radius = w * 0.055f,
                    center = Offset(w * 0.22f, h * 0.42f + yOff * 0.6f)
                )
            }
            // Right arm down
            drawRoundRect(
                color = hoodie,
                topLeft = Offset(w * 0.67f, h * 0.57f + yOff * 0.6f),
                size = Size(w * 0.11f, h * 0.17f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawCircle(
                color = skin,
                radius = w * 0.048f,
                center = Offset(w * 0.72f, h * 0.75f + yOff * 0.6f)
            )
        } else {
            // Relaxed / coding arms forward
            drawRoundRect(
                color = hoodie,
                topLeft = Offset(w * 0.22f, h * 0.57f + yOff * 0.6f),
                size = Size(w * 0.12f, h * 0.16f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = hoodie,
                topLeft = Offset(w * 0.66f, h * 0.57f + yOff * 0.6f),
                size = Size(w * 0.12f, h * 0.16f),
                cornerRadius = CornerRadius(10f, 10f)
            )
        }

        // Chibi head
        val headCenter = Offset(w * 0.50f, h * 0.34f + yOff)
        val headRadius = w * 0.23f

        // Back hair tufts
        drawCircle(color = hairShade, radius = headRadius * 1.15f, center = Offset(headCenter.x, headCenter.y - h * 0.02f))
        drawCircle(color = hairBase, radius = headRadius * 1.07f, center = Offset(headCenter.x - w * 0.02f, headCenter.y - h * 0.03f))

        // Face oval
        drawOval(
            color = skin,
            topLeft = Offset(headCenter.x - headRadius * 0.94f, headCenter.y - headRadius * 0.80f),
            size = Size(headRadius * 1.88f, headRadius * 1.72f)
        )
        drawOval(
            color = outline,
            topLeft = Offset(headCenter.x - headRadius * 0.94f, headCenter.y - headRadius * 0.80f),
            size = Size(headRadius * 1.88f, headRadius * 1.72f),
            style = Stroke(width = w * 0.018f)
        )

        // Cheek blush
        drawOval(
            color = blush.copy(alpha = 0.55f),
            topLeft = Offset(headCenter.x - w * 0.16f, headCenter.y + h * 0.045f),
            size = Size(w * 0.09f, h * 0.045f)
        )
        drawOval(
            color = blush.copy(alpha = 0.55f),
            topLeft = Offset(headCenter.x + w * 0.07f, headCenter.y + h * 0.045f),
            size = Size(w * 0.09f, h * 0.045f)
        )

        // Eyes
        val leftEye = Offset(headCenter.x - w * 0.085f, headCenter.y + h * 0.015f)
        val rightEye = Offset(headCenter.x + w * 0.085f, headCenter.y + h * 0.015f)
        when {
            state == MascotState.CELEBRATING -> {
                val eyeStroke = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
                drawArc(outline, 195f, 150f, false, Offset(leftEye.x - w * 0.045f, leftEye.y - h * 0.02f), Size(w * 0.09f, h * 0.06f), style = eyeStroke)
                drawArc(outline, 195f, 150f, false, Offset(rightEye.x - w * 0.045f, rightEye.y - h * 0.02f), Size(w * 0.09f, h * 0.06f), style = eyeStroke)
            }
            blinking -> {
                drawLine(outline, Offset(leftEye.x - w * 0.04f, leftEye.y), Offset(leftEye.x + w * 0.04f, leftEye.y), w * 0.025f, StrokeCap.Round)
                drawLine(outline, Offset(rightEye.x - w * 0.04f, rightEye.y), Offset(rightEye.x + w * 0.04f, rightEye.y), w * 0.025f, StrokeCap.Round)
            }
            else -> {
                listOf(leftEye, rightEye).forEach { eye ->
                    drawCircle(color = outline, radius = w * 0.042f, center = eye)
                    drawCircle(color = Color.White, radius = w * 0.016f, center = Offset(eye.x - w * 0.012f, eye.y - h * 0.012f))
                }
            }
        }

        // Mouth
        if (state == MascotState.THINKING) {
            drawLine(
                color = outline,
                start = Offset(headCenter.x - w * 0.03f, headCenter.y + h * 0.085f),
                end = Offset(headCenter.x + w * 0.03f, headCenter.y + h * 0.085f),
                strokeWidth = w * 0.022f,
                cap = StrokeCap.Round
            )
        } else {
            drawArc(
                color = Color(0xFFD94A5A),
                startAngle = 10f,
                sweepAngle = 160f,
                useCenter = true,
                topLeft = Offset(headCenter.x - w * 0.045f, headCenter.y + h * 0.06f),
                size = Size(w * 0.09f, h * 0.06f)
            )
        }

        // Front spiky chibi hair bangs
        val bangs = Path().apply {
            moveTo(headCenter.x - headRadius * 1.04f, headCenter.y - h * 0.03f)
            quadraticTo(headCenter.x - headRadius * 0.7f, headCenter.y - headRadius * 1.15f, headCenter.x, headCenter.y - headRadius * 1.08f)
            quadraticTo(headCenter.x + headRadius * 0.8f, headCenter.y - headRadius * 1.12f, headCenter.x + headRadius * 1.06f, headCenter.y - h * 0.02f)
            lineTo(headCenter.x + headRadius * 0.65f, headCenter.y - h * 0.08f)
            lineTo(headCenter.x + headRadius * 0.42f, headCenter.y - h * 0.01f)
            lineTo(headCenter.x + headRadius * 0.14f, headCenter.y - h * 0.09f)
            lineTo(headCenter.x - headRadius * 0.12f, headCenter.y - h * 0.005f)
            lineTo(headCenter.x - headRadius * 0.45f, headCenter.y - h * 0.09f)
            lineTo(headCenter.x - headRadius * 0.72f, headCenter.y - h * 0.01f)
            close()
        }
        drawPath(bangs, color = hairBase)
        drawPath(bangs, color = outline, style = Stroke(width = w * 0.016f, join = StrokeJoin.Round))

        // Coding laptop overlay
        if (state == MascotState.CODING) {
            val lidTop = Offset(w * 0.31f, h * 0.56f + yOff * 0.4f)
            val lidSize = Size(w * 0.38f, h * 0.24f)
            drawRoundRect(
                color = Color(0xFF1F2129),
                topLeft = lidTop,
                size = lidSize,
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = crimson,
                topLeft = lidTop,
                size = lidSize,
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = w * 0.016f)
            )
            // White </> on laptop back
            val lc = Offset(w * 0.50f, h * 0.68f + yOff * 0.4f)
            val s = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(Path().apply {
                moveTo(lc.x - w * 0.04f, lc.y - h * 0.03f)
                lineTo(lc.x - w * 0.07f, lc.y)
                lineTo(lc.x - w * 0.04f, lc.y + h * 0.03f)
            }, Color.White, style = s)
            drawPath(Path().apply {
                moveTo(lc.x + w * 0.04f, lc.y - h * 0.03f)
                lineTo(lc.x + w * 0.07f, lc.y)
                lineTo(lc.x + w * 0.04f, lc.y + h * 0.03f)
            }, Color.White, style = s)
        }

        // State floating badges (? for THINKING, sparkles for CELEBRATING)
        if (state == MascotState.THINKING) {
            val qCenter = Offset(w * 0.50f, h * 0.09f)
            val qStroke = Stroke(width = w * 0.042f * pulse.coerceAtMost(1.08f), cap = StrokeCap.Round)
            drawArc(
                color = crimson,
                startAngle = 190f,
                sweepAngle = 225f,
                useCenter = false,
                topLeft = Offset(qCenter.x - w * 0.055f, qCenter.y - h * 0.05f),
                size = Size(w * 0.11f, h * 0.09f),
                style = qStroke
            )
            drawCircle(color = crimson, radius = w * 0.024f, center = Offset(qCenter.x, qCenter.y + h * 0.07f))
        } else if (state == MascotState.CELEBRATING) {
            val starGold = Color(0xFFF59E0B)
            listOf(
                Offset(w * 0.17f, h * 0.24f),
                Offset(w * 0.83f, h * 0.20f),
                Offset(w * 0.78f, h * 0.42f)
            ).forEach { sp ->
                val r = w * 0.042f * pulse
                drawLine(starGold, Offset(sp.x - r, sp.y), Offset(sp.x + r, sp.y), w * 0.022f, StrokeCap.Round)
                drawLine(starGold, Offset(sp.x, sp.y - r), Offset(sp.x, sp.y + r), w * 0.022f, StrokeCap.Round)
            }
        }
    }
}
