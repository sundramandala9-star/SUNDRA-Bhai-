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
import androidx.compose.ui.graphics.Path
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
        AssistantState.THINKING -> palette.primaryGlow
        AssistantState.SPEAKING -> palette.secondaryGlow
        AssistantState.ERROR -> palette.error
    }
    val coreColor by animateColorAsState(
        targetValue = targetCoreColor,
        animationSpec = tween(durationMillis = 360),
        label = "reactorCoreColor"
    )
    val accentColor by animateColorAsState(
        targetValue = if (state == AssistantState.ERROR) palette.error else palette.secondaryGlow,
        animationSpec = tween(durationMillis = 360),
        label = "reactorAccentColor"
    )

    val speedMultiplier = when (state) {
        AssistantState.IDLE -> 1f
        AssistantState.LISTENING -> 2.0f
        AssistantState.THINKING -> 3.6f
        AssistantState.SPEAKING -> 2.5f
        AssistantState.ERROR -> 3.2f
    }

    val infinite = rememberInfiniteTransition(label = "itachiReactor")
    val slowAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (20000 / speedMultiplier).toInt().coerceAtLeast(3600), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slowAngle"
    )
    val counterAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (13000 / speedMultiplier).toInt().coerceAtLeast(2400), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counterAngle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.SPEAKING -> 520
                    AssistantState.THINKING -> 760
                    AssistantState.ERROR -> 360
                    AssistantState.LISTENING -> 640
                    AssistantState.IDLE -> 2600
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rippleProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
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

            // Ambient incandescent radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.34f + pulse * 0.14f + ampBoost),
                        coreColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * (1.06f + ampBoost * 0.45f)
                ),
                radius = maxR * (1.06f + ampBoost * 0.45f),
                center = center
            )

            // Subtle curved horizon line & glowing cardinal axis dots matching cockpit reference
            val axisAlpha = 0.38f + pulse * 0.22f
            val horizonPath = Path().apply {
                moveTo(cx - maxR * 1.12f, cy + maxR * 0.04f)
                quadraticBezierTo(cx, cy - maxR * 0.09f, cx + maxR * 1.12f, cy + maxR * 0.04f)
            }
            drawPath(
                path = horizonPath,
                color = coreColor.copy(alpha = 0.22f),
                style = Stroke(width = 1.dp.toPx())
            )
            drawLine(
                coreColor.copy(alpha = axisAlpha),
                Offset(cx - maxR * 1.07f, cy),
                Offset(cx - maxR * 0.91f, cy),
                strokeWidth = 1.4.dp.toPx()
            )
            drawLine(
                coreColor.copy(alpha = axisAlpha),
                Offset(cx + maxR * 0.91f, cy),
                Offset(cx + maxR * 1.07f, cy),
                strokeWidth = 1.4.dp.toPx()
            )
            drawCircle(accentColor, radius = 2.6.dp.toPx(), center = Offset(cx - maxR * 1.09f, cy))
            drawCircle(accentColor, radius = 2.6.dp.toPx(), center = Offset(cx + maxR * 1.09f, cy))
            drawCircle(accentColor.copy(alpha = 0.7f), radius = 2.2.dp.toPx(), center = Offset(cx, cy + maxR * 1.07f))

            // Outermost expanding state wave (LISTENING / SPEAKING / ERROR)
            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING || state == AssistantState.ERROR) {
                val rRipple = maxR * (0.56f + rippleProgress * 0.42f)
                drawCircle(
                    color = coreColor.copy(alpha = (1f - rippleProgress) * 0.65f),
                    radius = rRipple,
                    center = center,
                    style = Stroke(width = (2.6f - rippleProgress * 1.6f).dp.toPx())
                )
            }

            // Ring 1: Outer fine graduated compass tick ring
            val tickRadius = maxR * 0.92f
            drawCircle(
                color = coreColor.copy(alpha = 0.48f),
                radius = tickRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = coreColor.copy(alpha = 0.25f),
                radius = maxR * 0.86f,
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )
            rotate(degrees = slowAngle * 0.12f, pivot = center) {
                val tickCount = 96
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360f / tickCount)) * (PI / 180.0)
                    val isCardinal = i == 0 || i == 24 || i == 48 || i == 72 || i == 16 || i == 64
                    val isMajor = i % 8 == 0
                    val len = when {
                        isCardinal -> 12.dp.toPx()
                        isMajor -> 8.dp.toPx()
                        else -> 4.dp.toPx()
                    }
                    val outerR = tickRadius + if (isCardinal) 2.dp.toPx() else 0f
                    val innerR = outerR - len
                    drawLine(
                        color = if (isCardinal) accentColor else coreColor.copy(alpha = if (isMajor) 0.88f else 0.45f),
                        start = Offset(cx + cos(angleRad).toFloat() * innerR, cy + sin(angleRad).toFloat() * innerR),
                        end = Offset(cx + cos(angleRad).toFloat() * outerR, cy + sin(angleRad).toFloat() * outerR),
                        strokeWidth = if (isCardinal) 2.8.dp.toPx() else if (isMajor) 1.6.dp.toPx() else 0.9.dp.toPx()
                    )
                }
            }

            // Ring 2: Tilted 3D-illusion glowing elliptical orbital energy ribbons
            val orbitConfigs = listOf(
                Triple(28f + slowAngle * 0.5f, 0.83f, 0.56f),
                Triple(-34f + counterAngle * 0.7f, 0.80f, 0.50f),
                Triple(76f + slowAngle * 0.85f, 0.74f, 0.62f)
            )
            orbitConfigs.forEachIndexed { idx, (rotDeg, rxFactor, ryFactor) ->
                val rx = maxR * rxFactor
                val ry = maxR * ryFactor
                rotate(degrees = rotDeg, pivot = center) {
                    // Soft glow stroke
                    drawOval(
                        color = coreColor.copy(alpha = 0.22f + (if (idx == 0) pulse * 0.14f else 0.05f)),
                        topLeft = Offset(cx - rx, cy - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 4.5.dp.toPx())
                    )
                    // Sharp incandescent wire
                    drawOval(
                        color = accentColor.copy(alpha = 0.78f),
                        topLeft = Offset(cx - rx, cy - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    // Orbiting spark dot riding each ellipse
                    val sparkAngle = ((slowAngle * (1.2f + idx * 0.35f) + idx * 120f) * PI / 180.0)
                    val sx = cx + cos(sparkAngle).toFloat() * rx
                    val sy = cy + sin(sparkAngle).toFloat() * ry
                    drawCircle(color = coreColor.copy(alpha = 0.38f), radius = 7.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(color = Color.White.copy(alpha = 0.95f), radius = 2.4.dp.toPx(), center = Offset(sx, sy))
                }
            }

            // Ring 3: Thick incandescent glowing arc segments (outer + middle)
            val arcR2 = maxR * 0.75f
            rotate(degrees = counterAngle * 0.9f, pivot = center) {
                val topLeft = Offset(cx - arcR2, cy - arcR2)
                val arcSize = Size(arcR2 * 2f, arcR2 * 2f)
                val segSpecs = listOf(10f to 62f, 118f to 48f, 195f to 84f, 305f to 42f)
                segSpecs.forEachIndexed { idx, (startDeg, sweepDeg) ->
                    val actualSweep = if (state == AssistantState.ERROR && idx == 1) 18f else sweepDeg
                    drawArc(
                        color = coreColor.copy(alpha = 0.25f),
                        startAngle = startDeg,
                        sweepAngle = actualSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = if (idx % 2 == 0) accentColor.copy(alpha = 0.95f) else coreColor.copy(alpha = 0.85f),
                        startAngle = startDeg,
                        sweepAngle = actualSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            val arcR3 = maxR * 0.62f
            rotate(degrees = slowAngle * 1.2f, pivot = center) {
                val topLeft = Offset(cx - arcR3, cy - arcR3)
                val arcSize = Size(arcR3 * 2f, arcR3 * 2f)
                drawArc(
                    color = coreColor.copy(alpha = 0.28f),
                    startAngle = 25f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor.copy(alpha = 0.95f),
                    startAngle = 25f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = coreColor.copy(alpha = 0.9f),
                    startAngle = 205f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Ring 4: Dark mechanical aperture collar with fine white-gold micro-ticks
            val collarR = maxR * (0.45f + pulse * 0.02f + ampBoost * 0.25f)
            drawCircle(color = palette.backgroundDeep, radius = collarR * 1.07f, center = center)
            drawCircle(
                color = accentColor.copy(alpha = 0.8f),
                radius = collarR * 1.07f,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )
            rotate(degrees = counterAngle * 0.55f, pivot = center) {
                val microTicks = 48
                for (i in 0 until microTicks) {
                    val a = (i * (360f / microTicks)) * (PI / 180.0)
                    val sR = collarR * 0.91f
                    val eR = collarR * 1.03f
                    drawLine(
                        color = if (i % 4 == 0) accentColor else coreColor.copy(alpha = 0.55f),
                        start = Offset(cx + cos(a).toFloat() * sR, cy + sin(a).toFloat() * sR),
                        end = Offset(cx + cos(a).toFloat() * eR, cy + sin(a).toFloat() * eR),
                        strokeWidth = if (i % 4 == 0) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            // Audio-reactive radial equalizer ring outside collar during active voice states
            if (state != AssistantState.IDLE) {
                val eqCount = 32
                for (i in 0 until eqCount) {
                    val a = (i * (360f / eqCount) + slowAngle * 0.25f) * (PI / 180.0)
                    val h = (0.5f + 0.5f * sin(a * 4.0 + rippleProgress * 2.0 * PI)).toFloat()
                    val len = when (state) {
                        AssistantState.LISTENING -> 4.dp.toPx() + amplitude * 14.dp.toPx() * h
                        AssistantState.SPEAKING -> 5.dp.toPx() + 12.dp.toPx() * h * (0.6f + pulse * 0.4f)
                        AssistantState.THINKING -> 4.dp.toPx() + 9.dp.toPx() * h
                        AssistantState.ERROR -> if (i % 2 == 0) 10.dp.toPx() else 3.dp.toPx()
                        AssistantState.IDLE -> 0f
                    }
                    val sr = collarR * 1.11f
                    val er = sr + len
                    drawLine(
                        color = accentColor.copy(alpha = 0.5f + 0.45f * h),
                        start = Offset(cx + cos(a).toFloat() * sr, cy + sin(a).toFloat() * sr),
                        end = Offset(cx + cos(a).toFloat() * er, cy + sin(a).toFloat() * er),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Inner glowing golden mandala / filigree star iris core
            val irisR = collarR * 0.84f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        accentColor.copy(alpha = 0.95f),
                        coreColor.copy(alpha = 0.85f),
                        palette.dimGlow.copy(alpha = 0.9f)
                    ),
                    center = center,
                    radius = irisR
                ),
                radius = irisR,
                center = center
            )
            // Rotating 12-point geometric mandala lattice
            rotate(degrees = slowAngle * 0.35f, pivot = center) {
                val points = 12
                val outerVerts = List(points) { i ->
                    val a = (i * (360f / points)) * (PI / 180.0)
                    Offset(cx + cos(a).toFloat() * (irisR * 0.94f), cy + sin(a).toFloat() * (irisR * 0.94f))
                }
                val midVerts = List(points) { i ->
                    val a = ((i + 0.5f) * (360f / points)) * (PI / 180.0)
                    Offset(cx + cos(a).toFloat() * (irisR * 0.58f), cy + sin(a).toFloat() * (irisR * 0.58f))
                }
                for (i in 0 until points) {
                    val o1 = outerVerts[i]
                    val oNext = outerVerts[(i + 1) % points]
                    val oSkip = outerVerts[(i + 3) % points]
                    val m1 = midVerts[i]
                    drawLine(palette.backgroundDeep.copy(alpha = 0.68f), o1, oNext, strokeWidth = 1.4.dp.toPx())
                    drawLine(palette.backgroundDeep.copy(alpha = 0.45f), o1, oSkip, strokeWidth = 1.1.dp.toPx())
                    drawLine(palette.backgroundDeep.copy(alpha = 0.72f), o1, m1, strokeWidth = 1.4.dp.toPx())
                    drawLine(palette.backgroundDeep.copy(alpha = 0.72f), oNext, m1, strokeWidth = 1.4.dp.toPx())
                    drawLine(accentColor.copy(alpha = 0.65f), center, m1, strokeWidth = 1.2.dp.toPx())
                }
            }
            // Inner iris dark aperture rim + bright core
            val coreR = irisR * (0.28f + pulse * 0.04f)
            drawCircle(color = palette.dimGlow, radius = coreR * 1.15f, center = center, style = Stroke(2.dp.toPx()))
            drawCircle(color = accentColor, radius = coreR * 0.75f, center = center)
            drawCircle(color = Color.White.copy(alpha = 0.95f), radius = coreR * 0.42f, center = center)

            // Crisp specular upper-left cockpit lens reflection matching reference screenshot
            rotate(degrees = -34f, pivot = Offset(cx - irisR * 0.28f, cy - irisR * 0.48f)) {
                drawOval(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(cx - irisR * 0.58f, cy - irisR * 0.64f),
                    size = Size(irisR * 0.60f, irisR * 0.29f)
                )
            }
        }
    }
}
