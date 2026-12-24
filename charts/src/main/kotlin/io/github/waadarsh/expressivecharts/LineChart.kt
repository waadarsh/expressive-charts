package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.PI
import kotlin.math.sin

/** How a line is drawn between points. */
public enum class LineStyle {
    Straight,

    /** Monotone cubic: smooth without overshooting the data. */
    Smooth,

    /** The smooth curve with a Material Expressive ripple. Decorative: points stay exact. */
    Wavy,
}

/**
 * Line chart. Tap or drag across it to read values.
 *
 * @param xLabels one label per point; may be empty.
 */
@Composable
public fun LineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    xLabels: List<String> = emptyList(),
    style: LineStyle = LineStyle.Smooth,
    showMarkers: Boolean = true,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    goal: Goal? = null,
) {
    LineAreaChart(series, modifier, xLabels, style, showMarkers, colors, area = false, stacked = false, goal = goal)
}

/**
 * Area chart. With [stacked] the series sit on top of each other (negative values count as zero).
 */
@Composable
public fun AreaChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    xLabels: List<String> = emptyList(),
    stacked: Boolean = false,
    style: LineStyle = LineStyle.Smooth,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    goal: Goal? = null,
) {
    LineAreaChart(series, modifier, xLabels, style, false, colors, area = true, stacked = stacked, goal = goal)
}

@Composable
private fun LineAreaChart(
    series: List<ChartSeries>,
    modifier: Modifier,
    xLabels: List<String>,
    style: LineStyle,
    showMarkers: Boolean,
    colors: ChartColors,
    area: Boolean,
    stacked: Boolean,
    goal: Goal?,
) {
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(Unit)
    var selected by remember(series) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }

    val count = series.maxOfOrNull { it.values.size } ?: 0
    val segments = if (stacked) stack(series.map { s -> s.values.map { it.coerceAtLeast(0f) } }) else null
    val targets: List<List<Float>> = segments?.map { row -> row.map { it.end } } ?: series.map { it.values }
    val tops = morphing(targets)
    val all = (targets.flatten() + listOfNotNull(goal?.value)).filter { it.isFinite() }
    val min = all.minOrNull() ?: 0f
    val scale = niceScale(if (area) minOf(0f, min) else min, all.maxOrNull() ?: 1f)
    val description = series.joinToString(". ") { s ->
        "${s.label}: " + s.values.joinToString { formatValue(it) }
    }

    Column(modifier) {
        ChartHeader(series, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) }, selected?.let { xLabels.getOrNull(it) }, selected)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(ExpressiveChartDefaults.Height)
                .semantics { contentDescription = (if (area) "Area chart. " else "Line chart. ") + description }
                .chartPointer(series to stacked) { p, isTap ->
                    val r = plotRef.rect
                    if (count > 0 && r.width > 0f) {
                        val next = toggled(selected, ((p.x - r.left) / r.width * (count - 1)).toIndex(count), isTap)
                        if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        selected = next
                    }
                },
        ) {
            val plot = drawFrame(measurer, scale, colors, textStyle, xLabels, slotted = false)
            plotRef.rect = plot
            if (count == 0 || all.isEmpty()) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            fun x(i: Int) = if (count == 1) plot.center.x else plot.left + plot.width * i / (count - 1)

            // Later stacked layers are drawn first so lower ones sit on top of them.
            val order = if (stacked) series.indices.reversed() else series.indices
            clipRect(0f, 0f, plot.left + (size.width - plot.left) * reveal.coerceIn(0f, 1f), size.height) {
                order.forEach { s ->
                    val color = colors.seriesColor(s, series[s].color)
                    runs(tops[s]).forEach { run ->
                        val points = run.map { Offset(x(it), scale.y(tops[s][it], plot)) }
                        val line = linePath(points, style != LineStyle.Straight)
                        if (area && points.size > 1) {
                            val fill = Path().apply {
                                addPath(line)
                                val base = scale.y(maxOf(0f, scale.min), plot)
                                lineTo(points.last().x, base)
                                lineTo(points.first().x, base)
                                close()
                            }
                            if (stacked) {
                                drawPath(fill, colors.surface)
                                drawPath(fill, color.copy(alpha = 0.55f))
                            } else {
                                drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.4f), color.copy(alpha = 0.02f)), plot.top, plot.bottom))
                            }
                        }
                        val drawn = if (style == LineStyle.Wavy) wavy(line, 2.dp.toPx(), 28.dp.toPx()) else line
                        drawPath(drawn, color, style = Stroke(if (area) 2.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        if (points.size == 1) drawMarker(s, points[0], 10.dp.toPx(), color, colors.surface)
                    }
                    if (showMarkers && count <= 16) {
                        tops[s].forEachIndexed { i, v ->
                            if (v.isFinite()) drawMarker(s, Offset(x(i), scale.y(v, plot)), 9.dp.toPx(), color, colors.surface)
                        }
                    }
                }
            }

            goal?.let { drawGoal(measurer, it, scale, plot, colors, textStyle) }

            selected?.let { i ->
                drawLine(colors.label, Offset(x(i), plot.top), Offset(x(i), plot.bottom), 1.dp.toPx())
                series.indices.forEach { s ->
                    val v = tops[s].getOrNull(i)?.takeIf { it.isFinite() } ?: return@forEach
                    val y = scale.y(v, plot)
                    drawMarker(s, Offset(x(i), y), 16.dp.toPx(), colors.seriesColor(s, series[s].color), colors.surface)
                }
            }
        }
    }
}

/** Consecutive indices holding finite values. */
private fun runs(values: List<Float>): List<List<Int>> {
    val out = mutableListOf<MutableList<Int>>()
    var open = false
    values.forEachIndexed { i, v ->
        if (v.isFinite()) {
            if (!open) out += mutableListOf<Int>()
            out.last() += i
        }
        open = v.isFinite()
    }
    return out
}

private fun linePath(points: List<Offset>, smooth: Boolean): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    val tangents = if (smooth) monotoneTangents(points.map { it.y }) else null
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        if (tangents == null) {
            lineTo(b.x, b.y)
        } else {
            val third = (b.x - a.x) / 3f
            cubicTo(a.x + third, a.y + tangents[i - 1] / 3f, b.x - third, b.y - tangents[i] / 3f, b.x, b.y)
        }
    }
}

/** Offsets [path] along its normal by a sine wave. */
private fun wavy(path: Path, amplitude: Float, wavelength: Float): Path {
    val measure = PathMeasure().apply { setPath(path, false) }
    val length = measure.length
    if (length <= 0f) return path
    // A whole number of half waves so both ends land on the true data points.
    val halves = (length / (wavelength / 2f)).toInt().coerceAtLeast(1)
    val out = Path()
    var d = 0f
    var first = true
    while (d <= length) {
        val p = measure.getPosition(d)
        val t = measure.getTangent(d)
        val off = amplitude * sin(d / length * halves * PI).toFloat()
        val x = p.x - t.y * off
        val y = p.y + t.x * off
        if (first) out.moveTo(x, y) else out.lineTo(x, y)
        first = false
        d += 2f
    }
    val end = measure.getPosition(length)
    out.lineTo(end.x, end.y)
    return out
}
