package io.github.waadarsh.expressivecharts

import androidx.compose.runtime.Immutable

/** A note drawn on a line, area, bar or combo chart. Indexes count points or categories from 0. */
public sealed interface ChartAnnotation {
    public val label: String

    /** Calls out one value of series [series]. */
    @Immutable
    public data class Point(val index: Int, override val label: String, val series: Int = 0) : ChartAnnotation

    /** Shades [from] to [to], both included. */
    @Immutable
    public data class Range(val from: Int, val to: Int, override val label: String) : ChartAnnotation
}
