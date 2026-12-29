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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.abs

/** How a line is drawn between points. */
public enum class LineStyle {
    Straight,

    /** Monotone cubic: smooth without overshooting the data. */
    Smooth,

    /** Each value holds until the next one, for levels that change in jumps. */
    Step,
}

/**
 * Line chart. Tap or drag across it to read values.
 *
 * @param xLabels one label per point; may be empty.
 * @param xValues where each point sits, ascending, for unevenly spaced data. Null spaces the
 *   points evenly and uses [xLabels]. Use small numbers (minutes since start, not epoch millis).
 * @param xFormatter text for an x value on the axis and in the header.
 * @param showLatest with one series and nothing selected, headline the last value.
 * @param height height of the plot area.
 * @param viewport pinch to zoom and drag to scroll; with one, dragging no longer scrubs.
 * @param annotations labelled points and shaded ranges.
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
    height: Dp = ExpressiveChartDefaults.Height,
    viewport: ChartViewport? = null,
    annotations: List<ChartAnnotation> = emptyList(),
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Line, modifier, height, if (series.size > 1) SkeletonHeader.Legend else SkeletonHeader.Headline)
        return
    }
    LineAreaChart(series, modifier, xLabels, style, showMarkers, colors, area = false, stacked = false, goal = goal, xValues, xFormatter, showLatest, valueFormatter, height, viewport, annotations)
}

/**
 * Area chart. With [stacked] the series sit on top of each other (negative values count as zero).
 *
 * @param xValues where each point sits, ascending, for unevenly spaced data. Null spaces the
 *   points evenly and uses [xLabels]. Use small numbers (minutes since start, not epoch millis).
 * @param xFormatter text for an x value on the axis and in the header.
 * @param showLatest with one series and nothing selected, headline the last value.
 * @param height height of the plot area.
 * @param viewport pinch to zoom and drag to scroll; with one, dragging no longer scrubs.
 * @param annotations labelled points and shaded ranges.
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
    height: Dp = ExpressiveChartDefaults.Height,
    viewport: ChartViewport? = null,
    annotations: List<ChartAnnotation> = emptyList(),
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Line, modifier, height, if (series.size > 1) SkeletonHeader.Legend else SkeletonHeader.Headline)
        return
    }
    LineAreaChart(series, modifier, xLabels, style, false, colors, area = true, stacked = stacked, goal = goal, xValues, xFormatter, showLatest, valueFormatter, height, viewport, annotations)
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
    height: Dp,
    viewport: ChartViewport?,
    annotations: List<ChartAnnotation>,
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
    /** Where point [i] sits across the whole series, from 0 to 1. */
    fun across(i: Int) = when {
        count <= 1 || (xs != null && span <= 0f) -> 0.5f
        xs == null -> i / (count - 1f)
        else -> (xs[i] - first) / span
    }
    val labels = xs?.map(xFormatter) ?: xLabels
    fun shown() = viewport?.window(count) ?: Window()
    /** Axis labels for what is on screen; null keeps the evenly spaced [labels]. */
    fun ticks(window: Window): List<Pair<Float, String>>? = when {
        xs != null && span > 0f -> {
            val from = first + span * window.start
            val to = from + span * window.span
            niceScale(from, to).ticks.filter { it >= from && it <= to }.map { window.place((it - first) / span) to xFormatter(it) }
        }
        xs != null -> labels.take(1).map { 0.5f to it }
        viewport != null && labels.isNotEmpty() -> labels.indices.filter { window.place(across(it)) in -0.001f..1.001f }.map { window.place(across(it)) to labels[it] }
        else -> null
    }
    var selected by remember(series) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }

    val segments = if (stacked) stack(series.map { s -> s.values.map { it.coerceAtLeast(0f) } }) else null
    val targets: List<List<Float>> = segments?.map { row -> row.map { it.end } } ?: series.map { it.values }
    val tops = morphing(targets)
    val all = (targets.flatten() + listOfNotNull(goal?.value)).filter { it.isFinite() }
    val min = all.minOrNull() ?: 0f
    val max = all.maxOrNull() ?: 1f
    // Callouts need a little air above the highest value.
    val air = when {
        annotations.isEmpty() -> 0f
        annotations.any { it is ChartAnnotation.Point } -> (max - minOf(min, 0f)) * 0.25f
        else -> (max - minOf(min, 0f)) * 0.12f
    }
    val low = if (area) minOf(0f, min) else min
    val ticks = ticksFor(height.value)
    val tight = niceScale(low, max + air, ticks)
    // A lowest point sitting on the bottom line would be half a dot on the axis.
    val scale = if (!area && min != 0f && tight.min == min) niceScale(min - (max - min) * 0.05f, max + air, ticks) else tight
    fun name(i: Int) = labels.getOrElse(i) { "${i + 1}" }
    val description = series.joinToString(". ") { s ->
        "${s.label}: " + s.values.joinToString { valueFormatter(it) }
    } + describe(annotations, ::name)

    fun select(p: Offset, isTap: Boolean) {
        val r = plotRef.rect
        if (count <= 0 || r.width <= 0f) return
        val window = shown()
        val at = (p.x - r.left) / r.width
        val hit = (0 until count).minBy { abs(window.place(across(it)) - at) }
        val next = toggled(selected, hit, isTap)
        if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        selected = next
    }

    Column(modifier) {
        val latest = viewport?.let {
            val window = shown()
            (0 until count).lastOrNull { i -> window.place(across(i)) <= 1.001f && series.first().values.getOrNull(i)?.isFinite() == true }
        }
        ChartHeader(series, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) }, labels, selected, goal?.label, showLatest, valueFormatter, latest)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = (if (area) "Area chart. " else "Line chart. ") + description }
                .stepThrough(count, selected, { i ->
                    "${labels.getOrElse(i) { "${i + 1}" }}: " + series.joinToString { "${it.label} ${valueFormatter(it.values.getOrElse(i) { Float.NaN })}" }
                }) { selected = it }
                .then(
                    if (viewport == null) {
                        Modifier.chartPointer(Triple(series, stacked, xs)) { p, isTap -> select(p, isTap) }
                    } else {
                        Modifier.viewportPointer(Triple(series, stacked, xs), viewport, count, plotRef) { select(it, true) }
                    },
                ),
        ) {
            val window = shown()
            val plot = drawFrame(
                measurer, scale, colors, textStyle, xLabels, slotted = false, format = valueFormatter, xTicks = ticks(window),
                footer = if (viewport == null) 0f else 24.dp.toPx(),
            )
            plotRef.rect = plot
            if (count == 0 || all.isEmpty()) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            fun x(i: Int) = plot.left + plot.width * window.place(across(i))
            // Half a marker may hang over the edge; anything scrolled further away is cut off.
            val edge = 5.dp.toPx()
            val half = plot.width / (count - 1).coerceAtLeast(1) / window.span / 2
            drawRanges(annotations, measurer, textStyle, colors, plot, { x(it.coerceIn(0, count - 1)) - half }, { x(it.coerceIn(0, count - 1)) + half })

            // Later stacked layers are drawn first so lower ones sit on top of them.
            val order = if (stacked) series.indices.reversed() else series.indices
            val shownTo = plot.left + (plot.right + edge - plot.left) * reveal.coerceIn(0f, 1f)
            fading(window, plot.left - edge, plot.right + edge) {
            clipRect(if (viewport == null) 0f else plot.left - edge, 0f, shownTo, size.height) {
                order.forEach { s ->
                    val color = colors.seriesColor(s, series[s].color)
                    runs(tops[s]).forEach { run ->
                        val points = run.map { Offset(x(it), scale.y(tops[s][it], plot)) }
                        val line = linePath(points, style)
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
                    if (showMarkers && count * window.span <= 16.5f) {
                        tops[s].forEachIndexed { i, v ->
                            if (v.isFinite()) drawMarker(s, Offset(x(i), scale.y(v, plot)), 9.dp.toPx(), color, colors.surface)
                        }
                    }
                }
            }
            }

            goal?.let { drawGoal(it, scale, plot, colors) }

            selected?.takeIf { it < count && window.place(across(it)) in -0.001f..1.001f }?.let { i ->
                drawLine(colors.label, Offset(x(i), plot.top), Offset(x(i), plot.bottom), 1.dp.toPx())
                series.indices.forEach { s ->
                    val v = tops[s].getOrNull(i)?.takeIf { it.isFinite() } ?: return@forEach
                    val y = scale.y(v, plot)
                    drawMarker(s, Offset(x(i), y), 16.dp.toPx(), colors.seriesColor(s, series[s].color), colors.surface)
                }
            }

            annotations.filterIsInstance<ChartAnnotation.Point>().forEach {
                val v = tops.getOrNull(it.series)?.getOrNull(it.index)?.takeIf { v -> v.isFinite() } ?: return@forEach
                drawCallout(it.label, Offset(x(it.index), scale.y(v, plot)), measurer, textStyle, colors, plot)
            }
            drawWindow(window, plot, colors)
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

internal fun linePath(points: List<Offset>, style: LineStyle): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    val tangents = if (style == LineStyle.Smooth) monotoneTangents(points.map { it.y }, points.map { it.x }) else null
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        if (style == LineStyle.Step) {
            lineTo(b.x, a.y)
            lineTo(b.x, b.y)
        } else if (tangents == null) {
            lineTo(b.x, b.y)
        } else {
            val third = (b.x - a.x) / 3f
            cubicTo(a.x + third, a.y + tangents[i - 1] * third, b.x - third, b.y - tangents[i] * third, b.x, b.y)
        }
    }
}
