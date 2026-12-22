package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AssistantState
import com.example.data.StorageBucket
import com.example.ui.theme.LocalHudPalette
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun HudBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalHudPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        palette.backgroundDeep.copy(alpha = 0.98f),
                        palette.background
                    ),
                    radius = 1200f
                )
            )
            .drawBehind {
                // Subtle cockpit grid lines
                val step = 48.dp.toPx()
                val gridColor = palette.primaryGlow.copy(alpha = 0.025f)
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
                // Outer chamfered cockpit frame matching reference bezel
                val inset = 5.dp.toPx()
                val cut = 22.dp.toPx()
                val framePath = Path().apply {
                    moveTo(inset + cut, inset)
                    lineTo(size.width - inset - cut, inset)
                    lineTo(size.width - inset, inset + cut)
                    lineTo(size.width - inset, size.height - inset - cut)
                    lineTo(size.width - inset - cut, size.height - inset)
                    lineTo(inset + cut, size.height - inset)
                    lineTo(inset, size.height - inset - cut)
                    lineTo(inset, inset + cut)
                    close()
                }
                drawPath(framePath, palette.border.copy(alpha = 0.65f), style = Stroke(1.6.dp.toPx()))

                // Bright white-gold accent bars on left/right midpoint rails
                val barLen = (size.height * 0.14f).coerceIn(48.dp.toPx(), 120.dp.toPx())
                val midY = size.height / 2f
                drawLine(
                    palette.secondaryGlow.copy(alpha = 0.9f),
                    Offset(inset, midY - barLen / 2f),
                    Offset(inset, midY + barLen / 2f),
                    strokeWidth = 2.6.dp.toPx()
                )
                drawLine(
                    palette.secondaryGlow.copy(alpha = 0.9f),
                    Offset(size.width - inset, midY - barLen / 2f),
                    Offset(size.width - inset, midY + barLen / 2f),
                    strokeWidth = 2.6.dp.toPx()
                )

                // Fine side tick ruler markings inside top/bottom corners
                val tickColor = palette.primaryGlow.copy(alpha = 0.35f)
                var ty = inset + cut + 14.dp.toPx()
                while (ty < size.height * 0.28f) {
                    drawLine(tickColor, Offset(inset + 2.dp.toPx(), ty), Offset(inset + 7.dp.toPx(), ty), 1.dp.toPx())
                    drawLine(tickColor, Offset(size.width - inset - 7.dp.toPx(), ty), Offset(size.width - inset - 2.dp.toPx(), ty), 1.dp.toPx())
                    ty += 6.dp.toPx()
                }
            }
    ) {
        content()
    }
}

