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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/** How several series share a category. */
public enum class BarMode { Grouped, Stacked }

/**
 * Vertical bar chart for one or many series. Negative values hang below zero.
 * Tap a category to read its values.
 *
 * @param categories one label per bar or group.
 */
@Composable
public fun BarChart(
    series: List<ChartSeries>,
    categories: List<String>,
    modifier: Modifier = Modifier,
    mode: BarMode = BarMode.Grouped,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
) {
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(series to mode)
    var selected by remember(series, mode) { mutableStateOf<Int?>(null) }
    val plotRef = remember { PlotRef() }

    val count = maxOf(categories.size, series.maxOfOrNull { it.values.size } ?: 0)
    val segments = if (mode == BarMode.Stacked) {
        stack(series.map { it.values })
    } else {
        series.map { s -> List(count) { Segment(0f, s.values.getOrNull(it)?.takeIf { v -> v.isFinite() } ?: 0f) } }
    }
    val ends = segments.flatten().map { it.end }
    val scale = niceScale(minOf(0f, ends.minOrNull() ?: 0f), maxOf(0f, ends.maxOrNull() ?: 1f))
    val labels = List(count) { categories.getOrNull(it) ?: "${it + 1}" }
    val description = series.joinToString(". ") { s ->
        "${s.label}: " + s.values.mapIndexed { i, v -> "${labels[i]} ${formatValue(v)}" }.joinToString()
    }

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(ExpressiveChartDefaults.Height)
                .semantics { contentDescription = "Bar chart. $description" }
                .chartPointer(Triple(series, mode, categories)) { p, isTap ->
                    val r = plotRef.rect
                    if (count > 0 && r.width > 0f) {
                        val hit = ((p.x - r.left) / (r.width / count)).toInt().coerceIn(0, count - 1)
                        selected = toggled(selected, hit, isTap)
                    }
                },
        ) {
            val plot = drawFrame(measurer, scale, colors, textStyle, labels, slotted = true)
            plotRef.rect = plot
            if (count == 0 || series.isEmpty()) return@Canvas
            val slot = plot.width / count
            val gap = 2.dp.toPx()
            val group = slot * 0.68f
            val perSlot = if (mode == BarMode.Grouped) series.size else 1
            val barWidth = ((group - gap * (perSlot - 1)) / perSlot).coerceIn(1f, 40.dp.toPx())
            val used = barWidth * perSlot + gap * (perSlot - 1)

            for (i in 0 until count) {
                val left = plot.left + slot * i + (slot - used) / 2f
                val alpha = if (selected == null || selected == i) 1f else 0.4f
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
                        Rect(x, if (outer) b else b + gap, x + barWidth, a)
                    } else {
                        Rect(x, a, x + barWidth, if (outer) b else b - gap)
                    }
                    drawBar(rect, colors.seriesColor(s, one.color).copy(alpha = alpha), up, if (outer) 12.dp.toPx() else 4.dp.toPx(), 4.dp.toPx())
                }
            }

            selected?.takeIf { it < count }?.let { i ->
                val rows = series.mapNotNull { s -> s.values.getOrNull(i)?.let { "${s.label}  ${formatValue(it)}" } }
                val top = segments.mapNotNull { it.getOrNull(i)?.end }.maxOfOrNull { maxOf(it, 0f) } ?: 0f
                drawTooltip(measurer, (listOf(labels[i]) + rows).joinToString("\n"), Offset(plot.left + slot * (i + 0.5f), scale.y(top, plot)), colors, textStyle)
            }
        }
        if (series.size > 1) {
            ChartLegend(series.map { it.label }, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) }, Modifier.padding(top = 8.dp))
        }
    }
}
