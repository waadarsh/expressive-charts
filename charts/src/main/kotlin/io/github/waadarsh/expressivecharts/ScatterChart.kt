package io.github.waadarsh.expressivecharts

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.hypot

/** [size] is an optional third value, shown as the marker's area. */
@Immutable
public data class ScatterPoint(val x: Float, val y: Float, val size: Float? = null)

@Immutable
public data class ScatterSeries(val label: String, val points: List<ScatterPoint>, val color: Color = Color.Unspecified)

/** Scatter plot. Each series has its own marker shape. Tap near a point to read it. */
@Composable
public fun ScatterChart(
    series: List<ScatterSeries>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        if (series.size > 1) {
            LoadingChart(SkeletonKind.Scatter, modifier, height, SkeletonHeader.Key, SkeletonHeader.Readout)
        } else {
            LoadingChart(SkeletonKind.Scatter, modifier, height, SkeletonHeader.Readout)
        }
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(series)
    var selected by remember(series) { mutableStateOf<Pair<Int, Int>?>(null) }
    val hits = remember(series) { mutableMapOf<Pair<Int, Int>, Offset>() }
    val emphasis by rememberEmphasis(selected)

    val all = series.flatMap { it.points }.filter { it.x.isFinite() && it.y.isFinite() }
    val xs = niceScale(all.minOfOrNull { it.x } ?: 0f, all.maxOfOrNull { it.x } ?: 1f)
    val ys = niceScale(all.minOfOrNull { it.y } ?: 0f, all.maxOfOrNull { it.y } ?: 1f)
    val largest = all.mapNotNull { it.size?.takeIf(Float::isFinite) }.maxOrNull() ?: 0f
    val description = series.joinToString { "${it.label}: ${it.points.size} points" }

    val keys = series.flatMapIndexed { s, one -> one.points.indices.map { s to it } }
    val haptics = LocalHapticFeedback.current
    fun read(key: Pair<Int, Int>): String {
        val point = series[key.first].points[key.second]
        return "${series[key.first].label}  ·  ${formatValue(point.x)}, ${formatValue(point.y)}"
    }

    Column(modifier) {
        if (series.size > 1) {
            ChartLegend(series.map { it.label }, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) }, Modifier.padding(bottom = 8.dp))
        }
        Readout(selected?.takeIf { it in keys }?.let(::read))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Scatter plot. $description" }
                .stepThrough(keys.size, selected?.let { keys.indexOf(it) }, { read(keys[it]) }) { selected = keys[it] }
                .chartPointer(series) { p, isTap ->
                    val near = hits.entries.minByOrNull { hypot(it.value.x - p.x, it.value.y - p.y) }
                        ?.takeIf { hypot(it.value.x - p.x, it.value.y - p.y) < 32.dp.toPx() }
                    val next = toggled(selected, near?.key, isTap)
                    haptics.tickOnChange(selected, next)
                    selected = next
                },
        ) {
            val plot = drawFrame(measurer, ys, colors, textStyle, xs.ticks.map { formatValue(it) }, slotted = false)
            hits.clear()
            series.forEachIndexed { s, one ->
                one.points.forEachIndexed { i, pt ->
                    if (!pt.x.isFinite() || !pt.y.isFinite()) return@forEachIndexed
                    val at = Offset(plot.left + xs.fraction(pt.x) * plot.width, ys.y(pt.y, plot))
                    hits[s to i] = at
                    val grow = if (selected == s to i) 1f + 0.6f * emphasis else 1f
                    val base = pt.size?.takeIf { it.isFinite() && largest > 0f }
                        ?.let { 7f + 13f * kotlin.math.sqrt((it / largest).coerceIn(0f, 1f)) } ?: 10f
                    drawMarker(s, at, base.dp.toPx() * grow * reveal.coerceAtLeast(0f), colors.seriesColor(s, one.color), colors.surface, ring = 5.dp.toPx())
                }
            }
        }
    }
}
