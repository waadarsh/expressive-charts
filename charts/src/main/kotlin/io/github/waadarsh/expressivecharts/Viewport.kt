package io.github.waadarsh.expressivecharts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.waadarsh.expressivecharts.internal.Window
import io.github.waadarsh.expressivecharts.internal.panned
import io.github.waadarsh.expressivecharts.internal.window
import io.github.waadarsh.expressivecharts.internal.zoomed

/**
 * Which part of a long series is on screen. Give one to a chart to let people pinch to zoom
 * and drag sideways to scroll; a tap still selects.
 *
 * @param visibleItems how many points or categories to show at first; null shows them all.
 * @param startAtEnd open on the latest data rather than the earliest.
 */
@Stable
public class ChartViewport(private val visibleItems: Int? = null, private val startAtEnd: Boolean = true) {
    private var moved by mutableStateOf<Window?>(null)

    /** Back to how it first appeared. */
    public fun reset() {
        moved = null
    }

    internal fun window(count: Int): Window {
        val least = minSpan(count)
        moved?.let { return window(it.start, it.span, least) }
        val span = if (visibleItems == null || count <= 0) 1f else visibleItems.toFloat() / count
        return window(if (startAtEnd) 1f else 0f, span, least)
    }

    internal fun zoom(count: Int, factor: Float, focus: Float) {
        moved = window(count).zoomed(factor, focus.coerceIn(0f, 1f), minSpan(count))
    }

    internal fun pan(count: Int, delta: Float) {
        moved = window(count).panned(delta)
    }

    // Never closer than three items.
    private fun minSpan(count: Int): Float = if (count <= 3) 1f else 3f / count
}

/** Remembers a [ChartViewport]. */
@Composable
public fun rememberChartViewport(visibleItems: Int? = null, startAtEnd: Boolean = true): ChartViewport =
    remember(visibleItems, startAtEnd) { ChartViewport(visibleItems, startAtEnd) }
