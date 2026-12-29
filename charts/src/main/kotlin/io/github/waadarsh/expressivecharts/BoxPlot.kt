package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/** A labelled distribution. Build [stats] with [BoxStats.from]. */
@Immutable
public data class BoxGroup(val label: String, val stats: BoxStats)

/** Box-and-whisker plot. Tap anywhere in a group's column to read it. */
@Composable
public fun BoxPlot(
    groups: List<BoxGroup>,
    modifier: Modifier = Modifier,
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
    val reveal by rememberReveal(groups)
    var selected by remember(groups) { mutableStateOf<Int?>(null) }
    val dim by rememberDim(selected != null)
    val plotRef = remember { PlotRef() }
    val haptics = LocalHapticFeedback.current
    val all = groups.flatMap { listOf(it.stats.whiskerLow, it.stats.whiskerHigh) + it.stats.outliers }
    val scale = niceScale(all.minOrNull() ?: 0f, all.maxOrNull() ?: 1f)
    val description = groups.joinToString(". ") {
        "${it.label}: median ${formatValue(it.stats.median)}, quartiles ${formatValue(it.stats.q1)} to ${formatValue(it.stats.q3)}"
    }

    fun read(i: Int) = groups[i].stats.let {
        "${groups[i].label}  ·  median ${formatValue(it.median)}  ·  ${formatValue(it.q1)} – ${formatValue(it.q3)}"
    }

    Column(modifier) {
        Readout(selected?.takeIf { it < groups.size }?.let(::read))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Box plot. $description" }
            .stepThrough(groups.size, selected, ::read) { selected = it }
            .chartPointer(groups) { p, isTap ->
                val r = plotRef.rect
                if (groups.isNotEmpty() && r.width > 0f) {
                    val next = toggled(selected, ((p.x - r.left) / (r.width / groups.size)).toInt().coerceIn(0, groups.lastIndex), isTap)
                    haptics.tickOnChange(selected, next)
                    selected = next
                }
            },
    ) {
        val plot = drawFrame(measurer, scale, colors, textStyle, groups.map { it.label }, slotted = true, keepAll = true)
        plotRef.rect = plot
        if (groups.isEmpty()) return@Canvas
        val slot = plot.width / groups.size
        val width = minOf(slot * 0.5f, 44.dp.toPx())
        groups.forEachIndexed { i, group ->
            val color = colors.seriesColor(0).copy(alpha = dimmedAlpha(selected == null || selected == i, dim))
            val s = group.stats
            val x = plot.left + slot * (i + 0.5f)
            // Everything unfolds from the median.
            fun y(v: Float) = scale.y(s.median + (v - s.median) * reveal, plot)
            drawLine(color, Offset(x, y(s.whiskerLow)), Offset(x, y(s.whiskerHigh)), 2.dp.toPx(), StrokeCap.Round)
            listOf(s.whiskerLow, s.whiskerHigh).forEach {
                drawLine(color, Offset(x - width / 4, y(it)), Offset(x + width / 4, y(it)), 2.dp.toPx(), StrokeCap.Round)
            }
            drawRoundRect(color, Offset(x - width / 2, y(s.q3)), Size(width, (y(s.q1) - y(s.q3)).coerceAtLeast(0f)), CornerRadius(12.dp.toPx()))
            drawLine(colors.surface, Offset(x - width / 2, y(s.median)), Offset(x + width / 2, y(s.median)), 3.dp.toPx())
            s.outliers.forEach { drawMarker(1, Offset(x, scale.y(it, plot)), 8.dp.toPx() * reveal.coerceAtLeast(0f), colors.seriesColor(1), colors.surface) }
        }
    }
    }
}
