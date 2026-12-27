package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import io.github.waadarsh.expressivecharts.Goal
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlin.math.sqrt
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
    /** Categories name their marks, so wrap or slant them rather than skip any. */
    keepAll: Boolean = false,
    format: (Float) -> String = ::formatValue,
    /** Labels at fractions of the width, for a numeric x axis. Replaces [xLabels]. */
    xTicks: List<Pair<Float, String>>? = null,
    /** A second y axis on the right, sharing the grid lines. */
    secondary: Pair<AxisScale, (Float) -> String>? = null,
    /** Space kept free under the labels. */
    footer: Float = 0f,
    /** Ties each y axis to its series when there are two. */
    axisColor: Color = Color.Unspecified,
    secondaryColor: Color = Color.Unspecified,
    /** Alternate long category names between two rows before slanting them. */
    stagger: Boolean = false,
): Rect {
    val labelStyle = style.copy(color = colors.label)
    val yLabels = scale.ticks.map { measurer.measure(format(it), labelStyle.copy(color = axisColor.takeOrElse { colors.label })) }
    val left = yLabels.maxOf { it.size.width } + 8.dp.toPx()
    val secondLabels = secondary?.let { (s, f) -> s.ticks.map { measurer.measure(f(it), labelStyle.copy(color = secondaryColor.takeOrElse { colors.label })) } }
    val right = size.width - 8.dp.toPx() - (secondLabels?.maxOf { it.size.width } ?: 0)
    val line = measurer.measure("0", labelStyle).size.height
    val categories = if (keepAll && slotted && xTicks == null) fitCategories(measurer, labelStyle, xLabels, left, right, stagger) else null
    val xHeight = when {
        categories != null -> categories.height + 8.dp.toPx()
        xLabels.isEmpty() && xTicks.isNullOrEmpty() -> 0f
        else -> line + 8.dp.toPx()
    }
    val plot = Rect(left, 8.dp.toPx(), right, size.height - xHeight - 4.dp.toPx() - footer)

    scale.ticks.forEachIndexed { i, tick ->
        val y = plot.bottom - scale.fraction(tick) * plot.height
        drawLine(colors.grid, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
        val label = yLabels[i]
        drawText(label, topLeft = Offset(left - 8.dp.toPx() - label.size.width, y - label.size.height / 2))
        secondLabels?.getOrNull(i)?.let { drawText(it, topLeft = Offset(plot.right + 8.dp.toPx(), y - it.size.height / 2)) }
    }

    if (categories != null) {
        val slot = plot.width / xLabels.size
        categories.labels.forEachIndexed { i, label ->
            val x = plot.left + slot * (i + 0.5f)
            val top = plot.bottom + 8.dp.toPx()
            if (categories.slanted) {
                // Each label ends under its own slot and runs down to the left.
                val pivot = Offset(x, top)
                rotate(-45f, pivot) { drawText(label, topLeft = Offset(x - label.size.width, top - label.size.height / 2)) }
            } else {
                val row = if (categories.staggered && i % 2 == 1) label.size.height + 4.dp.toPx() else 0f
                val start = (x - label.size.width / 2).coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
                drawText(label, topLeft = Offset(start, top + row))
            }
        }
    } else if (xTicks != null) {
        var free = 0f
        xTicks.forEach { (fraction, text) ->
            val label = measurer.measure(text, labelStyle)
            val start = (plot.left + plot.width * fraction - label.size.width / 2)
                .coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
            if (start >= free) {
                drawText(label, topLeft = Offset(start, plot.bottom + 8.dp.toPx()))
                free = start + label.size.width + 8.dp.toPx()
            }
        }
    } else if (xLabels.isNotEmpty()) {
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

private class CategoryLabels(
    val labels: List<TextLayoutResult>,
    val slanted: Boolean,
    val height: Float,
    val staggered: Boolean = false,
)

/**
 * How to keep every category name: wrapped onto up to three lines if each word fits its slot, otherwise
 * slanted. Null when plain one-line labels already fit, or when slots are too thin even to slant.
 */
private fun DrawScope.fitCategories(
    measurer: TextMeasurer,
    style: TextStyle,
    names: List<String>,
    left: Float,
    right: Float,
    stagger: Boolean,
): CategoryLabels? {
    if (names.isEmpty()) return null
    val slot = (right - left) / names.size
    val room = (slot - 4.dp.toPx()).toInt()
    val single = names.map { measurer.measure(it, style, maxLines = 1) }
    if (single.all { it.size.width <= room }) return null
    val line = single.first().size.height

    val wordsFit = room > 0 && names.all { name -> name.split(' ').all { measurer.measure(it, style).size.width <= room } }
    if (wordsFit) {
        val wrapped = names.map {
            measurer.measure(it, style.copy(textAlign = TextAlign.Center), maxLines = 3, constraints = Constraints(maxWidth = room))
        }
        if (wrapped.none { it.hasVisualOverflow }) return CategoryLabels(wrapped, false, wrapped.maxOf { it.size.height }.toFloat())
    }

    // Each row only has to clear the names two slots away.
    if (stagger && single.all { it.size.width <= slot * 2 - 4.dp.toPx() }) {
        return CategoryLabels(single, false, line * 2f + 4.dp.toPx(), staggered = true)
    }

    if (slot < line * 1.4f) return null
    val diagonal = sqrt(2f)
    // Slanted neighbours sit slot / sqrt(2) apart, which may leave room for a second line.
    val lines = if (slot >= line * 2 * diagonal) 2 else 1
    val slanted = names.mapIndexed { i, name ->
        // The first labels have less space before they would leave the canvas.
        val available = (left + slot * (i + 0.5f)) * diagonal - line * lines
        val width = minOf(104.dp.toPx(), available).toInt().coerceAtLeast(line)
        val limit = Constraints(maxWidth = width)
        val one = measurer.measure(name, style, softWrap = false, maxLines = 1, constraints = limit)
        if (!one.hasVisualOverflow) {
            measurer.measure(name, style, softWrap = false, maxLines = 1)
        } else {
            measurer.measure(name, style.copy(textAlign = TextAlign.End), overflow = TextOverflow.Ellipsis, softWrap = lines > 1, maxLines = lines, constraints = limit)
        }
    }
    return CategoryLabels(slanted, true, slanted.maxOf { it.size.width + it.size.height } / diagonal)
}

internal fun AxisScale.y(value: Float, plot: Rect): Float = plot.bottom - fraction(value) * plot.height

internal fun DrawScope.drawGoal(goal: Goal, scale: AxisScale, plot: Rect, colors: ChartColors) {
    val y = scale.y(goal.value, plot)
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    drawLine(colors.label, Offset(plot.left, y), Offset(plot.right, y), 1.5.dp.toPx(), pathEffect = dash)
}

internal fun DrawScope.drawEmpty(measurer: TextMeasurer, colors: ChartColors, style: TextStyle) {
    val text = measurer.measure("No data", style.copy(color = colors.label))
    drawText(text, topLeft = Offset((size.width - text.size.width) / 2, (size.height - text.size.height) / 2))
}
