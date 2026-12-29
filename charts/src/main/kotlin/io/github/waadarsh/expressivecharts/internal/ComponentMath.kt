package io.github.waadarsh.expressivecharts.internal

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.Duration

// The rules behind the components, kept free of Compose so they can be unit tested.

internal const val MINUS: Char = '−'

/** At or above this font scale, side-by-side layouts stack. */
internal const val LARGE_TEXT: Float = 1.5f

/** A change with its sign always written, using a true minus. */
internal fun signedChange(formatted: String, value: Double): String = when {
    value > 0.0 -> "+" + formatted.removePrefix("+")
    value < 0.0 -> MINUS + formatted.removePrefix("-").removePrefix("$MINUS")
    else -> formatted
}

/** Orders two cells. Missing values go last whichever way the column is sorted. */
internal fun <V : Comparable<V>> compareCells(a: V?, b: V?, descending: Boolean): Int {
    fun missing(v: V?) = v == null || (v is Float && !v.isFinite()) || (v is Double && !v.isFinite())
    val noA = missing(a)
    val noB = missing(b)
    if (noA || noB) return noA.compareTo(noB)
    val order = if (a is String && b is String) String.CASE_INSENSITIVE_ORDER.compare(a, b) else a!!.compareTo(b!!)
    return if (descending) -order.coerceIn(-1, 1) else order
}

/** The caption under a table: what it is sorted by. */
internal fun sortCaption(header: String?, numeric: Boolean, descending: Boolean): String {
    if (header == null) return "Tap a column to sort."
    val order = when {
        !numeric -> if (descending) "Z to A" else "A to Z"
        else -> if (descending) "highest first" else "lowest first"
    }
    return "Tap a column to sort. Sorted by ${header.lowercase()}, $order."
}

internal fun statColumns(columns: Int, fontScale: Float): Int = if (fontScale >= LARGE_TEXT) 1 else columns.coerceAtLeast(1)

/** Ticks without fractions, for data that are all whole numbers. */
internal fun wholeTicks(scale: AxisScale, values: List<Float>): List<Float> {
    if (values.any { it.isFinite() && it != floor(it) }) return scale.ticks
    val whole = scale.ticks.filter { it == floor(it) }
    return if (whole.size >= 2) whole else scale.ticks
}

/**
 * Where a digit column should travel to so that it shows [digit]: onwards from [current] when the
 * number is rising, backwards when it is falling, never the long way round.
 */
internal fun rollTarget(current: Float, digit: Int, up: Boolean): Float {
    val from = current.roundToInt()
    val step = if (up) (digit - from).mod(10) else -((from - digit).mod(10))
    return (from + step).toFloat()
}

/** True when the digits of [new] make a number at least as large as those of [old]. */
internal fun isRising(old: String, new: String): Boolean {
    fun number(s: String): Double {
        val size = s.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0
        return if (s.trimStart().startsWith("-") || s.trimStart().startsWith(MINUS)) -size else size
    }
    return number(new) >= number(old)
}

/** Large display text stops growing at 1.4 times its size, so long numbers still fit. */
internal fun clampedTextPx(scaledPx: Float, unscaledPx: Float): Float = minOf(scaledPx, unscaledPx * 1.4f)

/** Whole seconds, rounded up, so zero shows only once the time is really up. */
internal fun countdownText(remaining: Duration, hours: Boolean): String {
    val total = ceil(remaining.inWholeMilliseconds.coerceAtLeast(0L) / 1000.0).toLong()
    fun two(n: Long) = n.toString().padStart(2, '0')
    return if (hours) {
        "${total / 3600}:${two(total / 60 % 60)}:${two(total % 60)}"
    } else {
        "${two(total / 60)}:${two(total % 60)}"
    }
}

/** The rating under a pointer at [x] across a row [width] wide. */
internal fun ratingAt(x: Float, width: Float, max: Int, halfSteps: Boolean, rtl: Boolean): Float {
    if (width <= 0f || max <= 0) return 0f
    val across = (if (rtl) width - x else x) / width
    val raw = across.coerceIn(0f, 1f) * max
    val step = if (halfSteps) 0.5f else 1f
    return (ceil(raw / step) * step).coerceIn(step, max.toFloat())
}

/** How full item [index] is for a rating of [value]. */
internal fun ratingFill(value: Float, index: Int): Float = if (value.isFinite()) (value - index).coerceIn(0f, 1f) else 0f

/** Text for a count badge, or null when there is nothing to show. */
internal fun badgeText(count: Int): String? = when {
    count <= 0 -> null
    count > 999 -> "999+"
    else -> count.toString()
}
