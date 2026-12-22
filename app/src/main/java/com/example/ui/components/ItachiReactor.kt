package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantState
import com.example.ui.theme.LocalHudPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ItachiReactor(
    state: AssistantState,
    amplitude: Float,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalHudPalette.current
    val reactorDesc = stringResource(R.string.cd_itachi_reactor)

    val targetCoreColor = when (state) {
        AssistantState.IDLE -> palette.primaryGlow
        AssistantState.LISTENING -> palette.secondaryGlow
        AssistantState.THINKING -> palette.warning
        AssistantState.SPEAKING -> palette.primaryGlow
        AssistantState.ERROR -> palette.error
    }
    val coreColor by animateColorAsState(
        targetValue = targetCoreColor,
        animationSpec = tween(durationMillis = 360),
        label = "reactorCoreColor"
    )

    val speedMultiplier = when (state) {
        AssistantState.IDLE -> 1f
        AssistantState.LISTENING -> 2.1f
        AssistantState.THINKING -> 4.2f
        AssistantState.SPEAKING -> 2.6f
        AssistantState.ERROR -> 3.0f
    }

    val infinite = rememberInfiniteTransition(label = "itachiReactor")
    val slowAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (18000 / speedMultiplier).toInt().coerceAtLeast(3200), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slowAngle"
    )
    val counterAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (11000 / speedMultiplier).toInt().coerceAtLeast(2200), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counterAngle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = when (state) {
                AssistantState.SPEAKING -> 550
                AssistantState.THINKING -> 750
                AssistantState.ERROR -> 380
                AssistantState.LISTENING -> 680
                AssistantState.IDLE -> 2400
            }, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rippleProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rippleProgress"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = false),
            role = Role.Button,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("itachi_reactor")
            .semantics { contentDescription = reactorDesc }
            .then(clickableMod)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val center = Offset(cx, cy)
            val maxR = size.minDimension / 2f * 0.94f
            val ampBoost = if (state == AssistantState.LISTENING) amplitude * 0.14f else 0f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.28f + pulse * 0.16f + ampBoost),
                        coreColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * (1.02f + ampBoost * 0.5f)
                ),
                radius = maxR * (1.02f + ampBoost * 0.5f),
                center = center
            )

            // Crosshair axis hairlines + dots
            val axisAlpha = 0.35f + pulse * 0.2f
            drawLine(
                coreColor.copy(alpha = axisAlpha),
                Offset(cx - maxR * 1.05f, cy),
                Offset(cx - maxR * 0.88f, cy),
                strokeWidth = 1.4.dp.toPx()
            )
            drawLine(
                coreColor.copy(alpha = axisAlpha),
                Offset(cx + maxR * 0.88f, cy),
                Offset(cx + maxR * 1.05f, cy),
                strokeWidth = 1.4.dp.toPx()
            )
            drawLine(
                coreColor.copy(alpha = axisAlpha),
                Offset(cx, cy - maxR * 1.05f),
                Offset(cx, cy - maxR * 0.88f),
                strokeWidth = 1.4.dp.toPx()
            )
            drawLine(
                coreColor.copy(alpha = axisAlpha),
                Offset(cx, cy + maxR * 0.88f),
                Offset(cx, cy + maxR * 1.05f),
                strokeWidth = 1.4.dp.toPx()
            )

            // Outermost state ripple (LISTENING / SPEAKING / ERROR)
            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING || state == AssistantState.ERROR) {
                val rRipple = maxR * (0.58f + rippleProgress * 0.42f)
                drawCircle(
                    color = coreColor.copy(alpha = (1f - rippleProgress) * 0.65f),
                    radius = rRipple,
                    center = center,
                    style = Stroke(width = (2.5f - rippleProgress * 1.5f).dp.toPx())
                )
            }

            // Ring 1: Outer tick ring (rotates slowly clockwise)
            val tickRadius = maxR * 0.90f
            drawCircle(
                color = coreColor.copy(alpha = 0.42f),
                radius = tickRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            rotate(degrees = slowAngle * 0.35f, pivot = center) {
                val tickCount = 72
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360f / tickCount)) * (PI / 180.0)
                    val isMajor = i % 6 == 0
                    val innerR = tickRadius - if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                    val outerR = tickRadius
                    val start = Offset(cx + cos(angleRad).toFloat() * innerR, cy + sin(angleRad).toFloat() * innerR)
                    val end = Offset(cx + cos(angleRad).toFloat() * outerR, cy + sin(angleRad).toFloat() * outerR)
                    drawLine(
                        color = coreColor.copy(alpha = if (isMajor) 0.95f else 0.45f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            // Ring 1.5: Sweeping holographic radar scan cone (active in THINKING/LISTENING)
            val scanAlpha = when (state) {
                AssistantState.THINKING -> 0.24f
                AssistantState.LISTENING -> 0.16f
                AssistantState.ERROR -> 0.18f
                else -> 0.08f
            }
            rotate(degrees = slowAngle * 1.15f, pivot = center) {
                val scanR = maxR * 0.87f
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.12f to coreColor.copy(alpha = scanAlpha),
                        0.18f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 68f,
                    useCenter = true,
                    topLeft = Offset(cx - scanR, cy - scanR),
                    size = Size(scanR * 2f, scanR * 2f)
                )
            }

            // Ring 2: Counter-rotating heavy holographic arc segments
            val arcR2 = maxR * 0.74f
            rotate(degrees = counterAngle, pivot = center) {
                val topLeft = Offset(cx - arcR2, cy - arcR2)
                val arcSize = Size(arcR2 * 2f, arcR2 * 2f)
                val segSpecs = listOf(0f to 58f, 92f to 44f, 165f to 75f, 268f to 52f)
                segSpecs.forEachIndexed { idx, (startDeg, sweepDeg) ->
                    drawArc(
                        color = if (idx % 2 == 0) coreColor.copy(alpha = 0.88f) else palette.secondaryGlow.copy(alpha = 0.45f),
                        startAngle = startDeg,
                        sweepAngle = if (state == AssistantState.ERROR && idx == 1) 18f else sweepDeg,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = if (idx == 0) 4.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }
            }

            // Ring 3: Fast dual technical arcs (amplified in THINKING)
            val arcR3 = maxR * 0.59f
            rotate(degrees = slowAngle * 1.4f, pivot = center) {
                val topLeft = Offset(cx - arcR3, cy - arcR3)
                val arcSize = Size(arcR3 * 2f, arcR3 * 2f)
                drawArc(
                    color = coreColor.copy(alpha = 0.92f),
                    startAngle = 15f,
                    sweepAngle = 105f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = palette.secondaryGlow.copy(alpha = 0.8f),
                    startAngle = 195f,
                    sweepAngle = 92f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Orbiting neon energy particles
            val particleCount = if (state == AssistantState.THINKING) 12 else 8
            for (i in 0 until particleCount) {
                val pAngle = (slowAngle * (1.1f + (i % 3) * 0.35f) + i * (360f / particleCount)) * (PI / 180.0)
                val pRadius = maxR * (0.64f + (i % 3) * 0.10f)
                val px = cx + cos(pAngle).toFloat() * pRadius
                val py = cy + sin(pAngle).toFloat() * pRadius
                drawCircle(
                    color = coreColor.copy(alpha = 0.95f),
                    radius = (2.2f + (i % 2) * 1.2f).dp.toPx(),
                    center = Offset(px, py)
                )
                drawCircle(
                    color = coreColor.copy(alpha = 0.28f),
                    radius = 6.dp.toPx(),
                    center = Offset(px, py)
                )
            }

            // Ring 4: Iris inner turbine spokes + radial audio equalizer bars
            val innerR = maxR * (0.42f + pulse * 0.03f + ampBoost * 0.3f)
            val eqCount = 36
            for (i in 0 until eqCount) {
                val angleRad = (i * (360f / eqCount) + slowAngle * 0.15f) * (PI / 180.0)
                val harmonic = (0.5f + 0.5f * sin(angleRad * 3.0 + rippleProgress * 2.0 * PI)).toFloat()
                val barLen = when (state) {
                    AssistantState.LISTENING -> (4.dp.toPx() + (amplitude * 18.dp.toPx()) * harmonic)
                    AssistantState.SPEAKING -> (5.dp.toPx() + 14.dp.toPx() * harmonic * (0.6f + pulse * 0.4f))
                    AssistantState.THINKING -> (4.dp.toPx() + 10.dp.toPx() * harmonic)
                    AssistantState.ERROR -> if (i % 2 == 0) 11.dp.toPx() else 3.dp.toPx()
                    AssistantState.IDLE -> (2.5.dp.toPx() + 4.dp.toPx() * harmonic * pulse)
                }
                val startR = innerR + 3.dp.toPx()
                val endR = startR + barLen
                drawLine(
                    color = coreColor.copy(alpha = 0.45f + 0.45f * harmonic),
                    start = Offset(cx + cos(angleRad).toFloat() * startR, cy + sin(angleRad).toFloat() * startR),
                    end = Offset(cx + cos(angleRad).toFloat() * endR, cy + sin(angleRad).toFloat() * endR),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(
                color = palette.backgroundDeep,
                radius = innerR,
                center = center
            )
            drawCircle(
                color = coreColor.copy(alpha = 0.72f),
                radius = innerR,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            rotate(degrees = counterAngle * 0.8f, pivot = center) {
                val spokes = 24
                for (i in 0 until spokes) {
                    val a = (i * (360f / spokes)) * (PI / 180.0)
                    val sR = innerR * 0.56f
                    val eR = innerR * 0.94f
                    drawLine(
                        color = coreColor.copy(alpha = if (i % 3 == 0) 0.75f else 0.25f),
                        start = Offset(cx + cos(a).toFloat() * sR, cy + sin(a).toFloat() * sR),
                        end = Offset(cx + cos(a).toFloat() * eR, cy + sin(a).toFloat() * eR),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            // Central glowing iris / core lens
            val pupilR = maxR * (0.20f + pulse * 0.035f + ampBoost * 0.25f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        coreColor.copy(alpha = 0.9f),
                        coreColor.copy(alpha = 0.18f)
                    ),
                    center = center,
                    radius = pupilR * 1.45f
                ),
                radius = pupilR * 1.45f,
                center = center
            )
            drawCircle(
                color = palette.background,
                radius = pupilR * 0.52f,
                center = center
            )
            drawCircle(
                color = coreColor,
                radius = pupilR * 0.52f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            // Specular highlight reflection matching the cockpit lens look
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = pupilR * 0.17f,
                center = Offset(cx - pupilR * 0.19f, cy - pupilR * 0.19f)
            )
        }
    }
}
