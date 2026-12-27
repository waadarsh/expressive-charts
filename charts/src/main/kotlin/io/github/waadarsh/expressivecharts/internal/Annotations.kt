package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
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
        drawRoundRect(colors.series[0].copy(alpha = if (colors.surface.luminance() > 0.5f) 0.13f else 0.15f), Offset(a, plot.top), Size(b - a, plot.height), CornerRadius(12.dp.toPx()))
        val room = (b - a - 8.dp.toPx()).toInt()
        if (room > 24.dp.toPx()) {
            val text = measurer.measure(it.label, style.copy(color = colors.label), overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = room))
            drawText(text, topLeft = Offset((a + b - text.size.width) / 2, plot.top + 4.dp.toPx()))
        }
    }
}

/**
 * A note in a pill beside its value: above it where there is room, else below. A point on a line
 * gets a ring; a bar gets a dot just off its end, on the side the bar points.
 */
internal fun DrawScope.drawCallout(
    label: String,
    at: Offset,
    measurer: TextMeasurer,
    style: TextStyle,
    colors: ChartColors,
    plot: Rect,
    onBar: Boolean = false,
    downward: Boolean = false,
) {
    if (at.x < plot.left - 1f || at.x > plot.right + 1f) return
    val text = measurer.measure(label, style.copy(color = colors.surface), maxLines = 1)
    val pad = 8.dp.toPx()
    val width = text.size.width + pad * 2
    val height = text.size.height + 6.dp.toPx()
    val gap = 16.dp.toPx()
    val up = if (downward) at.y + gap + height > size.height else at.y - gap - height >= 0f
    val side = if (up) -1f else 1f
    val anchor = if (onBar) Offset(at.x, at.y + side * 6.dp.toPx()) else at
    val clear = if (onBar) 2.dp.toPx() else 8.dp.toPx()
    val top = if (up) at.y - gap - height else at.y + gap
    val x = (at.x - width / 2).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
    if (onBar) {
        drawCircle(colors.label, 2.dp.toPx(), anchor)
    } else {
        drawCircle(colors.label, clear, anchor, style = Stroke(2.dp.toPx()))
    }
    drawLine(colors.label, Offset(at.x, if (up) top + height else top), Offset(at.x, anchor.y + side * clear), 1.dp.toPx())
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
    val middle = size.height - 12.dp.toPx()
    drawRoundRect(colors.track, Offset(plot.left, middle - rail / 2), Size(plot.width, rail), CornerRadius(rail / 2))
    // Thicker than its rail, so it reads as something to grab.
    val width = (plot.width * window.span).coerceAtLeast(24.dp.toPx())
    val x = (plot.left + plot.width * window.start).coerceAtMost(plot.right - width)
    drawRoundRect(colors.series[0], Offset(x, middle - thumb / 2), Size(width, thumb), CornerRadius(thumb / 2))
}

/**
 * Draws [marks], fading them out at any edge where more data lies beyond, so a half-cut dot or
 * candle reads as scrolled away rather than broken.
 */
internal fun DrawScope.fading(
    window: Window,
    left: Float,
    right: Float,
    /** For bars and candles: how many there are, so whole ones are left solid. */
    slots: Int? = null,
    marks: DrawScope.() -> Unit,
) {
    if (window.span >= 0.999f) {
        marks()
        return
    }
    drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
    marks()
    val fade = 8.dp.toPx()
    if (window.start > 0.001f && (slots == null || cutsMark(window.start * slots))) {
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = left, endX = left + fade),
            Offset(left, 0f), Size(fade, size.height), blendMode = BlendMode.DstIn,
        )
    }
    if (window.start + window.span < 0.999f && (slots == null || cutsMark((window.start + window.span) * slots))) {
        drawRect(
            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = right - fade, endX = right),
            Offset(right - fade, 0f), Size(fade, size.height), blendMode = BlendMode.DstIn,
        )
    }
    drawContext.canvas.restore()
}
