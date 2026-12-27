package io.github.waadarsh.expressivecharts.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.ChartSeries

/**
 * Sits above the plot, so values never cover the data. One series gets a large headline value
 * for the selected point; several get a legend that turns into a readout.
 *
 * @param showLatest with nothing selected, headline the latest value instead of leaving it blank.
 */
@Composable
internal fun ChartHeader(
    series: List<ChartSeries>,
    colors: List<Color>,
    labels: List<String>,
    selected: Int?,
    goal: String?,
    showLatest: Boolean,
    format: (Float) -> String,
    /** The last point on screen, when the chart is scrolled away from the end. */
    latest: Int? = null,
) {
    if (series.size > 1) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val names = series.map { s ->
                val v = selected?.let { s.values.getOrNull(it) }
                if (v == null) s.label else "${s.label} ${format(v)}"
            }
            val title = selected?.let { labels.getOrNull(it) }
            ChartLegend(if (title == null) names else listOf("$title · ${names[0]}") + names.drop(1), colors, Modifier.weight(1f))
            GoalKey(goal)
        }
        return
    }
    val values = series.firstOrNull()?.values ?: return
    val index = selected ?: if (showLatest) latest ?: values.indexOfLast { it.isFinite() } else -1
    val value = values.getOrNull(index)
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Blank when idle, but the same height, so selecting never moves the plot.
        Text(
            value?.let(format) ?: " ",
            modifier = Modifier.alignByBaseline(),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
        )
        labels.getOrNull(index)?.let {
            Text(
                it,
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!goal.isNullOrEmpty()) {
            Spacer(Modifier.weight(1f))
            GoalKey(goal, Modifier.alignByBaseline())
        }
    }
}

/** Names the dashed line. In the header it can never cover a mark. */
@Composable
private fun GoalKey(goal: String?, modifier: Modifier = Modifier) {
    if (goal.isNullOrEmpty()) return
    Text(
        "- - $goal",
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
