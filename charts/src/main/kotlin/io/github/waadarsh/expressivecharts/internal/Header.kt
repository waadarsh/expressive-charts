package io.github.waadarsh.expressivecharts.internal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.ChartSeries

/**
 * Sits above the plot: the legend, which turns into a readout while a point is selected.
 * Values therefore never cover the data.
 */
@Composable
internal fun ChartHeader(series: List<ChartSeries>, colors: List<Color>, title: String?, selected: Int?) {
    Box(Modifier.padding(bottom = 8.dp).heightIn(min = 24.dp), contentAlignment = Alignment.CenterStart) {
        val labels = series.map { s ->
            val v = selected?.let { s.values.getOrNull(it) }
            if (v == null) s.label else "${s.label} ${formatValue(v)}"
        }
        if (series.size > 1) {
            ChartLegend(if (title == null) labels else listOf("$title · ${labels[0]}") + labels.drop(1), colors)
        } else if (selected != null) {
            val value = series.firstOrNull()?.values?.getOrNull(selected)
            Text(
                listOfNotNull(title, value?.let(::formatValue)).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
