package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/**
 * Bars running sideways, one row per category, with each value written at the end of its bar.
 * Suits long names and ranked lists. Negative values run left of zero.
 *
 * @param height height of the chart; unspecified grows with the number of rows.
 */
@Composable
public fun HorizontalBarChart(
    series: List<ChartSeries>,
    categories: List<String>,
    modifier: Modifier = Modifier,
    mode: BarMode = BarMode.Grouped,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    barColor: (series: Int, category: Int) -> Color = { _, _ -> Color.Unspecified },
    height: Dp = Dp.Unspecified,
    loading: Boolean = false,
) {
    if (loading) {
        val tall = if (height != Dp.Unspecified) height else (48 * categories.size.coerceAtLeast(3)).dp
        if (series.size > 1) {
            LoadingChart(SkeletonKind.Rows, modifier, tall, SkeletonHeader.Key, SkeletonHeader.Readout)
        } else {
            LoadingChart(SkeletonKind.Rows, modifier, tall, SkeletonHeader.Readout)
        }
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(mode)
    var selected by remember(series, mode) { mutableStateOf<Int?>(null) }
    val dim by rememberDim(selected != null)
    val haptics = LocalHapticFeedback.current

    val count = maxOf(categories.size, series.maxOfOrNull { it.values.size } ?: 0)
    val values = morphing(series.map { it.values })
    fun segmentsOf(rows: List<List<Float>>) = if (mode == BarMode.Stacked) {
        stack(rows)
    } else {
        rows.map { row -> List(count) { Segment(0f, row.getOrNull(it)?.takeIf { v -> v.isFinite() } ?: 0f) } }
    }
    val segments = segmentsOf(values)
    val ends = segmentsOf(series.map { it.values }).flatten().map { it.end }
    val low = minOf(0f, ends.minOrNull() ?: 0f)
    val high = maxOf(0f, ends.maxOrNull() ?: 1f).let { if (it - low <= 0f) 1f else it }
    val labels = List(count) { categories.getOrNull(it) ?: "${it + 1}" }
    fun read(i: Int) = "${labels[i]}: " + series.joinToString {
        // One series needs no name, and often repeats the unit.
        (if (series.size > 1) "${it.label} " else "") + valueFormatter(it.values.getOrElse(i) { Float.NaN })
    }
    val perRow = if (mode == BarMode.Grouped) series.size.coerceAtLeast(1) else 1
    val rowHeight = maxOf(36, 18 * perRow + 14)
    val total = if (height != Dp.Unspecified) height else (rowHeight * count.coerceAtLeast(1)).dp

    Column(modifier) {
        if (series.size > 1) {
            ChartLegend(series.map { it.label }, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) })
        }
        Readout(selected?.takeIf { it < count }?.let(::read))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(total)
                .semantics { contentDescription = "Horizontal bar chart. " + List(count, ::read).joinToString(". ") }
                .stepThrough(count, selected, ::read) { selected = it }
                .chartPointer(Triple(series, mode, categories), drag = false) { p, _ ->
                    // Taps only: drags belong to the page around the chart.
                    if (count == 0) return@chartPointer
                    val next = toggled(selected, (p.y / (size.height.toFloat() / count)).toInt().coerceIn(0, count - 1), true)
                    if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    selected = next
                },
        ) {
            if (count == 0 || series.isEmpty()) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            val labelStyle = textStyle.copy(color = colors.label)
            val valueStyle = textStyle.copy(color = colors.label, fontFeatureSettings = "tnum")
            val row = size.height / count
            val widestName = labels.maxOf { measurer.measure(it, labelStyle).size.width }
            val nameWidth = minOf(widestName.toFloat(), size.width * 0.34f).toInt().coerceAtLeast(1)
            val valueWidth = series.flatMap { it.values }.plus(ends)
                .maxOfOrNull { measurer.measure(valueFormatter(it), valueStyle).size.width } ?: 0
            val gutter = 8.dp.toPx()
            // Room beside the bars for their values, on whichever sides bars run.
            val left = nameWidth + gutter + if (low < 0f) valueWidth + gutter else 0f
            val right = size.width - if (high > 0f) valueWidth + gutter else 0f
            val scale = (right - left).coerceAtLeast(1f) / (high - low)
            val zero = left - low * scale
            drawLine(colors.grid, Offset(zero, 0f), Offset(zero, size.height), 1.dp.toPx())

            for (i in 0 until count) {
                val top = row * i
                val name = measurer.measure(
                    labels[i], labelStyle.copy(textAlign = TextAlign.End), overflow = TextOverflow.Ellipsis, maxLines = 2,
                    constraints = Constraints(minWidth = nameWidth, maxWidth = nameWidth),
                )
                drawText(name, topLeft = Offset(0f, top + (row - name.size.height) / 2))
                val gap = 2.dp.toPx()
                val thick = ((row * 0.68f - gap * (perRow - 1)) / perRow).coerceIn(1f, 24.dp.toPx())
                val used = thick * perRow + gap * (perRow - 1)
                val alpha = dimmedAlpha(selected == null || selected == i, dim)
                var reach = 0f
                series.forEachIndexed { s, one ->
                    val segment = segments[s].getOrNull(i) ?: return@forEachIndexed
                    val y = top + (row - used) / 2 + if (mode == BarMode.Grouped) s * (thick + gap) else 0f
                    if (segment.start != segment.end) {
                        val a = zero + segment.start * reveal * scale
                        val b = zero + segment.end * reveal * scale
                        val outer = mode == BarMode.Grouped || segments.drop(s + 1).none { later ->
                            val n = later[i]
                            n.start != n.end && (n.end > n.start) == (segment.end > segment.start)
                        }
                        val rect = if (b >= a) {
                            Rect(a, y, if (outer) b else b - gap, y + thick)
                        } else {
                            Rect(if (outer) b else b + gap, y, a, y + thick)
                        }
                        if (rect.width > 0f) {
                            val round = CornerRadius(minOf(if (outer) thick / 2 else 4.dp.toPx(), rect.width))
                            val flat = CornerRadius(minOf(3.dp.toPx(), rect.width / 2))
                            val shape = if (b >= a) RoundRect(rect, flat, round, round, flat) else RoundRect(rect, round, flat, flat, round)
                            drawPath(Path().apply { addRoundRect(shape) }, colors.seriesColor(s, barColor(s, i).takeOrElse { one.color }).copy(alpha = alpha))
                        }
                        reach = if (segment.end >= 0f) maxOf(reach, b - zero) else reach
                    }
                    if (mode == BarMode.Grouped) {
                        val v = one.values.getOrNull(i)?.takeIf { it.isFinite() } ?: return@forEachIndexed
                        val text = measurer.measure(valueFormatter(v), valueStyle)
                        val end = zero + v * reveal * scale
                        val x = if (v >= 0f) end + gutter / 2 else end - gutter / 2 - text.size.width
                        drawText(text, topLeft = Offset(x, y + (thick - text.size.height) / 2))
                    }
                }
                if (mode == BarMode.Stacked) {
                    val sum = series.sumOf { (it.values.getOrNull(i)?.takeIf { v -> v.isFinite() && v > 0f } ?: 0f).toDouble() }.toFloat()
                    val text = measurer.measure(valueFormatter(sum), valueStyle)
                    drawText(text, topLeft = Offset(zero + reach + gutter / 2, top + (row - text.size.height) / 2))
                }
            }
        }
    }
}
