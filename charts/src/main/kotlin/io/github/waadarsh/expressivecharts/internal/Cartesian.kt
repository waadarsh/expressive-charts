package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import io.github.waadarsh.expressivecharts.Goal
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.ChartColors

/** Draws horizontal grid lines and y labels, returns the plot area. Shared by all x/y charts. */
internal fun DrawScope.drawFrame(
    measurer: TextMeasurer,
    scale: AxisScale,
    colors: ChartColors,
    style: TextStyle,
    xLabels: List<String>,
    /** True when labels sit in the middle of equal slots (bars), false when on points (lines). */
    slotted: Boolean,
): Rect {
    val labelStyle = style.copy(color = colors.label)
    val yLabels = scale.ticks.map { measurer.measure(formatValue(it), labelStyle) }
    val left = yLabels.maxOf { it.size.width } + 8.dp.toPx()
    val xHeight = if (xLabels.isEmpty()) 0f else measurer.measure("0", labelStyle).size.height + 8.dp.toPx()
    val plot = Rect(left, 8.dp.toPx(), size.width - 8.dp.toPx(), size.height - xHeight - 4.dp.toPx())

    scale.ticks.forEachIndexed { i, tick ->
        val y = plot.bottom - scale.fraction(tick) * plot.height
        drawLine(colors.grid, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
        val label = yLabels[i]
        drawText(label, topLeft = Offset(left - 8.dp.toPx() - label.size.width, y - label.size.height / 2))
    }

    if (xLabels.isNotEmpty()) {
        val layouts = xLabels.map { measurer.measure(it, labelStyle) }
        val spacing = plot.width / (if (slotted) xLabels.size else (xLabels.size - 1).coerceAtLeast(1))
        val widest = layouts.maxOf { it.size.width } + 8.dp.toPx()
        val every = kotlin.math.ceil(widest / spacing).toInt().coerceAtLeast(1)
        layouts.forEachIndexed { i, label ->
            if (i % every != 0) return@forEachIndexed
            val x = if (slotted) plot.left + spacing * (i + 0.5f) else plot.left + spacing * i
            val start = (x - label.size.width / 2).coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
            drawText(label, topLeft = Offset(start, plot.bottom + 8.dp.toPx()))
        }
    }
    return plot
}

internal fun AxisScale.y(value: Float, plot: Rect): Float = plot.bottom - fraction(value) * plot.height

internal fun DrawScope.drawGoal(measurer: TextMeasurer, goal: Goal, scale: AxisScale, plot: Rect, colors: ChartColors, style: TextStyle) {
    val y = scale.y(goal.value, plot)
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    drawLine(colors.label, Offset(plot.left, y), Offset(plot.right, y), 1.5.dp.toPx(), pathEffect = dash)
    if (goal.label.isNotEmpty()) {
        val text = measurer.measure(goal.label, style.copy(color = colors.label))
        val at = Offset(plot.right - text.size.width - 6.dp.toPx(), (y - text.size.height - 6.dp.toPx()).coerceAtLeast(0f))
        // A pill keeps the label readable where it crosses a bar or line.
        drawRoundRect(
            colors.surface,
            Offset(at.x - 6.dp.toPx(), at.y - 2.dp.toPx()),
            Size(text.size.width + 12.dp.toPx(), text.size.height + 4.dp.toPx()),
            CornerRadius(8.dp.toPx()),
        )
        drawText(text, topLeft = at)
    }
}

internal fun DrawScope.drawEmpty(measurer: TextMeasurer, colors: ChartColors, style: TextStyle) {
    val text = measurer.measure("No data", style.copy(color = colors.label))
    drawText(text, topLeft = Offset((size.width - text.size.width) / 2, (size.height - text.size.height) / 2))
}
