package io.github.waadarsh.expressivecharts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class PaletteTest {
    private fun distance(a: Color, b: Color): Float {
        val x = a.convert(ColorSpaces.Oklab)
        val y = b.convert(ColorSpaces.Oklab)
        val l = x.component1() - y.component1()
        val m = x.component2() - y.component2()
        val n = x.component3() - y.component3()
        return sqrt(l * l + m * m + n * n)
    }

    @Test fun seriesStartAtTheSeedAndStayApart() {
        val seeds = listOf(
            Color(0xFF6750A4) to false, Color(0xFF4978F6) to false, Color(0xFF4C662B) to false,
            Color(0xFFD0BCFF) to true, Color(0xFF9BB7F9) to true, Color(0xFFB1D18A) to true,
        )
        seeds.forEach { (seed, dark) ->
            val series = harmonizedSeries(seed, dark)
            assertEquals(6, series.size)
            assertEquals(seed, series[0])
            println("PALETTE $dark " + series.joinToString(",") { "#%06X".format(it.toArgb() and 0xFFFFFF) })
            val first = series.take(4)
            for (i in first.indices) for (j in i + 1 until first.size) {
                assertTrue("series $i and $j are too close", distance(first[i], first[j]) > 0.1f)
            }
        }
    }
}
