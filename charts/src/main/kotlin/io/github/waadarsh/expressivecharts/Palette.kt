package io.github.waadarsh.expressivecharts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Six series colours grown from [seed]. The first is the seed itself; the rest turn its hue
 * and vary lightness, so they follow the theme yet stay apart from each other. The steps were
 * picked by searching against colour-blindness simulations over several seed colours.
 */
internal fun harmonizedSeries(seed: Color, dark: Boolean): List<Color> {
    val lab = seed.convert(ColorSpaces.Oklab)
    val hue = atan2(lab.component3(), lab.component2())
    // Hue turn in degrees, then OKLab lightness.
    val steps = if (dark) {
        listOf(189f to 0.81f, 153f to 0.63f, 254f to 0.61f, 110f to 0.80f, 320f to 0.61f)
    } else {
        listOf(300f to 0.65f, 232f to 0.65f, 100f to 0.61f, 258f to 0.51f, 80f to 0.46f)
    }
    return listOf(seed) + steps.map { (turn, light) ->
        val h = hue + turn * PI.toFloat() / 180f
        Color(light, 0.15f * cos(h), 0.15f * sin(h), colorSpace = ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
    }
}
