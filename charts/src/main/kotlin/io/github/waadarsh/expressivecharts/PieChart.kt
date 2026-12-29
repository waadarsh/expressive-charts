package io.github.waadarsh.expressivecharts

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** One share of a pie or donut. */
@Immutable
public data class PieEntry(val label: String, val value: Float, val color: Color = Color.Unspecified)

/**
 * Pie chart, or a donut when [holeFraction] is above zero. Slices have rounded corners and
 * constant-width gaps. Tap a slice to lift it. Keep to six slices or fewer; fold the rest into "Other".
 *
 * @param holeFraction inner radius as a fraction of the outer radius, 0 to 0.9.
 * @param valueFormatter text for the total in the middle of a donut.
 * @param centerValue replaces the total while no slice is selected.
 * @param centerLabel replaces "Total" while no slice is selected.
 */
@Composable
public fun PieChart(
    entries: List<PieEntry>,
    modifier: Modifier = Modifier,
    holeFraction: Float = 0f,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    centerValue: String? = null,
    centerLabel: String? = null,
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(if (holeFraction > 0f) SkeletonKind.Donut else SkeletonKind.Pie, modifier, height, SkeletonHeader.Key)
        return
    }
    val reveal by rememberReveal(Unit)
    var selected by remember(entries) { mutableStateOf<Int?>(null) }
    val lift by animateFloatAsState(if (selected == null) 0f else 1f, fastSpatial(), label = "lift")
    val dim by rememberDim(selected != null)
    // Slices travel to new values instead of replaying the entrance.
    val slices = pieSlices(morphing(listOf(entries.map { it.value }))[0])
    val total = entries.sumOf { if (it.value.isFinite() && it.value > 0f) it.value.toDouble() else 0.0 }.toFloat()
    fun percent(i: Int) = if (total > 0f) (slices[i].sweep / 3.6f).roundToInt() else 0
    val description = entries.indices.joinToString { "${entries[it].label} ${percent(it)} percent" }
    val hole = holeFraction.coerceIn(0f, 0.9f)

    val haptics = LocalHapticFeedback.current

    Column(modifier) {
        ChartLegend(
            entries.mapIndexed { i, e -> "${e.label} ${percent(i)}%" },
            entries.mapIndexed { i, e -> colors.seriesColor(i, e.color) },
            Modifier.padding(bottom = 8.dp),
        )
        Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .semantics { contentDescription = "Pie chart. $description" }
                    .stepThrough(entries.size, selected, { "${entries[it].label} ${percent(it)} percent" }) { selected = it }
                    .chartPointer(entries to hole) { p, isTap ->
                        if (!isTap) return@chartPointer
                        val outer = minOf(size.width, size.height) / 2f
                        val dx = p.x - size.width / 2f
                        val dy = p.y - size.height / 2f
                        val distance = hypot(dx, dy)
                        val angle = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f + 360f) % 360f
                        val hit = slices.indexOfFirst { angle >= it.start + 90f && angle < it.start + 90f + it.sweep }
                        val next = if (distance > outer || distance < outer * hole * 0.8f || hit < 0) null else toggled(selected, hit, true)
                        haptics.tickOnChange(selected, next)
                        selected = next
                    },
            ) {
                val grow = 8.dp.toPx()
                val outer = size.minDimension / 2f - grow
                val inner = outer * hole
                slices.forEachIndexed { i, slice ->
                    if (slice.sweep <= 0f) return@forEachIndexed
                    val extra = if (selected == i) grow * lift else 0f
                    val path = sectorPath(
                        center = center,
                        outer = (outer + extra) * (0.6f + 0.4f * reveal),
                        inner = inner * (0.6f + 0.4f * reveal),
                        start = -90f + (slice.start + 90f) * reveal,
                        sweep = slice.sweep * reveal,
                        gap = if (slices.count { it.sweep > 0f } > 1) 3.dp.toPx() else 0f,
                        corner = 10.dp.toPx(),
                    )
                    drawPath(path, colors.seriesColor(i, entries[i].color).copy(alpha = dimmedAlpha(selected == null || selected == i, dim)))
                }
            }
            if (hole > 0.35f) {
                val i = selected
                val valueStyle = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Column(
                    // Keep the text inside the hole.
                    Modifier.layout { measurable, constraints ->
                        val side = minOf(constraints.maxWidth, constraints.maxHeight)
                        val width = (2f * (side / 2f - 8.dp.toPx()) * hole * 0.82f).toInt().coerceAtLeast(0)
                        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = width))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(
                        text = if (i == null) centerValue ?: valueFormatter(total) else "${percent(i)}%",
                        style = valueStyle,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = valueStyle.fontSize, stepSize = 1.sp),
                    )
                    Text(
                        text = if (i == null) centerLabel ?: "Total" else entries[i].label,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.label,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

/** [PieChart] with a hole, showing the total (or the tapped slice) in the middle. */
@Composable
public fun DonutChart(
    entries: List<PieEntry>,
    modifier: Modifier = Modifier,
    holeFraction: Float = 0.64f,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    centerValue: String? = null,
    centerLabel: String? = null,
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        PieChart(entries, modifier, holeFraction, colors, valueFormatter, centerValue, centerLabel, height, loading = true)
        return
    }
    PieChart(entries, modifier, holeFraction, colors, valueFormatter, centerValue, centerLabel, height)
}