@Composable
fun HudPanel(
    modifier: Modifier = Modifier,
    title: String? = null,
    trailing: String? = null,
    trailingColor: Color? = null,
    accentColor: Color? = null,
    cutSize: Dp = 12.dp,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalHudPalette.current
    val borderGlow = accentColor ?: palette.primaryGlow
    val shape = CutCornerShape(cutSize)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.panelStrong, palette.panel)
                )
            )
            .drawBehind {
                val cut = cutSize.toPx()
                val path = Path().apply {
                    moveTo(cut, 0f)
                    lineTo(size.width - cut, 0f)
                    lineTo(size.width, cut)
                    lineTo(size.width, size.height - cut)
                    lineTo(size.width - cut, size.height)
                    lineTo(cut, size.height)
                    lineTo(0f, size.height - cut)
                    lineTo(0f, cut)
                    close()
                }
                drawPath(path, color = borderGlow.copy(alpha = 0.55f), style = Stroke(width = 1.4.dp.toPx()))
                // Bright corner accent highlight ticks
                val accentLen = 18.dp.toPx()
                drawLine(
                    borderGlow.copy(alpha = 0.95f),
                    Offset(cut, 1f),
                    Offset((cut + accentLen).coerceAtMost(size.width - cut), 1f),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    borderGlow.copy(alpha = 0.95f),
                    Offset((size.width - cut - accentLen).coerceAtLeast(cut), size.height - 1f),
                    Offset(size.width - cut, size.height - 1f),
                    strokeWidth = 2.dp.toPx()
                )
            }
            .padding(contentPadding)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (trailing != null) {
                        Text(
                            text = trailing,
                            style = MaterialTheme.typography.labelMedium,
                            color = trailingColor ?: palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    borderGlow.copy(alpha = 0.5f),
                                    borderGlow.copy(alpha = 0.08f)
                                )
                            )
                        )
                )
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun HudStatusPill(
    label: String,
    icon: ImageVector,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    Surface(
        modifier = modifier,
        shape = CutCornerShape(6.dp),
        color = palette.panelStrong
    ) {
        Row(
            modifier = Modifier
                .drawBehind {
                    val c = 6.dp.toPx()
                    val path = Path().apply {
                        moveTo(c, 0f)
                        lineTo(size.width - c, 0f)
                        lineTo(size.width, c)
                        lineTo(size.width, size.height - c)
                        lineTo(size.width - c, size.height)
                        lineTo(c, size.height)
                        lineTo(0f, size.height - c)
                        lineTo(0f, c)
                        close()
                    }
                    drawPath(path, activeColor.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
                }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun SegmentedBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    segments: Int = 20,
    activeColor: Color? = null,
    height: Dp = 8.dp
) {
    val palette = LocalHudPalette.current
    val fill = activeColor ?: palette.primaryGlow
    val clamped = fraction.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val gap = 2.5.dp.toPx()
        val segWidth = (size.width - gap * (segments - 1)) / segments
        val litCount = (clamped * segments).toInt().coerceIn(0, segments)
        for (i in 0 until segments) {
            val x = i * (segWidth + gap)
            val color = if (i < litCount) {
                fill.copy(alpha = 0.72f + 0.28f * (i.toFloat() / segments))
            } else {
                palette.dimGlow.copy(alpha = 0.22f)
            }
            drawRect(color = color, topLeft = Offset(x, 0f), size = Size(segWidth, size.height))
        }
    }
}

@Composable
fun AudioWaveformBar(
    state: AssistantState,
    amplitude: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 28
) {
    val palette = LocalHudPalette.current
    val infinite = rememberInfiniteTransition(label = "waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val barColor = when (state) {
        AssistantState.ERROR -> palette.error
        AssistantState.THINKING -> palette.warning
        AssistantState.LISTENING -> palette.secondaryGlow
        AssistantState.SPEAKING -> palette.primaryGlow
        AssistantState.IDLE -> palette.primaryGlow.copy(alpha = 0.45f)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        val centerY = size.height / 2f
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val norm = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val envelope = sin(norm * PI).toFloat()
            val wave = when (state) {
                AssistantState.LISTENING -> (0.25f + amplitude * 0.75f) *
                    (0.5f + 0.5f * sin(phase * 2.5f + i * 0.65f)) * envelope
                AssistantState.SPEAKING -> (0.4f + 0.58f * sin(phase * 3f + i * 0.7f).let { it * it }) * envelope
                AssistantState.THINKING -> (0.2f + 0.45f * sin(phase * 4f - i * 0.4f).let { (it + 1f) / 2f }) * envelope
                AssistantState.ERROR -> if (i % 2 == 0) 0.65f * envelope else 0.14f
                AssistantState.IDLE -> (0.08f + 0.09f * sin(phase + i * 0.4f)) * envelope
            }
            val barH = (wave * size.height).coerceAtLeast(3.dp.toPx())
            val x = i * (w + gap)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(w, barH)
            )
        }
    }
}

