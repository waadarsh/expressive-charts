package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

/** Histogram of [values] in [binCount] equal-width bins. Tap a bin to read its count. */
@Composable
public fun Histogram(
    values: List<Float>,
    modifier: Modifier = Modifier,
    binCount: Int = 8,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
) {
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val bins = remember(values, binCount) { histogramBins(values, binCount) }
    val reveal by rememberReveal(bins)
    var selected by remember(bins) { mutableStateOf<Int?>(null) }
    val plotRef = remember { PlotRef() }
    val scale = niceScale(0f, bins.maxOfOrNull { it.count }?.toFloat() ?: 1f)
    val edges = if (bins.isEmpty()) emptyList() else bins.map { formatValue(it.from) } + formatValue(bins.last().to)
    val description = bins.joinToString { "${formatValue(it.from)} to ${formatValue(it.to)}: ${it.count}" }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(ExpressiveChartDefaults.Height)
            .semantics { contentDescription = "Histogram. $description" }
            .chartPointer(bins) { p, isTap ->
                val r = plotRef.rect
                if (bins.isNotEmpty() && r.width > 0f) {
                    selected = toggled(selected, ((p.x - r.left) / (r.width / bins.size)).toInt().coerceIn(0, bins.lastIndex), isTap)
                }
            },
    ) {
        val plot = drawFrame(measurer, scale, colors, textStyle, edges, slotted = false)
        plotRef.rect = plot
        if (bins.isEmpty()) return@Canvas
        val slot = plot.width / bins.size
        bins.forEachIndexed { i, bin ->
            val left = plot.left + slot * i
            val color = colors.seriesColor(0).copy(alpha = if (selected == null || selected == i) 1f else 0.4f)
            val rect = Rect(left + 1.dp.toPx(), scale.y(bin.count * reveal, plot), left + slot - 1.dp.toPx(), plot.bottom)
            drawBar(rect, color, true, 10.dp.toPx(), 2.dp.toPx())
        }
        selected?.takeIf { it < bins.size }?.let { i ->
            val bin = bins[i]
            drawTooltip(measurer, "${formatValue(bin.from)} – ${formatValue(bin.to)}\n${bin.count}", Offset(plot.left + slot * (i + 0.5f), scale.y(bin.count.toFloat(), plot)), colors, textStyle)
        }
    }
}
