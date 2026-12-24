package io.github.waadarsh.expressivecharts

import androidx.compose.runtime.Immutable

/** A target or threshold drawn as a dashed line across a line, area or bar chart. */
@Immutable
public data class Goal(val value: Float, val label: String = "")
