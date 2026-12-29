package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.TrendArrow
import io.github.waadarsh.expressivecharts.internal.statColumns

/** Which way a [Stat] moved. */
public enum class TrendDirection { Up, Down, Flat }

/**
 * One headline number in a [StatGroup].
 *
 * @param deltaText the change as it should read, such as "+8%" or "−0.6 pt".
 * @param higherIsBetter false for measures such as a return rate, so that a fall shows as good.
 * @param comparedTo what the change is against, such as "vs Nov".
 * @param trend recent values for a sparkline; empty for none.
 */
@Immutable
public data class Stat(
    val label: String,
    val value: String,
    val deltaText: String? = null,
    val direction: TrendDirection = TrendDirection.Flat,
    val higherIsBetter: Boolean = true,
    val comparedTo: String? = null,
    val trend: List<Float> = emptyList(),
)

/** True for a welcome change, false for an unwelcome one, null when nothing moved. */
internal fun Stat.isGood(): Boolean? = when (direction) {
    TrendDirection.Up -> higherIsBetter
    TrendDirection.Down -> !higherIsBetter
    TrendDirection.Flat -> null
}

/**
 * Headline numbers in a joined grid. At large text sizes it becomes a single column, so long
 * values are not squeezed.
 */
@Composable
public fun StatGroup(
    items: List<Stat>,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
) {
    val across = statColumns(columns, LocalDensity.current.fontScale)
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.chunked(across).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { StatTile(it, colors, Modifier.weight(1f).fillMaxHeight()) }
                repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StatTile(stat: Stat, colors: ChartColors, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val good = stat.isGood()
    val (chip, ink) = when (good) {
        true -> scheme.primaryContainer to scheme.onPrimaryContainer
        false -> scheme.errorContainer to scheme.onErrorContainer
        null -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    Column(modifier.background(scheme.surfaceContainerHigh).semantics(mergeDescendants = true) {}.padding(14.dp)) {
        Text(stat.label, style = MaterialTheme.typography.labelMedium, color = colors.label)
        Text(
            stat.value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = scheme.onSurface,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        if (stat.deltaText != null) {
            Row(
                Modifier
                    .background(chip, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .semantics(mergeDescendants = true) {
                        stateDescription = when (stat.direction) {
                            TrendDirection.Up -> "up"
                            TrendDirection.Down -> "down"
                            TrendDirection.Flat -> "unchanged"
                        } + when (good) {
                            true -> ", better"
                            false -> ", worse"
                            null -> ""
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (stat.direction != TrendDirection.Flat) TrendArrow(up = stat.direction == TrendDirection.Up, color = ink)
                Text(stat.deltaText, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = ink)
            }
        }
        stat.comparedTo?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = colors.label, modifier = Modifier.padding(top = 4.dp))
        }
        if (stat.trend.isNotEmpty()) {
            // Sparklines sit on one line across a row, however long the text above.
            Spacer(Modifier.weight(1f))
            Sparkline(
                stat.trend,
                Modifier.padding(top = 6.dp).height(28.dp),
                color = when (good) {
                    true -> colors.positive
                    false -> colors.negative
                    null -> colors.label
                },
            )
        }
    }
}
