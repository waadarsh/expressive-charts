package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*

/**
 * A square for every day, weeks running left to right. Darker means more. It opens on the latest
 * week and scrolls back; tap a day to read it.
 *
 * @param values one per consecutive day, oldest first. Non-finite days are left empty.
 * @param firstRow the weekday row, 0 to 6, of the first value.
 * @param rowLabels one per weekday row; blank ones are skipped.
 * @param weekLabel text above a week column, such as a month name where a month starts.
 * @param dayLabel names a day, by its index in [values], in the readout.
 */
@Composable
public fun CalendarHeatmap(
    values: List<Float>,
    modifier: Modifier = Modifier,
    firstRow: Int = 0,
    rowLabels: List<String> = listOf("Mon", "", "Wed", "", "Fri", "", "Sun"),
    weekLabel: (week: Int) -> String? = { null },
    dayLabel: (index: Int) -> String = { "Day ${it + 1}" },
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    cellSize: Dp = 18.dp,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Grid, modifier, 18.dp + cellSize * 7, SkeletonHeader.Readout, SkeletonHeader.Key)
        return
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall
    var selected by remember(values) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val reveal by rememberReveal(values)
    val weeks = calendarWeeks(values.size, firstRow)
    val largest = values.filter { it.isFinite() }.maxOfOrNull { it } ?: 0f
    fun empty(v: Float) = !v.isFinite() || v <= 0f
    fun shade(v: Float): Color = if (empty(v)) colors.track else lerp(colors.track, colors.series[0], 0.25f + 0.75f * share(v, largest))
    fun read(i: Int) = "${dayLabel(i)}  ·  ${valueFormatter(values[i])}"
    val header = 18.dp
    val gridHeight = header + cellSize * 7

    Column(modifier) {
        Readout(selected?.takeIf { it < values.size }?.let(::read))
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Low 0", style = style, color = colors.label)
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { f ->
                Canvas(Modifier.size(10.dp)) {
                    drawRoundRect(shade(f * largest), cornerRadius = CornerRadius(3.dp.toPx()))
                    if (f == 0f) drawRoundRect(colors.grid, cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
                }
            }
            Text("High ${valueFormatter(largest)}", style = style, color = colors.label)
        }
        Row(Modifier.fillMaxWidth()) {
            Canvas(Modifier.width(32.dp).height(gridHeight)) {
                rowLabels.take(7).forEachIndexed { r, name ->
                    val text = measurer.measure(name, style.copy(color = colors.label))
                    drawText(text, topLeft = Offset(0f, header.toPx() + cellSize.toPx() * r + (cellSize.toPx() - text.size.height) / 2))
                }
            }
            // reverseScrolling starts the view at the latest week.
            Row(
                Modifier
                    // Whole weeks only, so no column is cut in half at the edge.
                    .layout { measurable, constraints ->
                        val cell = cellSize.roundToPx().coerceAtLeast(1)
                        val width = (constraints.maxWidth / cell * cell).coerceAtLeast(0)
                        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = width))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .horizontalScroll(rememberScrollState(), reverseScrolling = true),
            ) {
                Canvas(
                    Modifier
                        .size(cellSize * weeks.coerceAtLeast(1), gridHeight)
                        .semantics { contentDescription = "Calendar heatmap of ${values.size} days, up to ${valueFormatter(largest)}." }
                        .stepThrough(values.size, selected, ::read) { selected = it }
                        .chartPointer(values, drag = false) { p, _ ->
                            // Taps only: a drag here scrolls the weeks.
                            val week = (p.x / cellSize.toPx()).toInt()
                            val row = ((p.y - header.toPx()) / cellSize.toPx()).toInt()
                            val index = week * 7 + row - firstRow.coerceIn(0, 6)
                            val next = if (p.y < header.toPx() || row > 6 || index !in values.indices) null else toggled(selected, index, true)
                            haptics.tickOnChange(selected, next)
                            selected = next
                        },
                ) {
                    val cell = cellSize.toPx()
                    val gap = 3.dp.toPx()
                    var free = 0f
                    for (week in 0 until weeks) {
                        val text = weekLabel(week)?.let { measurer.measure(it, style.copy(color = colors.label)) } ?: continue
                        val x = (week * cell).coerceAtMost(size.width - text.size.width)
                        if (x >= free) {
                            drawText(text, topLeft = Offset(x, 0f))
                            free = x + text.size.width + gap
                        }
                    }
                    values.forEachIndexed { i, v ->
                        val (week, row) = calendarCell(i, firstRow)
                        val side = (cell - gap) * (0.6f + 0.4f * reveal.coerceIn(0f, 1.1f))
                        val inset = (cell - side) / 2
                        val at = Offset(week * cell + inset, header.toPx() + row * cell + inset)
                        // The chosen day turns into a circle.
                        val round = CornerRadius(if (selected == i) side / 2 else 4.dp.toPx())
                        drawRoundRect(shade(v), at, Size(side, side), round)
                        if (empty(v)) drawRoundRect(colors.grid, at, Size(side, side), round, Stroke(1.dp.toPx()))
                        if (selected == i) drawRoundRect(colors.label, at, Size(side, side), round, Stroke(2.dp.toPx()))
                    }
                }
            }
        }
    }
}
