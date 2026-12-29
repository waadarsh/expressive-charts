package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.roundToInt

/** One stage of a funnel. */
@Immutable
public data class FunnelStage(val label: String, val value: Float)

/**
 * Stages that narrow, each with its value and share of the first stage. Tap a stage to see how
 * much of the one before reached it.
 *
 * @param height height of the chart; unspecified grows with the number of stages.
 */
@Composable
public fun FunnelChart(
    stages: List<FunnelStage>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatCount,
    height: Dp = Dp.Unspecified,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Rows, modifier, if (height != Dp.Unspecified) height else (48 * stages.size.coerceAtLeast(3)).dp, SkeletonHeader.Readout)
        return
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    val strong = MaterialTheme.colorScheme.onSurface
    val reveal by rememberReveal(stages)
    var selected by remember(stages) { mutableStateOf<Int?>(null) }
    val dim by rememberDim(selected != null)
    val haptics = LocalHapticFeedback.current

    val largest = stages.maxOfOrNull { if (it.value.isFinite()) it.value else 0f } ?: 0f
    val first = stages.firstOrNull()?.value?.takeIf { it.isFinite() && it > 0f } ?: largest
    fun percent(of: Float, base: Float) = if (base > 0f && of.isFinite()) "${(of / base * 100).roundToInt()}%" else "–"
    fun read(i: Int) = stages[i].let {
        "${it.label}  ·  " + if (i == 0) valueFormatter(it.value) else "${percent(it.value, stages[i - 1].value)} of ${stages[i - 1].label}"
    }
    val total = if (height != Dp.Unspecified) height else (48 * stages.size.coerceAtLeast(1)).dp

    Column(modifier) {
        Readout(selected?.takeIf { it < stages.size }?.let(::read))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(total)
                .semantics {
                    contentDescription = "Funnel chart. " + stages.joinToString { "${it.label} ${valueFormatter(it.value)}" }
                }
                .stepThrough(stages.size, selected, ::read) { selected = it }
                .chartPointer(stages, drag = false) { p, _ ->
                    if (stages.isEmpty()) return@chartPointer
                    val next = toggled(selected, (p.y / (size.height.toFloat() / stages.size)).toInt().coerceIn(0, stages.lastIndex), true)
                    haptics.tickOnChange(selected, next)
                    selected = next
                },
        ) {
            if (stages.isEmpty()) {
                drawEmpty(measurer, colors, style)
                return@Canvas
            }
            val row = size.height / stages.size
            stages.forEachIndexed { i, stage ->
                val alpha = dimmedAlpha(selected == null || selected == i, dim)
                val top = row * i
                val figures = measurer.measure("${valueFormatter(stage.value)}  ·  ${percent(stage.value, first)}", style.copy(color = strong, fontWeight = FontWeight.Bold))
                val name = measurer.measure(
                    stage.label, style.copy(color = colors.label), overflow = TextOverflow.Ellipsis, maxLines = 1,
                    constraints = Constraints(maxWidth = (size.width - figures.size.width - 12.dp.toPx()).toInt().coerceAtLeast(1)),
                )
                drawText(name, topLeft = Offset(0f, top))
                drawText(figures, topLeft = Offset(size.width - figures.size.width, top))
                val barTop = top + name.size.height + 3.dp.toPx()
                val thick = (row - name.size.height - 10.dp.toPx()).coerceAtLeast(4.dp.toPx())
                // Centred, so the narrowing reads as a funnel.
                // The width stays true. A stage narrower than the bar is tall gets a smaller dot, never an upright sliver.
                val width = size.width * share(stage.value, largest) * reveal.coerceIn(0f, 1f)
                drawRoundRect(colors.track.copy(alpha = 0.4f), Offset(0f, barTop), Size(size.width, thick), CornerRadius(thick / 2))
                if (width > 0f) {
                    val tall = minOf(thick, width)
                    drawRoundRect(
                        colors.series[0].copy(alpha = alpha),
                        Offset((size.width - width) / 2, barTop + (thick - tall) / 2),
                        Size(width, tall),
                        CornerRadius(tall / 2),
                    )
                }
            }
        }
    }
}

/** Thousands are always shortened, so one column never mixes "12.4k" with "5200". */
private fun formatCount(v: Float): String =
    if (v >= 1_000f && v < 10_000f) formatValue(v / 1_000f) + "k" else formatValue(v)
