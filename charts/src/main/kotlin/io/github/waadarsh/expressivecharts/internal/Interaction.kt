package io.github.waadarsh.expressivecharts.internal

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import io.github.waadarsh.expressivecharts.ChartViewport
import kotlin.math.abs

/**
 * Pinch zooms, a sideways drag scrolls and a tap selects. A vertical drag is left alone, so a
 * chart inside a scrolling page does not trap it.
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
        var travelled = Offset.Zero
        while (true) {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            if (fingers == 0) {
                if (!moving && travelled.getDistance() <= viewConfiguration.touchSlop) onTap(down.position)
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
                viewport.pan(count, -pan.x / width)
                event.changes.forEach { it.consume() }
            }
        }
    }
}
