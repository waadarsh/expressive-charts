package io.github.waadarsh.expressivecharts

import org.junit.Assert.assertFalse
import io.github.waadarsh.expressivecharts.internal.cutsMark
import org.junit.Assert.assertTrue
import io.github.waadarsh.expressivecharts.internal.readable
import io.github.waadarsh.expressivecharts.internal.ticksFor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import io.github.waadarsh.expressivecharts.internal.Window
import io.github.waadarsh.expressivecharts.internal.alignedScales
import io.github.waadarsh.expressivecharts.internal.calendarCell
import io.github.waadarsh.expressivecharts.internal.calendarWeeks
import io.github.waadarsh.expressivecharts.internal.niceScale
import io.github.waadarsh.expressivecharts.internal.panned
import io.github.waadarsh.expressivecharts.internal.share
import io.github.waadarsh.expressivecharts.internal.waterfall
import io.github.waadarsh.expressivecharts.internal.window
import io.github.waadarsh.expressivecharts.internal.zoomed
import org.junit.Assert.assertEquals
import org.junit.Test

class GeometryTest {
    @Test fun zoomKeepsTheFocusedPointStill() {
        val before = Window(0.2f, 0.4f)
        val after = before.zoomed(factor = 2f, focus = 0.25f, minSpan = 0.05f)
        assertEquals(0.2f, after.span, 0.0001f)
        assertEquals(before.start + 0.25f * before.span, after.start + 0.25f * after.span, 0.0001f)
    }

    @Test fun windowStaysInsideTheData() {
        assertEquals(Window(0.75f, 0.25f), window(2f, 0.25f, 0.1f))
        assertEquals(Window(0f, 0.25f), window(-1f, 0.25f, 0.1f))
        assertEquals(Window(0f, 1f), Window(0.5f, 0.5f).zoomed(0.01f, 0.5f, 0.1f))
        assertEquals(0.1f, Window().zoomed(1000f, 0.5f, 0.1f).span, 0.0001f)
        assertEquals(Window(0.5f, 0.5f), Window(0.25f, 0.5f).panned(5f))
    }

    @Test fun viewportOpensOnTheLatestItems() {
        val latest = ChartViewport(visibleItems = 10).window(40)
        assertEquals(0.75f, latest.start, 0.0001f)
        assertEquals(0.25f, latest.span, 0.0001f)
        assertEquals(0f, ChartViewport(visibleItems = 10, startAtEnd = false).window(40).start, 0f)
        assertEquals(1f, ChartViewport(visibleItems = 100).window(5).span, 0f)
    }

    @Test fun viewportRemembersMovesUntilReset() {
        val viewport = ChartViewport(visibleItems = 10)
        viewport.pan(40, -1f)
        assertEquals(0.5f, viewport.window(40).start, 0.0001f)
        viewport.reset()
        assertEquals(0.75f, viewport.window(40).start, 0.0001f)
    }

    @Test fun waterfallFloatsChangesAndStandsTotalsOnZero() {
        val bars = waterfall(listOf(100f, -30f, 0f, 20f), listOf(false, false, true, false))
        assertEquals(listOf(0f to 100f, 100f to 70f, 0f to 70f, 70f to 90f), bars.map { it.from to it.to })
    }

    @Test fun twoAxesShareTheirGridLines() {
        val (a, b) = alignedScales(niceScale(0f, 100f), niceScale(0f, 7f))
        assertEquals(a.ticks.size, b.ticks.size)
        a.ticks.indices.forEach { assertEquals(a.fraction(a.ticks[it]), b.fraction(b.ticks[it]), 0.0001f) }
    }

    @Test fun calendarFillsColumnsByWeek() {
        assertEquals(0 to 3, calendarCell(0, 3))
        assertEquals(1 to 0, calendarCell(4, 3))
        assertEquals(2, calendarWeeks(5, 3))
        assertEquals(0, calendarWeeks(0, 3))
    }

    @Test fun shareIsClampedAndSafe() {
        assertEquals(0.5f, share(-5f, 10f), 0f)
        assertEquals(1f, share(20f, 10f), 0f)
        assertEquals(0f, share(Float.NaN, 10f), 0f)
        assertEquals(0f, share(1f, 0f), 0f)
    }

    @Test fun shortChartsAskForFewerTicks() {
        assertEquals(2, ticksFor(120f))
        assertEquals(4, ticksFor(220f))
        assertEquals(4, ticksFor(Float.NaN))
    }

    @Test fun axisTextIsDarkenedUntilItReads() {
        val pale = Color(0xFFFFE680)
        val ink = readable(pale, Color.White, Color.Black)
        assertTrue((1.05f / (ink.luminance() + 0.05f)) >= 4.5f)
        assertEquals(Color.Black, readable(Color.Black, Color.White, Color.Black))
    }

    @Test fun onlySlicedMarksAreFaded() {
        assertFalse(cutsMark(33f))
        assertFalse(cutsMark(32.999f))
        assertTrue(cutsMark(33.5f))
    }
}
