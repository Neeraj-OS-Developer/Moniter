package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.QuantumGateConfig
import com.example.ui.theme.LocalQuantumColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Live Quantum Wavefunction Interference Oscilloscope showing |ψ(x)|² probability envelopes
 * modulated by the active quantum gate pipeline and phase angle φ.
 */
@Composable
fun QuantumWavefunctionCanvas(
    gateConfig: QuantumGateConfig,
    isRunning: Boolean,
    probZero: Double,
    modifier: Modifier = Modifier
) {
    val cyan = MaterialTheme.colorScheme.primary
    val violet = MaterialTheme.colorScheme.secondary
    val emerald = LocalQuantumColors.current.emerald
    val gridColor = LocalQuantumColors.current.border.copy(alpha = 0.45f)

    val transition = rememberInfiniteTransition(label = "quantum_wave")
    val phaseDrift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isRunning) 1100 else 3600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f

        // Subtle oscilloscope grid
        val vSteps = 6
        for (i in 1 until vSteps) {
            val x = w * (i.toFloat() / vSteps)
            drawLine(gridColor, Offset(x, 6f), Offset(x, h - 6f), strokeWidth = 1f)
        }
        drawLine(gridColor, Offset(0f, midY), Offset(w, midY), strokeWidth = 1f)

        val samples = 96
        val waveA = Path()
        val waveB = Path()
        val fillPath = Path()

        val freqScale = 1.6f + gateConfig.activeGateCount * 0.45f
        val userPhase = gateConfig.phaseRadians.toFloat()
        val bias = ((probZero - 0.5) * 0.5).toFloat()

        for (i in 0..samples) {
            val t = i.toFloat() / samples
            val x = t * w
            val envelope = sin(t * PI).toFloat()

            val psi0 = sin(t * freqScale * 2f * PI.toFloat() + phaseDrift) *
                (if (gateConfig.hadamard) 0.85f else 0.55f)
            val psi1 = cos(t * (freqScale * 1.45f) * 2f * PI.toFloat() - phaseDrift + userPhase) *
                (if (gateConfig.entangleCnot) 0.78f else 0.42f)

            val yA = midY - (psi0 * envelope * (h * 0.36f)) + (bias * h * 0.2f)
            val yB = midY - (psi1 * envelope * (h * 0.32f))

            if (i == 0) {
                waveA.moveTo(x, yA)
                waveB.moveTo(x, yB)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, yA)
            } else {
                waveA.lineTo(x, yA)
                waveB.lineTo(x, yB)
                fillPath.lineTo(x, yA)
            }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(cyan.copy(alpha = 0.24f), Color.Transparent)
            )
        )

        drawPath(
            path = waveB,
            color = violet.copy(alpha = 0.85f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        drawPath(
            path = waveA,
            color = if (isRunning) emerald else cyan,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Segmented neon progress bar used for per-core CPU load and RAM utilization.
 */
@Composable
fun SegmentedTelemetryBar(
    fraction: Float,
    activeColor: Color,
    modifier: Modifier = Modifier,
    segments: Int = 14,
    barHeight: Dp = 8.dp
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val clamped = fraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
    ) {
        val gapPx = 3.dp.toPx()
        val totalGap = gapPx * (segments - 1)
        val segW = ((size.width - totalGap) / segments).coerceAtLeast(2f)
        val activeSegments = (clamped * segments).toInt().coerceAtLeast(if (clamped > 0.02f) 1 else 0)
        val radius = CornerRadius(2.dp.toPx(), 2.dp.toPx())

        for (i in 0 until segments) {
            val left = i * (segW + gapPx)
            val color = if (i < activeSegments) activeColor else trackColor.copy(alpha = 0.7f)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, 0f),
                size = Size(segW, size.height),
                cornerRadius = radius
            )
        }
    }
}

/**
 * Real-time GPU Frame Time (ms) sparkline with 16.6ms (60 FPS) reference guideline.
 */
@Composable
fun FrameTimeSparkline(
    frameTimesMs: List<Float>,
    modifier: Modifier = Modifier
) {
    val cyan = MaterialTheme.colorScheme.primary
    val emerald = LocalQuantumColors.current.emerald
    val amber = LocalQuantumColors.current.amber
    val border = LocalQuantumColors.current.border

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
    ) {
        val w = size.width
        val h = size.height
        val maxMs = 40f

        // 16.6ms 60Hz target line
        val targetY = h * (1f - (16.6f / maxMs))
        drawLine(
            color = emerald.copy(alpha = 0.45f),
            start = Offset(0f, targetY),
            end = Offset(w, targetY),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = border.copy(alpha = 0.5f),
            start = Offset(0f, h - 1f),
            end = Offset(w, h - 1f),
            strokeWidth = 1f
        )

        if (frameTimesMs.size < 2) return@Canvas

        val linePath = Path()
        val areaPath = Path()
        val stepX = w / (frameTimesMs.size - 1).coerceAtLeast(1)

        frameTimesMs.forEachIndexed { idx, ms ->
            val x = idx * stepX
            val normalized = (ms / maxMs).coerceIn(0.05f, 1f)
            val y = h * (1f - normalized)
            if (idx == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, h)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
        }
        areaPath.lineTo(w, h)
        areaPath.close()

        val lastMs = frameTimesMs.lastOrNull() ?: 16.6f
        val strokeColor = if (lastMs > 22f) amber else cyan

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.22f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
