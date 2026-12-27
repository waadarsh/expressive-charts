package io.github.waadarsh.expressivecharts.internal

import kotlin.math.abs

/** The visible part of the x axis, as fractions of the whole. */
internal data class Window(val start: Float = 0f, val span: Float = 1f) {
    /** Where a position in the whole (0 to 1) lands in the window. */
    fun place(fraction: Float): Float = (fraction - start) / span
}

/** Keeps a window inside 0..1 and no narrower than [minSpan]. */
internal fun window(start: Float, span: Float, minSpan: Float): Window {
    val s = span.coerceIn(minSpan.coerceIn(0.0001f, 1f), 1f)
    return Window(start.coerceIn(0f, 1f - s), s)
}

/** Zooms by [factor], keeping the data under [focus] (0 to 1 across the window) where it is. */
internal fun Window.zoomed(factor: Float, focus: Float, minSpan: Float): Window {
    if (!factor.isFinite() || factor <= 0f) return this
    val next = (span / factor).coerceIn(minSpan.coerceIn(0.0001f, 1f), 1f)
    return window(start + focus * (span - next), next, minSpan)
}

/** Moves by [delta] window widths. */
internal fun Window.panned(delta: Float): Window = window(start + delta * span, span, span)

/**
 * True when an edge [at] items into the series slices through a bar or candle. Each one fills
 * about the middle two thirds of its slot.
 */
internal fun cutsMark(at: Float): Boolean {
    val within = at - kotlin.math.floor(at)
    return within > 0.17f && within < 0.83f
}

/** One floating bar of a waterfall. */
internal data class WaterfallBar(val from: Float, val to: Float, val total: Boolean)

/** Running totals: each change floats from the last level; a total stands on zero. */
internal fun waterfall(values: List<Float>, isTotal: List<Boolean>): List<WaterfallBar> {
    var level = 0f
    return values.mapIndexed { i, v ->
        if (isTotal[i]) {
            WaterfallBar(0f, level, true)
        } else {
            val from = level
            level += if (v.isFinite()) v else 0f
            WaterfallBar(from, level, false)
        }
    }
}

/**
 * Two y axes that share their grid lines: both get the same number of intervals, the shorter
 * one growing upwards.
 */
internal fun alignedScales(a: AxisScale, b: AxisScale): Pair<AxisScale, AxisScale> {
    fun grow(s: AxisScale, intervals: Int): AxisScale {
        val step = s.ticks[1] - s.ticks[0]
        val ticks = List(intervals + 1) { s.min + step * it }
        return AxisScale(s.min, ticks.last(), ticks)
    }
    val intervals = maxOf(a.ticks.size, b.ticks.size) - 1
    return grow(a, intervals) to grow(b, intervals)
}

/** Week column and weekday row of day [index], when day 0 falls on row [firstRow]. */
internal fun calendarCell(index: Int, firstRow: Int): Pair<Int, Int> {
    val at = index + firstRow.coerceIn(0, 6)
    return at / 7 to at % 7
}

internal fun calendarWeeks(days: Int, firstRow: Int): Int = if (days <= 0) 0 else calendarCell(days - 1, firstRow).first + 1

/** Symmetric share of [value] against the largest magnitude, 0 to 1. */
internal fun share(value: Float, largest: Float): Float =
    if (!value.isFinite() || largest <= 0f) 0f else (abs(value) / largest).coerceIn(0f, 1f)
