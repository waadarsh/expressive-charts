package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.drawText
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/** Histogram of [values] in about [binCount] equal-width bins with round edges. Tap a bin to read its count. */
@Composable
public fun Histogram(
    values: List<Float>,
    modifier: Modifier = Modifier,
    binCount: Int = 8,
    showMean: Boolean = true,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Bars, modifier, height, SkeletonHeader.Readout)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val bins = remember(values, binCount) { histogramBins(values, binCount) }
    val reveal by rememberReveal(bins)
    var selected by remember(bins) { mutableStateOf<Int?>(null) }
    val plotRef = remember { PlotRef() }
    val emphasis by rememberEmphasis(selected)
    val dim by rememberDim(selected != null)
    val haptics = LocalHapticFeedback.current
    val mean = remember(values) { values.filter { it.isFinite() }.let { if (it.isEmpty()) null else it.average().toFloat() } }
    val scale = niceScale(0f, bins.maxOfOrNull { it.count }?.toFloat() ?: 1f)
    val edges = if (bins.isEmpty()) emptyList() else bins.map { formatValue(it.from) } + formatValue(bins.last().to)
    val description = bins.joinToString { "${formatValue(it.from)} to ${formatValue(it.to)}: ${it.count}" }

    fun read(i: Int) = "${formatValue(bins[i].from)} – ${formatValue(bins[i].to)}  ·  ${bins[i].count}"

    Column(modifier) {
        Readout(selected?.takeIf { it < bins.size }?.let(::read))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Histogram. $description" }
            .stepThrough(bins.size, selected, ::read) { selected = it }
            .chartPointer(bins) { p, isTap ->
                val r = plotRef.rect
                if (bins.isNotEmpty() && r.width > 0f) {
                    val next = toggled(selected, ((p.x - r.left) / (r.width / bins.size)).toInt().coerceIn(0, bins.lastIndex), isTap)
                    haptics.tickOnChange(selected, next)
                    selected = next
                }
            },
    ) {
        val plot = drawFrame(measurer, scale, colors, textStyle, edges, slotted = false)
        plotRef.rect = plot
        if (bins.isEmpty()) return@Canvas
        val slot = plot.width / bins.size
        bins.forEachIndexed { i, bin ->
            val left = plot.left + slot * i
            val color = colors.seriesColor(0).copy(alpha = dimmedAlpha(selected == null || selected == i, dim))
            val pop = if (selected == i) emphasis else 0f
            val rect = Rect(left + 1.dp.toPx(), scale.y(bin.count * reveal, plot), left + slot - 1.dp.toPx(), plot.bottom)
            drawBar(rect, color, true, (6 + 8 * pop).dp.toPx(), 2.dp.toPx())
        }
        if (showMean && mean != null) {
            val lo = bins.first().from
            val x = plot.left + (mean - lo) / (bins.last().to - lo) * plot.width
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            drawLine(colors.seriesColor(1), Offset(x, plot.top), Offset(x, plot.bottom), 2.dp.toPx(), pathEffect = dash)
            val label = measurer.measure("Mean ${formatValue(mean)}", textStyle.copy(color = colors.label))
            drawText(label, topLeft = Offset((x + 6.dp.toPx()).coerceAtMost(plot.right - label.size.width), plot.top))
        }
    }
    }
}
