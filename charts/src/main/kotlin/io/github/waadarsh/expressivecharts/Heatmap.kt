package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/**
 * Grid of values shaded from the track colour (lowest) to the first series colour (highest).
 *
 * @param values one inner list per row, one entry per column.
 */
@Composable
public fun Heatmap(
    values: List<List<Float>>,
    rowLabels: List<String>,
    columnLabels: List<String>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Grid, modifier, height, SkeletonHeader.Readout, SkeletonHeader.Key)
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(values)
    var selected by remember(values) { mutableStateOf<Pair<Int, Int>?>(null) }
    val plotRef = remember { PlotRef() }
    val finite = values.flatten().filter { it.isFinite() }
    val min = finite.minOrNull() ?: 0f
    val max = finite.maxOrNull() ?: 1f
    val rows = values.size
    val columns = values.maxOfOrNull { it.size } ?: 0
    val description = values.mapIndexed { r, row ->
        "${rowLabels.getOrElse(r) { "" }}: " + row.joinToString { formatValue(it) }
    }.joinToString(". ")

    fun read(r: Int, c: Int) =
        "${rowLabels.getOrElse(r) { "" }} ${columnLabels.getOrElse(c) { "" }}  ·  ${formatValue(values[r].getOrElse(c) { Float.NaN })}"

    Column(modifier) {
        Readout(selected?.takeIf { it.first < rows }?.let { read(it.first, it.second) })
        if (finite.isNotEmpty()) {
            Row(
                Modifier.padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Low ${formatValue(min)}", style = textStyle, color = colors.label)
                for (step in 0..4) {
                    Box(Modifier.size(10.dp).background(lerp(colors.track, colors.seriesColor(0), step / 4f), RoundedCornerShape(3.dp)))
                }
                Text("High ${formatValue(max)}", style = textStyle, color = colors.label)
            }
        }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Heatmap, ${formatValue(min)} to ${formatValue(max)}. $description" }
            .stepThrough(rows * columns, selected?.let { it.first * columns + it.second }, { read(it / columns, it % columns) }) {
                selected = it / columns to it % columns
            }
            .chartPointer(values) { p, isTap ->
                val r = plotRef.rect
                if (rows > 0 && columns > 0 && r.contains(p)) {
                    val hit = ((p.y - r.top) / r.height * rows).toInt().coerceIn(0, rows - 1) to
                        ((p.x - r.left) / r.width * columns).toInt().coerceIn(0, columns - 1)
                    selected = toggled(selected, hit, isTap)
                }
            },
    ) {
        if (rows == 0 || columns == 0) return@Canvas
        val labelStyle = textStyle.copy(color = colors.label)
        val rowLayouts = rowLabels.map { measurer.measure(it, labelStyle) }
        val left = (rowLayouts.maxOfOrNull { it.size.width } ?: 0) + 8.dp.toPx()
        val bottom = measurer.measure("0", labelStyle).size.height + 8.dp.toPx()
        val plot = androidx.compose.ui.geometry.Rect(left, 0f, size.width, size.height - bottom)
        plotRef.rect = plot
        val w = plot.width / columns
        val h = plot.height / rows
        val gap = 2.dp.toPx()
        values.forEachIndexed { r, row ->
            rowLayouts.getOrNull(r)?.let { drawText(it, topLeft = Offset(0f, h * r + (h - it.size.height) / 2)) }
            row.forEachIndexed { c, v ->
                val t = if (!v.isFinite()) 0f else if (max > min) (v - min) / (max - min) else 1f
                // Cells pop in along the diagonal.
                val grow = (reveal * 2f - (r + c).toFloat() / (rows + columns)).coerceIn(0f, 1f)
                val cell = Size((w - gap) * grow, (h - gap) * grow)
                val at = Offset(plot.left + w * c + (w - cell.width) / 2, h * r + (h - cell.height) / 2)
                val radius = if (selected == r to c) cell.minDimension / 2 else minOf(8.dp.toPx(), cell.minDimension / 2)
                drawRoundRect(lerp(colors.track, colors.seriesColor(0), t), at, cell, CornerRadius(radius))
            }
        }
        val columnStep = kotlin.math.ceil((columnLabels.maxOfOrNull { measurer.measure(it, labelStyle).size.width + 4.dp.toPx() } ?: 0f) / w).toInt().coerceAtLeast(1)
        columnLabels.forEachIndexed { c, label ->
            if (c % columnStep != 0 || c >= columns) return@forEachIndexed
            val layout = measurer.measure(label, labelStyle)
            drawText(layout, topLeft = Offset(plot.left + w * c + (w - layout.size.width) / 2, plot.bottom + 8.dp.toPx()))
        }
    }
    }
}
