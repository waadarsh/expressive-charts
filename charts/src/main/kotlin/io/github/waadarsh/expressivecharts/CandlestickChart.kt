package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.clipRect
import io.github.waadarsh.expressivecharts.internal.*

/** Prices for one period. */
@Immutable
public data class Candle(val label: String, val open: Float, val high: Float, val low: Float, val close: Float)

/**
 * Candlestick chart. Rising periods are outlined and falling ones filled, so direction
 * does not depend on colour. Tap a candle to read it.
 *
 * @param viewport pinch to zoom and drag to scroll; the price axis follows what is on screen.
 */
@Composable
public fun CandlestickChart(
    candles: List<Candle>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    height: Dp = ExpressiveChartDefaults.Height,
    viewport: ChartViewport? = null,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Bars, modifier, height, SkeletonHeader.Readout)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(candles)
    var selected by remember(candles) { mutableStateOf<Int?>(null) }
    val plotRef = remember { PlotRef() }
    val dim by rememberDim(selected != null)
    val haptics = LocalHapticFeedback.current
    val valid = candles.filter { listOf(it.open, it.high, it.low, it.close).all(Float::isFinite) }
        val description = valid.joinToString(". ") {
        "${it.label}: open ${formatValue(it.open)}, close ${formatValue(it.close)}"
    }

    fun read(i: Int) = valid[i].let {
        "${it.label}  ·  O ${formatValue(it.open)}  H ${formatValue(it.high)}  L ${formatValue(it.low)}  C ${formatValue(it.close)}"
    }

    fun shown() = viewport?.window(valid.size) ?: Window()
    fun select(p: Offset, isTap: Boolean) {
        val r = plotRef.rect
        if (valid.isEmpty() || r.width <= 0f) return
        val window = shown()
        val next = toggled(selected, ((window.start + (p.x - r.left) / r.width * window.span) * valid.size).toInt().coerceIn(0, valid.lastIndex), isTap)
        haptics.tickOnChange(selected, next)
        selected = next
    }

    Column(modifier) {
        Readout(selected?.takeIf { it < valid.size }?.let(::read))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Candlestick chart. $description" }
            .stepThrough(valid.size, selected, ::read) { selected = it }
            .then(
                if (viewport == null) {
                    Modifier.chartPointer(candles) { p, isTap -> select(p, isTap) }
                } else {
                    Modifier.viewportPointer(candles, viewport, valid.size, plotRef) { select(it, true) }
                },
            ),
    ) {
        val window = shown()
        val from = (window.start * valid.size).toInt().coerceIn(0, (valid.size - 1).coerceAtLeast(0))
        val to = kotlin.math.ceil((window.start + window.span) * valid.size).toInt().coerceIn(from, valid.size)
        val visible = valid.subList(from.coerceAtMost(to), to)
        val scale = niceScale(visible.minOfOrNull { it.low } ?: 0f, visible.maxOfOrNull { it.high } ?: 1f, ticksFor(height.value))
        val ticks = if (viewport == null) {
            null
        } else {
            valid.indices.map { window.place((it + 0.5f) / valid.size) to valid[it].label }.filter { it.first in 0f..1f }
        }
        val plot = drawFrame(
            measurer, scale, colors, textStyle, valid.map { it.label }, slotted = true, xTicks = ticks,
            footer = if (viewport == null) 0f else 24.dp.toPx(),
        )
        plotRef.rect = plot
        if (valid.isEmpty()) return@Canvas
        val slot = plot.width / valid.size / window.span
        val width = minOf(slot * 0.66f, 24.dp.toPx())
        fading(window, plot.left, plot.right, valid.size) {
        clipRect(plot.left, 0f, plot.right, size.height) {
        valid.forEachIndexed { i, c ->
            val x = plot.left + slot * (i + 0.5f - window.start * valid.size)
            if (x + width < plot.left || x - width > plot.right) return@forEachIndexed
            val rising = c.close >= c.open
            val color = (if (rising) colors.positive else colors.negative)
                .copy(alpha = dimmedAlpha(selected == null || selected == i, dim))
            val mid = (c.open + c.close) / 2
            fun y(v: Float) = scale.y(mid + (v - mid) * reveal, plot)
            val top = y(maxOf(c.open, c.close))
            val bottom = y(minOf(c.open, c.close)).coerceAtLeast(top + 2.dp.toPx())
            drawLine(color, Offset(x, y(c.high)), Offset(x, top), 2.dp.toPx(), StrokeCap.Round)
            drawLine(color, Offset(x, bottom), Offset(x, y(c.low)), 2.dp.toPx(), StrokeCap.Round)
            val radius = CornerRadius(minOf(width / 3, (bottom - top) / 2))
            val style = if (rising) Stroke(2.dp.toPx()) else androidx.compose.ui.graphics.drawscope.Fill
            drawRoundRect(color, Offset(x - width / 2, top), Size(width, bottom - top), radius, style)
        }
        }
        }
        drawWindow(window, plot, colors)
    }
    }
}
