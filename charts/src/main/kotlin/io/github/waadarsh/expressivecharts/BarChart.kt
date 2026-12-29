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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.clipRect
import io.github.waadarsh.expressivecharts.internal.*

/** How several series share a category. */
public enum class BarMode { Grouped, Stacked }

/**
 * Vertical bar chart for one or many series. Negative values hang below zero.
 * Tap a category to read its values.
 *
 * @param categories one label per bar or group. Crowded labels wrap or slant; none are skipped
 *   unless the bars are too thin to label at all.
 * @param showLatest with one series and nothing selected, headline the last value.
 * @param valueFormatter text for values on the axis, in the header and for screen readers.
 * @param barColor colour for one bar, by series and category index. Return [Color.Unspecified]
 *   to keep the series colour.
 * @param height height of the plot area.
 * @param viewport pinch to zoom and drag to scroll; with one, dragging no longer scrubs.
 * @param annotations labelled bars and shaded ranges.
 */
@Composable
public fun BarChart(
    series: List<ChartSeries>,
    categories: List<String>,
    modifier: Modifier = Modifier,
    mode: BarMode = BarMode.Grouped,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    goal: Goal? = null,
    showLatest: Boolean = false,
    valueFormatter: (Float) -> String = ::formatValue,
    barColor: (series: Int, category: Int) -> Color = { _, _ -> Color.Unspecified },
    height: Dp = ExpressiveChartDefaults.Height,
    viewport: ChartViewport? = null,
    annotations: List<ChartAnnotation> = emptyList(),
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Bars, modifier, height, if (series.size > 1) SkeletonHeader.Legend else SkeletonHeader.Headline)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(mode)
    var selected by remember(series, mode) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }
    val emphasis by rememberEmphasis(selected)

    val dim by rememberDim(selected != null)

    val count = maxOf(categories.size, series.maxOfOrNull { it.values.size } ?: 0)
    fun segmentsOf(rows: List<List<Float>>) = if (mode == BarMode.Stacked) {
        stack(rows)
    } else {
        rows.map { row -> List(count) { Segment(0f, row.getOrNull(it)?.takeIf { v -> v.isFinite() } ?: 0f) } }
    }
    val values = series.map { it.values }
    val segments = segmentsOf(morphing(values))
    val ends = segmentsOf(values).flatten().map { it.end } + listOfNotNull(goal?.value?.takeIf { it.isFinite() })
    val low = minOf(0f, ends.minOrNull() ?: 0f)
    val high = maxOf(0f, ends.maxOrNull() ?: 1f)
    // Callouts need a little air above the tallest bar.
    val scale = niceScale(low, high + if (annotations.isEmpty()) 0f else (high - low) * 0.15f, ticksFor(height.value))
    val labels = List(count) { categories.getOrNull(it) ?: "${it + 1}" }
    val description = series.joinToString(". ") { s ->
        "${s.label}: " + s.values.mapIndexed { i, v -> "${labels[i]} ${valueFormatter(v)}" }.joinToString()
    } + describe(annotations) { labels.getOrElse(it) { _ -> "${it + 1}" } }
    fun shown() = viewport?.window(count) ?: Window()
    fun select(p: Offset, isTap: Boolean) {
        val r = plotRef.rect
        if (count <= 0 || r.width <= 0f) return
        val window = shown()
        val hit = ((window.start + (p.x - r.left) / r.width * window.span) * count).toInt().coerceIn(0, count - 1)
        val next = toggled(selected, hit, isTap)
        if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        selected = next
    }

    Column(modifier) {
        val latest = viewport?.let {
            val window = shown()
            (0 until count).lastOrNull { i -> window.place((i + 0.5f) / count) <= 1f && series.firstOrNull()?.values?.getOrNull(i)?.isFinite() == true }
        }
        ChartHeader(series, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) }, labels, selected, goal?.label, showLatest, valueFormatter, latest)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Bar chart. $description" }
                .stepThrough(count, selected, { i ->
                    "${labels[i]}: " + series.joinToString { "${it.label} ${valueFormatter(it.values.getOrElse(i) { Float.NaN })}" }
                }) { selected = it }
                .then(
                    if (viewport == null) {
                        Modifier.chartPointer(Triple(series, mode, categories)) { p, isTap -> select(p, isTap) }
                    } else {
                        Modifier.viewportPointer(Triple(series, mode, categories), viewport, count, plotRef) { select(it, true) }
                    },
                ),
        ) {
            val window = shown()
            val ticks = if (viewport == null) {
                null
            } else {
                labels.indices.map { window.place((it + 0.5f) / count) to labels[it] }.filter { it.first in 0f..1f }
            }
            val plot = drawFrame(
                measurer, scale, colors, textStyle, labels, slotted = true, keepAll = viewport == null, format = valueFormatter,
                xTicks = ticks, footer = if (viewport == null) 0f else 24.dp.toPx(),
            )
            plotRef.rect = plot
            if (count == 0 || series.isEmpty()) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            val slot = plot.width / count / window.span
            val origin = plot.left - window.start * count * slot
            fun middle(i: Int) = origin + slot * (i + 0.5f)
            drawRanges(annotations, measurer, textStyle, colors, plot, { middle(it) - slot / 2 }, { middle(it) + slot / 2 })
            // Between grouped bars, and between stacked segments.
            val gap = (if (mode == BarMode.Stacked) 3 else 2).dp.toPx()
            val group = slot * 0.68f
            val perSlot = if (mode == BarMode.Grouped) series.size else 1
            val barWidth = ((group - gap * (perSlot - 1)) / perSlot).coerceIn(1f, 40.dp.toPx())
            val used = barWidth * perSlot + gap * (perSlot - 1)

            fading(window, plot.left, plot.right, count) {
            clipRect(plot.left, 0f, plot.right, size.height) {
            for (i in 0 until count) {
                val left = origin + slot * i + (slot - used) / 2f
                if (left + used < plot.left || left > plot.right) continue
                val alpha = dimmedAlpha(selected == null || selected == i, dim)
                val pop = if (selected == i) emphasis else 0f
                val swell = 2.dp.toPx() * pop
                series.forEachIndexed { s, one ->
                    val segment = segments[s].getOrNull(i) ?: return@forEachIndexed
                    if (segment.start == segment.end) return@forEachIndexed
                    val x = if (mode == BarMode.Grouped) left + s * (barWidth + gap) else left
                    val a = scale.y(segment.start * reveal, plot)
                    val b = scale.y(segment.end * reveal, plot)
                    val up = segment.end >= segment.start
                    // The outermost segment gets the rounded end; inner ones leave a surface gap.
                    val outer = mode == BarMode.Grouped || segments.drop(s + 1).none { later ->
                        val n = later[i]
                        n.start != n.end && (n.end > n.start) == up
                    }
                    val rect = if (up) {
                        Rect(x - swell, if (outer) b else b + gap, x + barWidth + swell, a)
                    } else {
                        Rect(x - swell, a, x + barWidth + swell, if (outer) b else b - gap)
                    }
                    val stacked = mode == BarMode.Stacked
                    val end = if (!outer) 4.dp.toPx() else ((if (stacked) 10 else 6) + (if (stacked) 4 else 8) * pop).dp.toPx()
                    // Edges that face another segment are rounder than the edge on the zero line.
                    val base = if (stacked && segment.start != 0f) 4.dp.toPx() else 2.dp.toPx()
                    drawBar(rect, colors.seriesColor(s, barColor(s, i).takeOrElse { one.color }).copy(alpha = alpha), up, end, base)
                }
            }

            }
            }
            goal?.let { drawGoal(it, scale, plot, colors) }
            annotations.filterIsInstance<ChartAnnotation.Point>().forEach {
                val s = it.series
                val segment = segments.getOrNull(s)?.getOrNull(it.index) ?: return@forEach
                val dx = if (mode == BarMode.Grouped) -used / 2f + s * (barWidth + gap) + barWidth / 2f else 0f
                drawCallout(
                    it.label, Offset(middle(it.index) + dx, scale.y(segment.end, plot)), measurer, textStyle, colors, plot,
                    onBar = true, downward = segment.end < segment.start,
                )
            }
            drawWindow(window, plot, colors)
        }
    }
}
