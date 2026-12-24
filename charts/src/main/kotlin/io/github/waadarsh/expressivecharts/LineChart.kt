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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.abs

/** How a line is drawn between points. */
public enum class LineStyle {
    Straight,

    /** Monotone cubic: smooth without overshooting the data. */
    Smooth,
}

/**
 * Line chart. Tap or drag across it to read values.
 *
 * @param xLabels one label per point; may be empty.
 * @param xValues where each point sits, ascending, for unevenly spaced data. Null spaces the
 *   points evenly and uses [xLabels]. Use small numbers (minutes since start, not epoch millis).
 * @param xFormatter text for an x value on the axis and in the header.
 * @param showLatest with one series and nothing selected, headline the last value.
 * @param valueFormatter text for y values on the axis, in the header and for screen readers.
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
    xValues: List<Float>? = null,
    xFormatter: (Float) -> String = ::formatValue,
    showLatest: Boolean = true,
    valueFormatter: (Float) -> String = ::formatValue,
) {
    LineAreaChart(series, modifier, xLabels, style, showMarkers, colors, area = false, stacked = false, goal = goal, xValues, xFormatter, showLatest, valueFormatter)
}

/**
 * Area chart. With [stacked] the series sit on top of each other (negative values count as zero).
 *
 * @param xValues where each point sits, ascending, for unevenly spaced data. Null spaces the
 *   points evenly and uses [xLabels]. Use small numbers (minutes since start, not epoch millis).
 * @param xFormatter text for an x value on the axis and in the header.
 * @param showLatest with one series and nothing selected, headline the last value.
 * @param valueFormatter text for y values on the axis, in the header and for screen readers.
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
    xValues: List<Float>? = null,
    xFormatter: (Float) -> String = ::formatValue,
    showLatest: Boolean = true,
    valueFormatter: (Float) -> String = ::formatValue,
) {
    LineAreaChart(series, modifier, xLabels, style, false, colors, area = true, stacked = stacked, goal = goal, xValues, xFormatter, showLatest, valueFormatter)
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
    xValues: List<Float>?,
    xFormatter: (Float) -> String,
    showLatest: Boolean,
    valueFormatter: (Float) -> String,
) {
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(Unit)
    val count = series.maxOfOrNull { it.values.size } ?: 0
    require(xValues == null || (xValues.size >= count && xValues.all { it.isFinite() } && xValues.zipWithNext().all { (a, b) -> a <= b })) {
        "xValues needs one finite, ascending number per point"
    }
    val xs = xValues?.take(count)
    val first = xs?.firstOrNull() ?: 0f
    val span = (xs?.lastOrNull() ?: 0f) - first
    /** Where point [i] sits across the plot, from 0 to 1. */
    fun across(i: Int) = when {
        count <= 1 || (xs != null && span <= 0f) -> 0.5f
        xs == null -> i / (count - 1f)
        else -> (xs[i] - first) / span
    }
    val labels = xs?.map(xFormatter) ?: xLabels
    val xTicks = xs?.let {
        if (span > 0f) {
            niceScale(first, first + span).ticks.filter { t -> t >= first && t <= first + span }.map { t -> (t - first) / span to xFormatter(t) }
        } else {
            labels.take(1).map { text -> 0.5f to text }
        }
    }
    var selected by remember(series) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }

    val segments = if (stacked) stack(series.map { s -> s.values.map { it.coerceAtLeast(0f) } }) else null
    val targets: List<List<Float>> = segments?.map { row -> row.map { it.end } } ?: series.map { it.values }
    val tops = morphing(targets)
    val all = (targets.flatten() + listOfNotNull(goal?.value)).filter { it.isFinite() }
    val min = all.minOrNull() ?: 0f
    val scale = niceScale(if (area) minOf(0f, min) else min, all.maxOrNull() ?: 1f)
    val description = series.joinToString(". ") { s ->
        "${s.label}: " + s.values.joinToString { valueFormatter(it) }
    }

    Column(modifier) {
        ChartHeader(series, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) }, labels, selected, goal?.label, showLatest, valueFormatter)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(ExpressiveChartDefaults.Height)
                .semantics { contentDescription = (if (area) "Area chart. " else "Line chart. ") + description }
                .stepThrough(count, selected, { i ->
                    "${labels.getOrElse(i) { "${i + 1}" }}: " + series.joinToString { "${it.label} ${valueFormatter(it.values.getOrElse(i) { Float.NaN })}" }
                }) { selected = it }
                .chartPointer(Triple(series, stacked, xs)) { p, isTap ->
                    val r = plotRef.rect
                    if (count > 0 && r.width > 0f) {
                        val at = (p.x - r.left) / r.width
                        val hit = (0 until count).minBy { abs(across(it) - at) }
                        val next = toggled(selected, hit, isTap)
                        if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        selected = next
                    }
                },
        ) {
            val plot = drawFrame(measurer, scale, colors, textStyle, xLabels, slotted = false, format = valueFormatter, xTicks = xTicks)
            plotRef.rect = plot
            if (count == 0 || all.isEmpty()) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            fun x(i: Int) = plot.left + plot.width * across(i)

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
                                drawPath(fill, color.copy(alpha = 0.72f))
                            } else {
                                drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = if (series.size > 1) 0.14f else 0.4f), color.copy(alpha = 0f)), plot.top, plot.bottom))
                            }
                        }
                        drawPath(line, color, style = Stroke(if (area) 2.5.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        if (points.size == 1) drawMarker(s, points[0], 10.dp.toPx(), color, colors.surface)
                    }
                    if (showMarkers && count <= 16) {
                        tops[s].forEachIndexed { i, v ->
                            if (v.isFinite()) drawMarker(s, Offset(x(i), scale.y(v, plot)), 9.dp.toPx(), color, colors.surface)
                        }
                    }
                }
            }

            goal?.let { drawGoal(it, scale, plot, colors) }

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
    val tangents = if (smooth) monotoneTangents(points.map { it.y }, points.map { it.x }) else null
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        if (tangents == null) {
            lineTo(b.x, b.y)
        } else {
            val third = (b.x - a.x) / 3f
            cubicTo(a.x + third, a.y + tangents[i - 1] * third, b.x - third, b.y - tangents[i] * third, b.x, b.y)
        }
    }
}