@Composable
fun CpuIsometricChart(
    history: List<List<Float>>,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        val rows = history.ifEmpty {
            listOf(List(8) { 0.35f + (it % 3) * 0.14f })
        }
        val cols = rows.firstOrNull()?.size ?: 8
        val baseColor = palette.primaryGlow
        val topColor = palette.secondaryGlow

        val paddingH = 18.dp.toPx()
        val floorY = size.height * 0.86f
        val maxBarH = size.height * 0.62f
        val colStep = (size.width - paddingH * 2f) / cols.coerceAtLeast(1)
        val depthStepX = 7.dp.toPx()
        val depthStepY = 8.dp.toPx()

        // Base grid plane
        for (r in 0..rows.size) {
            val y = floorY - r * depthStepY
            drawLine(
                color = baseColor.copy(alpha = 0.18f),
                start = Offset(paddingH + r * depthStepX, y),
                end = Offset(size.width - paddingH + r * depthStepX * 0.4f, y),
                strokeWidth = 1f
            )
        }

        // Draw back-to-front for clean 3D depth
        rows.forEachIndexed { rIdx, row ->
            val depthRatio = (rIdx + 1).toFloat() / rows.size.coerceAtLeast(1)
            val rowOffsetX = (rows.size - 1 - rIdx) * depthStepX * 0.5f
            val rowOffsetY = (rows.size - 1 - rIdx) * depthStepY
            val barW = (colStep * 0.55f).coerceAtLeast(6.dp.toPx())

            row.forEachIndexed { cIdx, load ->
                val h = (load.coerceIn(0.08f, 1f) * maxBarH)
                val x = paddingH + cIdx * colStep + rowOffsetX
                val yBottom = floorY - rowOffsetY
                val yTop = yBottom - h
                val alpha = (0.28f + 0.62f * depthRatio).coerceIn(0.2f, 0.95f)

                // Incandescent white-gold aura behind pillar
                drawRect(
                    color = baseColor.copy(alpha = alpha * 0.22f),
                    topLeft = Offset(x - 1.5.dp.toPx(), yTop - 1.5.dp.toPx()),
                    size = Size(barW + 3.dp.toPx(), h + 1.5.dp.toPx())
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = alpha.coerceAtMost(0.98f)),
                            topColor.copy(alpha = alpha),
                            baseColor.copy(alpha = alpha * 0.45f)
                        ),
                        startY = yTop,
                        endY = yBottom
                    ),
                    topLeft = Offset(x, yTop),
                    size = Size(barW, h)
                )
                drawRect(
                    color = Color.White.copy(alpha = (alpha + 0.15f).coerceAtMost(1f)),
                    topLeft = Offset(x, yTop),
                    size = Size(barW, 3.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun StoragePillarsChart(
    buckets: List<StorageBucket>,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            buckets.forEach { bucket ->
                val pillarColor = if (bucket.warning) palette.warning else palette.primaryGlow
                val fillFraction = bucket.usedPercent.coerceIn(0.08f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(100.dp)
                            .drawBehind {
                                // Outer wireframe holographic capsule
                                drawRect(
                                    color = pillarColor.copy(alpha = 0.25f),
                                    style = Stroke(width = 1.2.dp.toPx())
                                )
                                val innerH = size.height * fillFraction
                                val topY = size.height - innerH
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            pillarColor.copy(alpha = 0.95f),
                                            pillarColor.copy(alpha = 0.3f)
                                        ),
                                        startY = topY,
                                        endY = size.height
                                    ),
                                    topLeft = Offset(3.dp.toPx(), topY),
                                    size = Size(size.width - 6.dp.toPx(), innerH)
                                )
                                // Horizontal holographic scanlines
                                var sy = size.height - 8.dp.toPx()
                                while (sy > topY) {
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.22f),
                                        start = Offset(3.dp.toPx(), sy),
                                        end = Offset(size.width - 3.dp.toPx(), sy),
                                        strokeWidth = 1f
                                    )
                                    sy -= 8.dp.toPx()
                                }
                            }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = bucket.code,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (bucket.warning) palette.warning else palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format("%.1f GB", bucket.freeGb),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MetricRow(
    label: String,
    valueText: String,
    fraction: Float,
    accentColor: Color? = null
) {
    val palette = LocalHudPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor ?: palette.textPrimary
            )
        }
        Spacer(Modifier.height(4.dp))
        SegmentedBar(fraction = fraction, activeColor = accentColor)
    }
}

@Composable
fun CrosshairCornerFrame(
    modifier: Modifier = Modifier,
    color: Color? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalHudPalette.current
    val strokeColor = color ?: palette.primaryGlow.copy(alpha = 0.7f)
    Box(
        modifier = modifier.drawBehind {
            val len = 18.dp.toPx()
            val sw = 2.dp.toPx()
            // Top-left
            drawLine(strokeColor, Offset(0f, 0f), Offset(len, 0f), sw, StrokeCap.Square)
            drawLine(strokeColor, Offset(0f, 0f), Offset(0f, len), sw, StrokeCap.Square)
            // Top-right
            drawLine(strokeColor, Offset(size.width, 0f), Offset(size.width - len, 0f), sw, StrokeCap.Square)
            drawLine(strokeColor, Offset(size.width, 0f), Offset(size.width, len), sw, StrokeCap.Square)
            // Bottom-left
            drawLine(strokeColor, Offset(0f, size.height), Offset(len, size.height), sw, StrokeCap.Square)
            drawLine(strokeColor, Offset(0f, size.height), Offset(0f, size.height - len), sw, StrokeCap.Square)
            // Bottom-right
            drawLine(strokeColor, Offset(size.width, size.height), Offset(size.width - len, size.height), sw, StrokeCap.Square)
            drawLine(strokeColor, Offset(size.width, size.height), Offset(size.width, size.height - len), sw, StrokeCap.Square)
        }
    ) {
        content()
    }
}
