package com.kobrix.code.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.ui.theme.LocalKobrixPalette
import kotlinx.coroutines.delay

@Composable
fun KobrixEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    withRing: Boolean = false,
    ringSweepProgress: Float? = null
) {
    val p = LocalKobrixPalette.current
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        if (withRing) {
            drawCircle(
                color = if (p.isDark) p.cardElevated else Color.White,
                radius = w * 0.48f
            )
            if (ringSweepProgress != null) {
                drawArc(
                    color = p.crimsonPrimary,
                    startAngle = -90f,
                    sweepAngle = 360f * ringSweepProgress,
                    useCenter = false,
                    topLeft = Offset(w * 0.04f, h * 0.04f),
                    size = Size(w * 0.92f, h * 0.92f),
                    style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
                )
            } else {
                drawCircle(
                    color = p.crimsonPrimary,
                    radius = w * 0.46f,
                    style = Stroke(width = w * 0.032f)
                )
            }
        }

        val scale = if (withRing) 0.50f else 0.78f
        val emblemW = w * scale
        val emblemH = h * scale
        val left = cx - emblemW / 2f
        val top = cy - emblemH / 2f

        val inkColor = if (p.isDark) Color(0xFFF4F4F6) else Color(0xFF151518)
        val strokeMain = Stroke(width = emblemW * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val strokeAccent = Stroke(width = emblemW * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Sharp coding emblem: < / >
        val leftAngle = Path().apply {
            moveTo(left + emblemW * 0.30f, top + emblemH * 0.24f)
            lineTo(left + emblemW * 0.08f, cy)
            lineTo(left + emblemW * 0.30f, top + emblemH * 0.76f)
        }
        drawPath(path = leftAngle, color = inkColor, style = strokeMain)

        val rightAngle = Path().apply {
            moveTo(left + emblemW * 0.70f, top + emblemH * 0.24f)
            lineTo(left + emblemW * 0.92f, cy)
            lineTo(left + emblemW * 0.70f, top + emblemH * 0.76f)
        }
        drawPath(path = rightAngle, color = inkColor, style = strokeMain)

        // Crimson diagonal slash
        drawLine(
            color = p.crimsonBright,
            start = Offset(cx + emblemW * 0.10f, top + emblemH * 0.16f),
            end = Offset(cx - emblemW * 0.10f, top + emblemH * 0.84f),
            strokeWidth = strokeAccent.width,
            cap = StrokeCap.Round
        )

        // Signature crimson cursor dot
        drawCircle(
            color = p.crimsonPrimary,
            radius = emblemW * 0.065f,
            center = Offset(cx + emblemW * 0.14f, top + emblemH * 0.82f)
        )
    }
}

@Composable
fun KobrixSpinningLogo(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "kobrix_spin")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "kobrix_angle"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle },
        contentAlignment = Alignment.Center
    ) {
        KobrixEmblem(size = size, withRing = true, ringSweepProgress = 0.72f)
    }
}

@Composable
fun KobrixSplashScreen(onFinished: () -> Unit) {
    val p = LocalKobrixPalette.current
    var revealLogo by remember { mutableStateOf(false) }
    var revealText by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(220)
        revealLogo = true
        delay(320)
        revealText = true
        delay(860)
        onFinished()
    }

    val ringProgress by animateFloatAsState(
        targetValue = if (revealLogo) 1f else 0.25f,
        animationSpec = tween(550),
        label = "ring"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (revealLogo) 1f else 0.84f,
        animationSpec = tween(420),
        label = "scale"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (revealText) 1f else 0f,
        animationSpec = tween(380),
        label = "alpha"
    )

    val inf = rememberInfiniteTransition(label = "dots")
    val dotPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "dotPhase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to p.auraTopStart,
                    0.35f to p.auraTopMid,
                    0.65f to p.bgCanvas,
                    1.0f to p.bgCanvas
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                modifier = Modifier
                    .size(216.dp)
                    .scale(logoScale),
                shape = CircleShape,
                color = if (p.isDark) p.cardBg else Color.White,
                shadowElevation = 14.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = p.crimsonPrimary,
                            startAngle = -90f,
                            sweepAngle = 360f * ringProgress,
                            useCenter = false,
                            topLeft = Offset(14f, 14f),
                            size = Size(size.width - 28f, size.height - 28f),
                            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        KobrixEmblem(size = 86.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "KOBRIX",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp,
                            color = p.textPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                Modifier
                                    .width(18.dp)
                                    .height(1.5.dp)
                                    .background(p.crimsonPrimary)
                            )
                            Text(
                                text = "C O D E",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 4.sp,
                                color = p.crimsonPrimary
                            )
                            Box(
                                Modifier
                                    .width(18.dp)
                                    .height(1.5.dp)
                                    .background(p.crimsonPrimary)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(34.dp))

            Text(
                text = "AI coding agent, right on your phone",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = p.textSecondary,
                modifier = Modifier.alpha(textAlpha)
            )

            Spacer(Modifier.height(22.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.alpha(textAlpha)
            ) {
                repeat(3) { idx ->
                    val active = kotlin.math.abs(dotPhase - idx) < 0.7f
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (active) p.crimsonPrimary else p.crimsonSoft,
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}
