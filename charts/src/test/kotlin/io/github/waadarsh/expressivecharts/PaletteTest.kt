package io.github.waadarsh.expressivecharts

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private val light = Color(0xFFEEEDF1)
    private val dark = Color(0xFF1F1F23)

    private val seeds = listOf(
        Color(0xFF6750A4) to false, Color(0xFF4978F6) to false, Color(0xFF4C662B) to false,
        Color(0xFFD0BCFF) to true, Color(0xFF9BB7F9) to true, Color(0xFFB1D18A) to true,
    )

    @Test fun seriesAreLegibleAndStayApart() {
        seeds.forEach { (seed, isDark) ->
            val surface = if (isDark) dark else light
            val series = seriesPalette(listOf(seed), isDark, surface)
            assertEquals(6, series.size)
            series.forEach { assertTrue("contrast too low for $it", contrast(it, surface) >= 3f) }
            val first = series.take(4)
            for (i in first.indices) for (j in i + 1 until first.size) {
                assertTrue("series $i and $j are too close", distance(first[i], first[j]) > 0.1f)
            }
        }
    }

    @Test fun distinctThemeRolesAreUsedAndLookalikesSkipped() {
        val primary = Color(0xFF415F91)
        val warm = Color(0xFF8F4C38)
        val lookalike = Color(0xFF4A6293)
        val series = seriesPalette(listOf(primary, warm, lookalike), false, light)
        assertEquals(primary, series[0])
        assertEquals(warm, series[1])
        assertTrue(lookalike !in series)
    }

    @Test fun paleRoleIsDarkenedOnALightSurface() {
        val series = seriesPalette(listOf(Color(0xFFD0BCFF)), false, light)
        assertTrue(contrast(series[0], light) >= 3f)
    }
}
