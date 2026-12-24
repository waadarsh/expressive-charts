package io.github.waadarsh.expressivecharts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Six series colours. The theme [roles] (primary first) are used in order while each stays apart
 * from those already taken, including for red-green colour blindness. The rest are grown from
 * the primary colour by turning its hue. All are lightened or darkened until they reach 3:1
 * against [surface].
 */
internal fun seriesPalette(roles: List<Color>, dark: Boolean, surface: Color): List<Color> {
    val seed = roles.first()
    val generated = rotations(seed, dark).map { legible(it, dark, surface) }
    val picked = mutableListOf(legible(seed, dark, surface))
    for (candidate in roles.drop(1).map { legible(it, dark, surface) } + generated) {
        if (picked.size == 6) break
        if (picked.all { apart(it, candidate) }) picked += candidate
    }
    // Some seeds leave too few well separated candidates; marker shapes still tell those apart.
    for (candidate in generated) {
        if (picked.size == 6) break
        if (candidate !in picked) picked += candidate
    }
    return picked
}

private fun rotations(seed: Color, dark: Boolean): List<Color> {
    val lab = seed.convert(ColorSpaces.Oklab)
    val hue = atan2(lab.component3(), lab.component2())
    // Hue turn in degrees, then OKLab lightness. Picked by searching against colour-blindness simulations.
    val steps = if (dark) {
        listOf(189f to 0.81f, 153f to 0.63f, 254f to 0.61f, 110f to 0.80f, 320f to 0.61f)
    } else {
        listOf(300f to 0.65f, 232f to 0.65f, 100f to 0.61f, 258f to 0.51f, 80f to 0.46f)
    }
    return steps.map { (turn, light) ->
        val h = hue + turn * PI.toFloat() / 180f
        Color(light, 0.15f * cos(h), 0.15f * sin(h), colorSpace = ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
    }
}

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return if (x > y) x / y else y / x
}

/** Moves lightness away from [surface] until the colour reaches 3:1, keeping its hue. */
private fun legible(color: Color, dark: Boolean, surface: Color): Color {
    var out = color
    var lab = color.convert(ColorSpaces.Oklab)
    var steps = 0
    while (contrast(out, surface) < 3f && steps++ < 50) {
        val light = (lab.component1() + if (dark) 0.02f else -0.02f).coerceIn(0f, 1f)
        lab = Color(light, lab.component2(), lab.component3(), colorSpace = ColorSpaces.Oklab)
        out = lab.convert(ColorSpaces.Srgb)
    }
    return out
}

private fun apart(a: Color, b: Color): Boolean =
    distance(a, b) >= 0.15f && distance(simulate(a, Protan), simulate(b, Protan)) >= 0.08f &&
        distance(simulate(a, Deutan), simulate(b, Deutan)) >= 0.08f

/** Machado 2009 matrices at full severity, applied to linear RGB. */
private val Protan = floatArrayOf(0.152286f, 1.052583f, -0.204868f, 0.114503f, 0.786281f, 0.099216f, -0.003882f, -0.048116f, 1.051998f)
private val Deutan = floatArrayOf(0.367322f, 0.860646f, -0.227968f, 0.280085f, 0.672501f, 0.047413f, -0.011820f, 0.042940f, 0.968881f)

private fun simulate(color: Color, m: FloatArray): Color {
    val c = color.convert(ColorSpaces.LinearSrgb)
    fun row(i: Int) = (m[i] * c.red + m[i + 1] * c.green + m[i + 2] * c.blue).coerceIn(0f, 1f)
    return Color(row(0), row(3), row(6), colorSpace = ColorSpaces.LinearSrgb)
}

internal fun distance(a: Color, b: Color): Float {
    val x = a.convert(ColorSpaces.Oklab)
    val y = b.convert(ColorSpaces.Oklab)
    val l = x.component1() - y.component1()
    val m = x.component2() - y.component2()
    val n = x.component3() - y.component3()
    return sqrt(l * l + m * m + n * n)
}
