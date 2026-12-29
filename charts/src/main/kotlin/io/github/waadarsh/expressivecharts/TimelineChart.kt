package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/** A span from [start] to [end] on the row named [lane]. */
@Immutable
public data class TimelineSpan(val lane: String, val start: Float, val end: Float, val color: Color = Color.Unspecified)

/**
 * Gantt-style timeline: one row per lane, in order of first appearance.
 *
 * @param formatTick turns an axis position into a label, for example an hour into "09:00".
 */
@Composable
public fun TimelineChart(
    spans: List<TimelineSpan>,
    modifier: Modifier = Modifier,
    formatTick: (Float) -> String = ::formatValue,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Rows, modifier, height)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(spans)
    val valid = spans.filter { it.start.isFinite() && it.end.isFinite() && it.end >= it.start }
    val lanes = valid.map { it.lane }.distinct()
    val scale = niceScale(valid.minOfOrNull { it.start } ?: 0f, valid.maxOfOrNull { it.end } ?: 1f, targetTicks = 5)
    val description = valid.joinToString { "${it.lane} from ${formatTick(it.start)} to ${formatTick(it.end)}" }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Timeline. $description" },
    ) {
        if (lanes.isEmpty()) return@Canvas
        val style = textStyle.copy(color = colors.label)
        val names = lanes.map { measurer.measure(it, style) }
        val left = names.maxOf { it.size.width } + 8.dp.toPx()
        val right = size.width - 16.dp.toPx()
        val bottom = size.height - measurer.measure("0", style).size.height - 8.dp.toPx()
        val row = bottom / lanes.size
        val barHeight = minOf(row * 0.6f, 24.dp.toPx())
        fun x(v: Float) = left + scale.fraction(v) * (right - left)

        var lastEnd = -1f
        scale.ticks.forEach { tick ->
            drawLine(colors.grid, Offset(x(tick), 0f), Offset(x(tick), bottom), 1.dp.toPx())
            val label = measurer.measure(formatTick(tick), style)
            val at = (x(tick) - label.size.width / 2).coerceIn(0f, size.width - label.size.width)
            if (at > lastEnd) {
                drawText(label, topLeft = Offset(at, bottom + 8.dp.toPx()))
                lastEnd = at + label.size.width + 4.dp.toPx()
            }
        }
        // A faint guide per row ties short spans to their lane.
        for (i in lanes.indices) {
            val y = row * i + row / 2
            drawLine(colors.grid.copy(alpha = 0.35f), Offset(left, y), Offset(right, y), 1.dp.toPx())
        }
        names.forEachIndexed { i, name -> drawText(name, topLeft = Offset(0f, row * i + (row - name.size.height) / 2)) }
        valid.forEach { span ->
            val lane = lanes.indexOf(span.lane)
            val width = (x(span.end) - x(span.start)) * reveal.coerceAtLeast(0f)
            drawRoundRect(
                colors.seriesColor(lane, span.color),
                Offset(x(span.start), row * lane + (row - barHeight) / 2),
                Size(width.coerceAtLeast(2.dp.toPx()), barHeight),
                CornerRadius(barHeight / 2),
            )
        }
    }
}
