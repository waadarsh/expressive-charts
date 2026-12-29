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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/**
 * A shaded band between [low] and [high], with an optional [line] such as the average inside it.
 * Points where either edge is missing break the band. The y axis need not start at zero.
 */
@Composable
public fun RangeBandChart(
    low: List<Float>,
    high: List<Float>,
    modifier: Modifier = Modifier,
    line: List<Float> = emptyList(),
    xLabels: List<String> = emptyList(),
    bandLabel: String = "Range",
    lineLabel: String = "Average",
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    height: Dp = ExpressiveChartDefaults.Height,
    style: LineStyle = LineStyle.Smooth,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Line, modifier, height, SkeletonHeader.Key)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(Unit)
    var selected by remember(low, high, line) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }

    val count = minOf(low.size, high.size)
    val (lows, highs, middle) = morphing(listOf(low, high, line))
    val all = (low + high + line).filter { it.isFinite() }
    val scale = niceScale(all.minOrNull() ?: 0f, all.maxOrNull() ?: 1f, ticksFor(height.value))
    fun name(i: Int) = xLabels.getOrElse(i) { "${i + 1}" }
    fun span(i: Int) = "${valueFormatter(low[i])} – ${valueFormatter(high[i])}"
    fun read(i: Int) = "${name(i)}: $bandLabel ${span(i)}" + (line.getOrNull(i)?.let { ", $lineLabel ${valueFormatter(it)}" } ?: "")

    Column(modifier) {
        ChartLegend(
            listOfNotNull(
                selected?.takeIf { it < count }?.let { "${name(it)} · $bandLabel ${span(it)}" } ?: bandLabel,
                if (line.isEmpty()) null else selected?.let { line.getOrNull(it) }?.let { "$lineLabel ${valueFormatter(it)}" } ?: lineLabel,
            ),
            listOf(colors.series[0].copy(alpha = 0.45f), colors.series[0]),
            Modifier.padding(bottom = 8.dp),
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Range chart. " + List(count, ::read).joinToString(". ") }
                .stepThrough(count, selected, ::read) { selected = it }
                .chartPointer(low to high) { p, isTap ->
                    val r = plotRef.rect
                    if (count == 0 || r.width <= 0f) return@chartPointer
                    val next = toggled(selected, ((p.x - r.left) / r.width * (count - 1)).toIndex(count), isTap)
                    if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    selected = next
                },
        ) {
            val plot = drawFrame(measurer, scale, colors, textStyle, xLabels, slotted = false, format = valueFormatter)
            plotRef.rect = plot
            if (count == 0) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            fun x(i: Int) = if (count == 1) plot.center.x else plot.left + plot.width * i / (count - 1)
            fun y(v: Float) = scale.y(v, plot)
            clipRect(0f, 0f, plot.left + (size.width - plot.left) * reveal.coerceIn(0f, 1f), size.height) {
                var i = 0
                while (i < count) {
                    if (!lows[i].isFinite() || !highs[i].isFinite()) {
                        i++
                        continue
                    }
                    var j = i
                    while (j + 1 < count && lows[j + 1].isFinite() && highs[j + 1].isFinite()) j++
                    val top = (i..j).map { Offset(x(it), y(highs[it])) }
                    val bottom = (i..j).map { Offset(x(it), y(lows[it])) }
                    val band = linePath(top, style)
                    band.lineTo(bottom.last().x, bottom.last().y)
                    lineBack(band, bottom, style)
                    band.close()
                    // A lone point still shows its spread.
                    if (i == j) drawLine(colors.series[0].copy(alpha = 0.45f), Offset(x(i), y(lows[i])), Offset(x(i), y(highs[i])), 8.dp.toPx(), StrokeCap.Round)
                    drawPath(band, colors.series[0].copy(alpha = 0.28f))
                    drawPath(band, colors.series[0].copy(alpha = 0.45f), style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                    i = j + 1
                }
                val path = Path()
                var start = 0
                while (start < minOf(count, middle.size)) {
                    var end = start
                    while (end < minOf(count, middle.size) && middle[end].isFinite()) end++
                    if (end > start) path.addPath(linePath((start until end).map { Offset(x(it), y(middle[it])) }, style))
                    start = end + 1
                }
                drawPath(path, colors.series[0], style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            selected?.takeIf { it < count }?.let { i ->
                drawLine(colors.label, Offset(x(i), plot.top), Offset(x(i), plot.bottom), 1.dp.toPx())
                listOf(lows[i], highs[i]).filter { it.isFinite() }.forEach {
                    drawMarker(0, Offset(x(i), y(it)), 10.dp.toPx(), colors.series[0], colors.surface)
                }
                // The average keeps its legend shape.
                middle.getOrNull(i)?.takeIf { it.isFinite() }?.let { drawMarker(1, Offset(x(i), y(it)), 13.dp.toPx(), colors.series[0], colors.surface) }
            }
        }
    }
}

/** Continues [path] from the last of [points] back to the first, along the same curve as [linePath]. */
private fun lineBack(path: Path, points: List<Offset>, style: LineStyle) {
    val tangents = if (style == LineStyle.Smooth && points.size > 1) monotoneTangents(points.map { it.y }, points.map { it.x }) else null
    for (i in points.lastIndex downTo 1) {
        val a = points[i - 1]
        val b = points[i]
        if (style == LineStyle.Step) {
            path.lineTo(b.x, a.y)
            path.lineTo(a.x, a.y)
        } else if (tangents == null) {
            path.lineTo(a.x, a.y)
        } else {
            val third = (b.x - a.x) / 3f
            path.cubicTo(b.x - third, b.y - tangents[i] * third, a.x + third, a.y + tangents[i - 1] * third, a.x, a.y)
        }
    }
}
