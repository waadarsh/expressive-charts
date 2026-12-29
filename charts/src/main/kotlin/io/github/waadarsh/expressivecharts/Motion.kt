package io.github.waadarsh.expressivecharts

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/**
 * Whether the components in this library animate. Provide false to turn all their motion off:
 * entrances, changes of value or selection, shimmer and pulses then happen at once.
 *
 * ```
 * CompositionLocalProvider(LocalChartAnimations provides false) { LineChart(series) }
 * ```
 *
 * The system's "remove animations" setting is honoured either way.
 */
public val LocalChartAnimations: ProvidableCompositionLocal<Boolean> = compositionLocalOf { true }
