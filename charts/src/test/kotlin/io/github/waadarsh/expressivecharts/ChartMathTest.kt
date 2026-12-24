package io.github.waadarsh.expressivecharts

import io.github.waadarsh.expressivecharts.internal.Segment
import io.github.waadarsh.expressivecharts.internal.blend
import io.github.waadarsh.expressivecharts.internal.histogramBins
import io.github.waadarsh.expressivecharts.internal.monotoneTangents
import io.github.waadarsh.expressivecharts.internal.niceScale
import io.github.waadarsh.expressivecharts.internal.pieSlices
import io.github.waadarsh.expressivecharts.internal.stack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartMathTest {
    @Test fun scaleCoversDataWithRoundTicks() {
        val s = niceScale(0f, 97f)
        assertEquals(0f, s.min, 0f)
        assertEquals(100f, s.max, 0f)
        assertEquals(listOf(0f, 50f, 100f), s.ticks)
    }

    @Test fun scaleHandlesFlatAndInvalidData() {
        val flat = niceScale(5f, 5f)
        assertTrue(flat.min < 5f && flat.max > 5f)
        val bad = niceScale(Float.NaN, Float.POSITIVE_INFINITY)
        assertTrue(bad.max > bad.min)
    }

    @Test fun scaleOfZerosStartsAtZero() {
        val s = niceScale(0f, 0f)
        assertEquals(0f, s.min, 0f)
        assertTrue(s.max > 0f && s.ticks.none { it < 0f })
    }

    @Test fun tangentsUseUnevenSpacing() {
        // A straight line keeps its slope however the points are spaced.
        monotoneTangents(listOf(0f, 2f, 20f), listOf(0f, 1f, 10f)).forEach { assertEquals(2f, it, 0.001f) }
    }

    @Test fun scaleSpansNegativeValues() {
        val s = niceScale(-30f, 70f)
        assertTrue(s.min <= -30f && s.max >= 70f && 0f in s.ticks)
    }

    @Test fun tangentsFlattenAtPeaksAndPlateaus() {
        assertEquals(0f, monotoneTangents(listOf(0f, 10f, 0f))[1], 0f)
        val plateau = monotoneTangents(listOf(0f, 5f, 5f, 9f))
        assertEquals(0f, plateau[1], 0f)
        assertEquals(0f, plateau[2], 0f)
    }

    @Test fun stackSeparatesPositiveAndNegative() {
        val s = stack(listOf(listOf(2f), listOf(-3f), listOf(4f), listOf(Float.NaN)))
        assertEquals(Segment(0f, 2f), s[0][0])
        assertEquals(Segment(0f, -3f), s[1][0])
        assertEquals(Segment(2f, 6f), s[2][0])
        assertEquals(s[3][0].start, s[3][0].end, 0f)
    }

    @Test fun pieSlicesAreProportionalAndIgnoreBadValues() {
        val s = pieSlices(listOf(1f, 3f, -5f, Float.NaN))
        assertEquals(90f, s[0].sweep, 0.001f)
        assertEquals(270f, s[1].sweep, 0.001f)
        assertEquals(0f, s[2].sweep + s[3].sweep, 0f)
        assertEquals(-90f, s[0].start, 0f)
        assertEquals(0f, s[1].start, 0.001f)
    }

    @Test fun pieOfZerosHasNoSweep() {
        assertEquals(0f, pieSlices(listOf(0f, 0f)).sumOf { it.sweep.toDouble() }.toFloat(), 0f)
    }

    @Test fun histogramCountsEveryValueOnce() {
        val bins = histogramBins(listOf(0f, 1f, 2f, 3f, 4f, Float.NaN), 4)
        assertEquals(listOf(1, 1, 1, 2), bins.map { it.count })
        assertEquals(4f, bins.last().to, 0f)
    }

    @Test fun histogramHandlesEmptyAndIdentical() {
        assertTrue(histogramBins(emptyList(), 5).isEmpty())
        assertEquals(3, histogramBins(listOf(7f, 7f, 7f), 3).sumOf { it.count })
    }

    @Test fun boxStatsFindsQuartilesAndOutliers() {
        val s = BoxStats.from(listOf(1f, 2f, 3f, 4f, 5f, 100f))!!
        assertEquals(2.25f, s.q1, 0.001f)
        assertEquals(3.5f, s.median, 0.001f)
        assertEquals(4.75f, s.q3, 0.001f)
        assertEquals(1f, s.whiskerLow, 0f)
        assertEquals(5f, s.whiskerHigh, 0f)
        assertEquals(listOf(100f), s.outliers)
        assertNull(BoxStats.from(emptyList()))
    }

    @Test fun blendInterpolatesAndSkipsGaps() {
        val mid = blend(listOf(listOf(0f, Float.NaN)), listOf(listOf(10f, 4f, 6f)), 0.5f)
        assertEquals(listOf(listOf(5f, 4f, 6f)), mid)
    }
}
