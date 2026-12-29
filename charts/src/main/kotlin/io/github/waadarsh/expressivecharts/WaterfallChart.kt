package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/** One step: a change to the running total, or with [isTotal] the total so far ([value] is ignored). */
@Immutable
public data class WaterfallStep(val label: String, val value: Float = 0f, val isTotal: Boolean = false)

/**
 * How a total builds up. Rises and falls differ by colour, by sign and by direction.
 * Tap a bar to read it.
 */
@Composable
public fun WaterfallChart(
    steps: List<WaterfallStep>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Bars, modifier, height, SkeletonHeader.Readout)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(steps)
    var selected by remember(steps) { mutableStateOf<Int?>(null) }
    val dim by rememberDim(selected != null)
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }

    val bars = waterfall(steps.map { it.value }, steps.map { it.isTotal })
    val ends = bars.flatMap { listOf(it.from, it.to) }
    val low = minOf(0f, ends.minOrNull() ?: 0f)
    val high = maxOf(0f, ends.maxOrNull() ?: 1f)
    // Room for the value above the tallest bar.
    val scale = niceScale(low, high + (high - low) * 0.12f, ticksFor(height.value))
    fun signed(i: Int): String {
        val b = bars[i]
        if (b.total) return valueFormatter(b.to)
        val change = b.to - b.from
        return (if (change > 0f) "+" else "") + valueFormatter(change)
    }
    fun read(i: Int) = "${steps[i].label}  ·  ${signed(i)}" + if (bars[i].total) "" else "  →  ${valueFormatter(bars[i].to)}"

    Column(modifier) {
        Readout(selected?.takeIf { it < steps.size }?.let(::read))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Waterfall chart. " + List(steps.size, ::read).joinToString(". ") }
                .stepThrough(steps.size, selected, ::read) { selected = it }
                .chartPointer(steps) { p, isTap ->
                    val r = plotRef.rect
                    if (steps.isEmpty() || r.width <= 0f) return@chartPointer
                    val next = toggled(selected, ((p.x - r.left) / (r.width / steps.size)).toInt().coerceIn(0, steps.lastIndex), isTap)
                    haptics.tickOnChange(selected, next)
                    selected = next
                },
        ) {
            val plot = drawFrame(measurer, scale, colors, textStyle, steps.map { it.label }, slotted = true, keepAll = true, format = valueFormatter, stagger = true)
            plotRef.rect = plot
            if (steps.isEmpty()) {
                drawEmpty(measurer, colors, textStyle)
                return@Canvas
            }
            val slot = plot.width / steps.size
            val width = minOf(slot * 0.68f, 40.dp.toPx())
            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
            bars.forEachIndexed { i, bar ->
                val x = plot.left + slot * (i + 0.5f)
                // Each bar grows from where it starts.
                val end = bar.from + (bar.to - bar.from) * reveal
                val a = scale.y(bar.from, plot)
                val b = scale.y(end, plot)
                val color = when {
                    bar.total -> colors.series[1.mod(colors.series.size)]
                    bar.to >= bar.from -> colors.positive
                    else -> colors.negative
                }.copy(alpha = dimmedAlpha(selected == null || selected == i, dim))
                val rect = Rect(x - width / 2, minOf(a, b), x + width / 2, maxOf(a, b).coerceAtLeast(minOf(a, b) + 2.dp.toPx()))
                drawBar(rect, color, b <= a, 8.dp.toPx(), 4.dp.toPx())
                if (i < bars.lastIndex) {
                    val level = scale.y(bar.to, plot)
                    drawLine(colors.label, Offset(x + width / 2, level), Offset(x + slot - width / 2, level), 1.dp.toPx(), pathEffect = dash)
                }
                val text = measurer.measure(signed(i), textStyle.copy(color = colors.label))
                if (text.size.width <= slot) {
                    drawText(text, topLeft = Offset(x - text.size.width / 2, rect.top - text.size.height - 2.dp.toPx()))
                }
            }
        }
    }
}
