package io.github.waadarsh.expressivecharts

import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/**
 * Bars read on the left axis with lines read on the right one, for two measures in different
 * units. Both axes share the grid lines and the legend says which side each series uses. Two
 * scales invite false comparisons, so prefer two charts when the measures are not closely linked.
 */
@Composable
public fun ComboChart(
    bars: List<ChartSeries>,
    lines: List<ChartSeries>,
    categories: List<String>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    barFormatter: (Float) -> String = ::formatValue,
    lineFormatter: (Float) -> String = ::formatValue,
    annotations: List<ChartAnnotation> = emptyList(),
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Bars, modifier, height, SkeletonHeader.Key)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(Unit)
    var selected by remember(bars, lines) { mutableStateOf<Int?>(null) }
    val dim by rememberDim(selected != null)
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }

    val count = maxOf(categories.size, (bars + lines).maxOfOrNull { it.values.size } ?: 0)
    val barValues = morphing(bars.map { it.values })
    val lineValues = morphing(lines.map { it.values })
    fun range(series: List<ChartSeries>): AxisScale {
        val all = series.flatMap { it.values }.filter { it.isFinite() }
        val low = minOf(0f, all.minOrNull() ?: 0f)
        val high = maxOf(0f, all.maxOrNull() ?: 1f)
        return niceScale(low, high + if (annotations.none { it is ChartAnnotation.Point }) 0f else (high - low) * 0.25f, ticksFor(height.value))
    }
    val (left, right) = alignedScales(range(bars), range(lines))
    val labels = List(count) { categories.getOrNull(it) ?: "${it + 1}" }
    fun values(i: Int) = bars.map { "${it.label} ${barFormatter(it.values.getOrElse(i) { Float.NaN })}" } +
        lines.map { "${it.label} ${lineFormatter(it.values.getOrElse(i) { Float.NaN })}" }
    fun read(i: Int) = "${labels[i]}: " + values(i).joinToString()
    val all = bars + lines
    val shades = all.mapIndexed { i, s -> colors.seriesColor(i, s.color) }

    // An axis takes its series' colour when only one series reads on it.
    val ink = MaterialTheme.colorScheme.onSurface
    val leftInk = if (bars.size == 1) readable(shades[0], colors.surface, ink) else Color.Unspecified
    val rightInk = if (lines.size == 1) readable(shades[bars.size], colors.surface, ink) else Color.Unspecified

    Column(modifier) {
        ChartLegend(
            all.mapIndexed { i, s ->
                val side = if (i < bars.size) "left" else "right"
                val at = selected?.takeIf { it < count }
                val value = at?.let { values(it)[i] } ?: s.label
                // The category leads the first entry, as on the line chart.
                (if (at != null && i == 0) "${labels[at]} · " else "") + value + if (at == null) " ($side)" else ""
            },
            shades,
            Modifier.padding(bottom = 8.dp),
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Combo chart. " + List(count, ::read).joinToString(". ") + describe(annotations) { labels.getOrElse(it) { _ -> "" } } }
                .stepThrough(count, selected, ::read) { selected = it }
                .chartPointer(Triple(bars, lines, categories)) { p, isTap ->
                    val r = plotRef.rect
                    if (count == 0 || r.width <= 0f) return@chartPointer
                    val next = toggled(selected, ((p.x - r.left) / (r.width / count)).toInt().coerceIn(0, count - 1), isTap)
                    if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    selected = next
                },
        ) {
            val plot = drawFrame(measurer, left, colors, textStyle, labels, slotted = true, keepAll = true, format = barFormatter, secondary = right to lineFormatter, axisColor = leftInk, secondaryColor = rightInk)
            plotRef.rect = plot
            if (count == 0 || all.isEmpty()) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            val slot = plot.width / count
            fun middle(i: Int) = plot.left + slot * (i + 0.5f)
            drawRanges(annotations, measurer, textStyle, colors, plot, { middle(it) - slot / 2 }, { middle(it) + slot / 2 })
            val gap = 2.dp.toPx()
            val width = ((slot * 0.62f - gap * (bars.size - 1)) / bars.size.coerceAtLeast(1)).coerceIn(1f, 32.dp.toPx())
            val used = width * bars.size + gap * (bars.size - 1)
            val zero = left.y(0f, plot)
            for (i in 0 until count) {
                val alpha = dimmedAlpha(selected == null || selected == i, dim)
                bars.indices.forEach { s ->
                    val v = barValues[s].getOrNull(i)?.takeIf { it.isFinite() && it != 0f } ?: return@forEach
                    val x = middle(i) - used / 2 + s * (width + gap)
                    val y = left.y(v * reveal, plot)
                    val rect = Rect(x, minOf(y, zero), x + width, maxOf(y, zero))
                    drawBar(rect, shades[s].copy(alpha = alpha * 0.85f), v > 0f, 8.dp.toPx(), 2.dp.toPx())
                }
            }
            lines.indices.forEach { s ->
                val slotIndex = bars.size + s
                val color = shades[slotIndex]
                val path = Path()
                var open = false
                val points = (0 until count).map { i ->
                    val v = lineValues[s].getOrNull(i)?.takeIf { it.isFinite() } ?: run { open = false; return@map null }
                    val at = Offset(middle(i), right.y(v * reveal, plot))
                    if (open) path.lineTo(at.x, at.y) else path.moveTo(at.x, at.y)
                    open = true
                    at
                }
                // A surface-coloured edge keeps the line readable where it crosses a bar.
                drawPath(path, colors.surface, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                points.forEachIndexed { i, at ->
                    if (at != null) drawMarker(slotIndex, at, (if (selected == i) 15 else 9).dp.toPx(), color, colors.surface)
                }
            }
            annotations.filterIsInstance<ChartAnnotation.Point>().forEach {
                // Series are numbered bars first, then lines.
                val isBar = it.series < bars.size
                val v = all.getOrNull(it.series)?.values?.getOrNull(it.index)?.takeIf { v -> v.isFinite() } ?: return@forEach
                drawCallout(
                    it.label, Offset(middle(it.index), (if (isBar) left else right).y(v, plot)), measurer, textStyle, colors, plot,
                    onBar = isBar, downward = isBar && v < 0f,
                )
            }
        }
    }
}
