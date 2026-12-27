package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import io.github.waadarsh.expressivecharts.HistogramBin
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/** An axis range with evenly spaced, human-friendly ticks. */
internal data class AxisScale(val min: Float, val max: Float, val ticks: List<Float>) {
    fun fraction(value: Float): Float = (value - min) / (max - min)
}

/** Picks 1/2/5 x 10^n tick steps that cover [dataMin]..[dataMax]. */
internal fun niceScale(dataMin: Float, dataMax: Float, targetTicks: Int = 4): AxisScale {
    var lo = if (dataMin.isFinite()) dataMin.toDouble() else 0.0
    var hi = if (dataMax.isFinite()) dataMax.toDouble() else 1.0
    if (lo > hi) lo = hi.also { hi = lo }
    if (hi - lo < 1e-9) {
        if (abs(hi) < 1e-9) {
            // All zeros: a zero baseline with room above, never a negative tick.
            lo = 0.0
            hi = 1.0
        } else {
            val pad = abs(hi) * 0.1
            lo -= pad
            hi += pad
        }
    }
    val raw = (hi - lo) / targetTicks.coerceAtLeast(1)
    val magnitude = 10.0.pow(floor(log10(raw)))
    val step = magnitude * when (val n = raw / magnitude) {
        else -> if (n <= 1.0) 1.0 else if (n <= 2.0) 2.0 else if (n <= 5.0) 5.0 else 10.0
    }
    val first = floor(lo / step + 1e-6)
    val last = ceil(hi / step - 1e-6)
    val ticks = (0..(last - first).toInt()).map { ((first + it) * step).toFloat() }
    return AxisScale(ticks.first(), ticks.last(), ticks)
}

/**
 * Slopes (dy/dx) for a monotone cubic (Fritsch-Carlson) through ([xs], [ys]), [xs] ascending and
 * one apart unless given. The curve never overshoots the data, so smoothing cannot invent peaks.
 */
internal fun monotoneTangents(ys: List<Float>, xs: List<Float>? = null): List<Float> {
    val n = ys.size
    if (n < 2) return List(n) { 0f }
    val d = List(n - 1) {
        val dx = if (xs == null) 1f else xs[it + 1] - xs[it]
        if (dx > 0f) (ys[it + 1] - ys[it]) / dx else 0f
    }
    val m = MutableList(n) { i ->
        when (i) {
            0 -> d.first()
            n - 1 -> d.last()
            else -> if (d[i - 1] * d[i] <= 0f) 0f else (d[i - 1] + d[i]) / 2f
        }
    }
    for (i in 0 until n - 1) {
        if (d[i] == 0f) {
            m[i] = 0f
            m[i + 1] = 0f
            continue
        }
        val a = m[i] / d[i]
        val b = m[i + 1] / d[i]
        val s = a * a + b * b
        if (s > 9f) {
            val t = 3f / sqrt(s)
            m[i] = t * a * d[i]
            m[i + 1] = t * b * d[i]
        }
    }
    return m
}

/** Bottom and top of one stacked segment, in data units. */
internal data class Segment(val start: Float, val end: Float)

/** Stacks series per category; positives grow up from zero, negatives down. */
internal fun stack(series: List<List<Float>>): List<List<Segment>> {
    val categories = series.maxOfOrNull { it.size } ?: 0
    val up = FloatArray(categories)
    val down = FloatArray(categories)
    return series.map { values ->
        List(categories) { i ->
            val v = values.getOrNull(i)?.takeIf { it.isFinite() } ?: 0f
            val base = if (v >= 0f) up else down
            val start = base[i]
            base[i] = start + v
            Segment(start, start + v)
        }
    }
}

/** A slice of a circle, in degrees. */
internal data class Slice(val start: Float, val sweep: Float)

/** Splits [total] degrees proportionally. Negative and non-finite values count as zero. */
internal fun pieSlices(values: List<Float>, startAngle: Float = -90f, total: Float = 360f): List<Slice> {
    val clean = values.map { if (it.isFinite() && it > 0f) it else 0f }
    val sum = clean.sum()
    var angle = startAngle
    return clean.map { v ->
        val sweep = if (sum > 0f) v / sum * total else 0f
        Slice(angle, sweep).also { angle += sweep }
    }
}

internal fun histogramBins(values: List<Float>, binCount: Int): List<HistogramBin> {
    val clean = values.filter { it.isFinite() }
    if (clean.isEmpty() || binCount < 1) return emptyList()
    // Round edges (30, 40, 50) read better than exact equal splits, so the count is approximate.
    val edges = niceScale(clean.min(), clean.max(), binCount).ticks
    val width = edges[1] - edges[0]
    val counts = IntArray(edges.size - 1)
    clean.forEach { counts[((it - edges[0]) / width + 1e-4f).toInt().coerceIn(0, counts.lastIndex)]++ }
    return List(counts.size) { HistogramBin(edges[it], edges[it + 1], counts[it]) }
}

internal fun formatValue(v: Float): String {
    if (!v.isFinite()) return "–"
    val a = abs(v)
    fun trim(x: Float, digits: Int) =
        String.format(java.util.Locale.getDefault(), "%.${digits}f", x)
            .let { s -> if (s.any { it == '.' || it == ',' }) s.trimEnd('0').trimEnd('.', ',') else s }
    return when {
        a >= 1_000_000_000f -> trim(v / 1_000_000_000f, 1) + "B"
        a >= 1_000_000f -> trim(v / 1_000_000f, 1) + "M"
        a >= 10_000f -> trim(v / 1_000f, 1) + "k"
        a >= 100f -> trim(v, 0)
        a >= 1f -> trim(v, 1)
        else -> trim(v, 2)
    }
}

/** Blends [from] into [to]. Points with no finite counterpart jump straight to the target. */
internal fun blend(from: List<List<Float>>, to: List<List<Float>>, t: Float): List<List<Float>> =
    to.mapIndexed { s, row ->
        row.mapIndexed { i, end ->
            val start = from.getOrNull(s)?.getOrNull(i)
            if (start != null && start.isFinite() && end.isFinite()) start + (end - start) * t else end
        }
    }

/** How many y intervals to aim for in a plot [height] dp tall, so short charts are not crowded. */
internal fun ticksFor(height: Float): Int = if (height.isNaN()) 4 else (height / 44f).toInt().coerceIn(2, 4)

/** [color] pulled towards [ink] until it reads as small text on [background]. */
internal fun readable(color: Color, background: Color, ink: Color): Color {
    fun contrast(c: Color): Float {
        val a = c.luminance() + 0.05f
        val b = background.luminance() + 0.05f
        return maxOf(a, b) / minOf(a, b)
    }
    for (step in 0..10) {
        val mixed = lerp(color, ink, step / 10f)
        if (contrast(mixed) >= 4.5f) return mixed
    }
    return ink
}
