package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.ChartAnnotation
import io.github.waadarsh.expressivecharts.ChartColors

/** Shaded spans, drawn behind the marks. [left] and [right] give the edges of an item. */
internal fun DrawScope.drawRanges(
    annotations: List<ChartAnnotation>,
    measurer: TextMeasurer,
    style: TextStyle,
    colors: ChartColors,
    plot: Rect,
    left: (Int) -> Float,
    right: (Int) -> Float,
) {
    annotations.filterIsInstance<ChartAnnotation.Range>().forEach {
        val a = left(minOf(it.from, it.to)).coerceIn(plot.left, plot.right)
        val b = right(maxOf(it.from, it.to)).coerceIn(plot.left, plot.right)
        if (b - a < 1f) return@forEach
        drawRoundRect(colors.track.copy(alpha = 0.55f), Offset(a, plot.top), Size(b - a, plot.height), CornerRadius(12.dp.toPx()))
        val room = (b - a - 8.dp.toPx()).toInt()
        if (room > 24.dp.toPx()) {
            val text = measurer.measure(it.label, style.copy(color = colors.label), overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = room))
            drawText(text, topLeft = Offset((a + b - text.size.width) / 2, plot.top + 4.dp.toPx()))
        }
    }
}

/** A ring on the value and its note in a pill, above it where there is room, else below. */
internal fun DrawScope.drawCallout(label: String, at: Offset, measurer: TextMeasurer, style: TextStyle, colors: ChartColors, plot: Rect) {
    if (at.x < plot.left - 1f || at.x > plot.right + 1f) return
    val text = measurer.measure(label, style.copy(color = colors.surface), maxLines = 1)
    val pad = 8.dp.toPx()
    val width = text.size.width + pad * 2
    val height = text.size.height + 6.dp.toPx()
    val above = at.y - height - 12.dp.toPx()
    val top = if (above >= 0f) above else at.y + 12.dp.toPx()
    val x = (at.x - width / 2).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
    drawCircle(colors.label, 8.dp.toPx(), at, style = Stroke(2.dp.toPx()))
    drawLine(colors.label, Offset(at.x, if (above >= 0f) top + height else top), Offset(at.x, at.y + if (above >= 0f) -8.dp.toPx() else 8.dp.toPx()), 1.dp.toPx())
    drawRoundRect(colors.label, Offset(x, top), Size(width, height), CornerRadius(height / 2))
    drawText(text, topLeft = Offset(x + pad, top + 3.dp.toPx()))
}

/** For the screen reader summary. */
internal fun describe(annotations: List<ChartAnnotation>, name: (Int) -> String): String = annotations.joinToString("") {
    when (it) {
        is ChartAnnotation.Point -> ". Note at ${name(it.index)}: ${it.label}"
        is ChartAnnotation.Range -> ". ${it.label} from ${name(it.from)} to ${name(it.to)}"
    }
}

/** A thin track under a scrollable plot showing which part is on screen. */
internal fun DrawScope.drawWindow(window: Window, plot: Rect, colors: ChartColors) {
    if (window.span >= 0.999f) return
    val rail = 4.dp.toPx()
    val thumb = 10.dp.toPx()
    val middle = size.height - thumb / 2
    drawRoundRect(colors.track, Offset(plot.left, middle - rail / 2), Size(plot.width, rail), CornerRadius(rail / 2))
    // Thicker than its rail, so it reads as something to grab.
    val width = (plot.width * window.span).coerceAtLeast(24.dp.toPx())
    val x = (plot.left + plot.width * window.start).coerceAtMost(plot.right - width)
    drawRoundRect(colors.series[0], Offset(x, middle - thumb / 2), Size(width, thumb), CornerRadius(thumb / 2))
}
