package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

/** A bar rounded at its data end and nearly square where it meets the baseline. */
internal fun DrawScope.drawBar(rect: Rect, color: Color, dataEndUp: Boolean, endRadius: Float, baseRadius: Float) {
    if (rect.width <= 0f || rect.height <= 0f) return
    val end = CornerRadius(minOf(endRadius, rect.width / 2f, rect.height))
    val base = CornerRadius(minOf(baseRadius, rect.width / 2f, rect.height / 2f))
    val top = if (dataEndUp) end else base
    val bottom = if (dataEndUp) base else end
    drawPath(Path().apply { addRoundRect(RoundRect(rect, top, top, bottom, bottom)) }, color)
}
