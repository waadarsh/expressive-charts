package io.github.waadarsh.expressivecharts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.PI
import kotlin.math.roundToInt

/** One ring: [progress] from 0 to 1. */
@Immutable
public data class Ring(val label: String, val progress: Float, val color: Color = Color.Unspecified)

/**
 * Concentric progress rings, outermost first.
 *
 * @param wavy ripple the filled part, like the Material 3 Expressive wavy progress indicator.
 * @param animateWave keep the ripple travelling. This redraws every frame, so it is off by default.
 */
@Composable
public fun RingChart(
    rings: List<Ring>,
    modifier: Modifier = Modifier,
    wavy: Boolean = false,
    animateWave: Boolean = false,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Donut, modifier, height, SkeletonHeader.Key)
        return
    }
    val reveal by rememberReveal(Unit)
    val shown = morphing(listOf(rings.map { it.progress.clean() }))[0]
    val phase by rememberPhase(wavy && animateWave && LocalChartAnimations.current)
    val description = rings.joinToString { "${it.label} ${(it.progress.clean() * 100).roundToInt()} percent" }

    Column(modifier) {
        ChartLegend(
            rings.map { "${it.label} ${(it.progress.clean() * 100).roundToInt()}%" },
            rings.mapIndexed { i, r -> colors.seriesColor(i, r.color) },
            Modifier.padding(bottom = 8.dp),
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Ring chart. $description" },
        ) {
            val stroke = minOf(14.dp.toPx(), size.minDimension / 2f / (rings.size.coerceAtLeast(1) * 2f))
            val amplitude = if (wavy) stroke * 0.18f else 0f
            var radius = size.minDimension / 2f - stroke
            rings.forEachIndexed { i, ring ->
                progressArc(radius, -90f, 360f, shown[i].clean() * reveal, stroke, amplitude, phase, colors.seriesColor(i, ring.color), colors.track)
                radius -= stroke * 1.5f
            }
        }
    }
}

/**
 * A 270 degree gauge for one value in [range].
 *
 * @param valueLabel text in the middle; defaults to the number. It shrinks to stay inside the arc.
 * @param unit small text under the number, such as "dB-Hz".
 */
@Composable
public fun GaugeChart(
    value: Float,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..100f,
    label: String = "",
    valueLabel: String = formatValue(value),
    wavy: Boolean = true,
    animateWave: Boolean = false,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    unit: String = "",
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Gauge, modifier, height)
        return
    }
    val span = range.endInclusive - range.start
    val target = if (span > 0f) ((value - range.start) / span).clean() else 0f
    val reveal by rememberReveal(Unit)
    val shown by animateFloatAsState(target, defaultSpatial(), label = "value")
    val phase by rememberPhase(wavy && animateWave && LocalChartAnimations.current)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics(mergeDescendants = true) { contentDescription = "Gauge. $label $valueLabel $unit" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val stroke = gaugeStroke(size.minDimension)
            val radius = size.minDimension / 2f - stroke
            progressArc(radius, 135f, 270f, shown.clean() * reveal, stroke, if (wavy) stroke * 0.18f else 0f, phase, colors.seriesColor(0), colors.track)
        }
        val valueStyle = MaterialTheme.typography.displayMedium.copy(
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Column(
            // Keep the text inside the arc: no wider than most of the inner circle.
            Modifier.layout { measurable, constraints ->
                val side = minOf(constraints.maxWidth, constraints.maxHeight).toFloat()
                val stroke = gaugeStroke(side)
                val inner = 2f * (side / 2f - stroke * 1.5f - stroke * 0.18f)
                val width = (inner * 0.88f).toInt().coerceAtLeast(0)
                val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = width))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                valueLabel,
                style = valueStyle,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = valueStyle.fontSize, stepSize = 1.sp),
            )
            if (unit.isNotEmpty()) Text(unit, style = MaterialTheme.typography.titleMedium, color = colors.label)
            if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelLarge, color = colors.label)
        }
    }
}

/** 18dp, thinner on a small gauge so the wave does not look lumpy. */
private fun Density.gaugeStroke(side: Float): Float = minOf(18.dp.toPx(), side * 0.085f)

private fun Float.clean(): Float = if (isFinite()) coerceIn(0f, 1f) else 0f

@Composable
private fun rememberPhase(running: Boolean): State<Float> {
    if (!running) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label = "wave").animateFloat(
        0f,
        2f * PI.toFloat(),
        infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
}

/** Filled arc, then a gap, then the remaining track. */
private fun DrawScope.progressArc(
    radius: Float,
    start: Float,
    sweep: Float,
    progress: Float,
    width: Float,
    amplitude: Float,
    phase: Float,
    color: Color,
    track: Color,
) {
    if (radius <= 0f) return
    val style = Stroke(width, cap = StrokeCap.Round)
    val filled = sweep * progress.coerceIn(0f, 1f)
    // Round caps eat into the gap, so allow one stroke width plus 4dp.
    val gap = (width + 4.dp.toPx()) / radius * 180f / PI.toFloat()
    val trackStart = if (filled > 0f) start + filled + gap else start
    val trackSweep = when {
        filled <= 0f -> sweep
        sweep >= 360f -> sweep - filled - gap * 2
        else -> sweep - filled - gap
    }
    if (trackSweep > 0f) drawArc(track, trackStart, trackSweep, false, Rect(center, radius).topLeft, Rect(center, radius).size, style = style)
    if (filled > 0f) {
        val waves = (2f * PI.toFloat() * radius / 36.dp.toPx()).roundToInt().coerceAtLeast(6)
        // A full ring must not overlap its own cap.
        val drawn = if (progress >= 1f) sweep else filled
        val ripple = if (progress <= 0.1f || progress >= 0.95f) 0f else amplitude
        drawPath(wavyArc(center, radius, start, drawn, ripple, waves, -phase), color, style = style)
    }
}
