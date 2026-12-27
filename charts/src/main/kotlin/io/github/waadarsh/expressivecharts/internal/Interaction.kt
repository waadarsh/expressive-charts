package io.github.waadarsh.expressivecharts.internal

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.ChartViewport
import kotlin.math.abs

/**
 * Pinch zooms, a sideways drag scrolls and a tap selects. The scroll bar along the bottom can be
 * dragged, or tapped to jump. A vertical drag is left alone, so a chart inside a scrolling page
 * does not trap it.
 */
internal fun Modifier.viewportPointer(
    key: Any?,
    viewport: ChartViewport,
    count: Int,
    plot: PlotRef,
    onTap: (Offset) -> Unit,
): Modifier = pointerInput(key, viewport, count) {
    awaitEachGesture {
        val down = awaitFirstDown()
        var moving = false
        // Much taller than the bar itself, so a fingertip can find it.
        val onBar = down.position.y >= size.height - 32.dp.toPx() && viewport.window(count).span < 0.999f
        var travelled = Offset.Zero
        while (true) {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            if (fingers == 0) {
                if (!moving && travelled.getDistance() <= viewConfiguration.touchSlop) {
                    val width = plot.rect.width
                    if (onBar && width > 0f) {
                        val now = viewport.window(count)
                        val target = (down.position.x - plot.rect.left) / width
                        viewport.pan(count, (target - (now.start + now.span / 2)) / now.span)
                    } else {
                        onTap(down.position)
                    }
                }
                break
            }
            val width = plot.rect.width
            val pan = event.calculatePan()
            if (!moving) {
                if (event.changes.any { it.isConsumed }) break
                travelled += pan
                val slop = viewConfiguration.touchSlop
                if (fingers > 1 || (abs(travelled.x) > slop && abs(travelled.x) > abs(travelled.y))) {
                    moving = true
                } else if (abs(travelled.y) > slop) {
                    break
                }
            }
            if (moving && width > 0f) {
                if (fingers > 1) {
                    val focus = (event.calculateCentroid().x - plot.rect.left) / width
                    viewport.zoom(count, event.calculateZoom(), focus)
                }
                // The bar follows the finger, while dragged data moves against it.
                // pan() counts in window widths.
                val delta = if (onBar && fingers == 1) pan.x / width / viewport.window(count).span else -pan.x / width
                viewport.pan(count, delta)
                event.changes.forEach { it.consume() }
            }
        }
    }
}
