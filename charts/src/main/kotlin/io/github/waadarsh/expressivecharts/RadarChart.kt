package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Radar chart. All axes share one scale from zero; negative values are drawn at the centre.
 *
 * @param axes at least three axis names.
 */
@Composable
public fun RadarChart(
    series: List<ChartSeries>,
    axes: List<String>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        if (series.size > 1) {
            LoadingChart(SkeletonKind.Radar, modifier, height, SkeletonHeader.Key)
        } else {
            LoadingChart(SkeletonKind.Radar, modifier, height)
        }
        return
    }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val reveal by rememberReveal(Unit)
    val values = morphing(series.map { it.values })
    val scale = niceScale(0f, series.flatMap { it.values }.filter { it.isFinite() }.maxOrNull() ?: 1f)
    val description = series.joinToString(". ") { s ->
        "${s.label}: " + axes.indices.joinToString { "${axes[it]} ${formatValue(s.values.getOrElse(it) { 0f })}" }
    }

    Column(modifier) {
        if (series.size > 1) {
            ChartLegend(series.map { it.label }, series.mapIndexed { i, s -> colors.seriesColor(i, s.color) }, Modifier.padding(bottom = 8.dp))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Radar chart. $description" },
        ) {
            val n = axes.size
            if (n < 3) return@Canvas
            val radius = size.minDimension / 2f - 20.dp.toPx()
            fun at(i: Int, r: Float): Offset {
                val a = -PI / 2 + 2 * PI * i / n
                return Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat())
            }
            fun polygon(r: (Int) -> Float) = Path().apply {
                for (i in 0 until n) {
                    val p = at(i, r(i))
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            val round = PathEffect.cornerPathEffect(8.dp.toPx())
            scale.ticks.drop(1).forEach { tick ->
                drawPath(polygon { radius * scale.fraction(tick) }, colors.grid, style = Stroke(1.dp.toPx(), pathEffect = round))
            }
            for (i in 0 until n) {
                drawLine(colors.grid, center, at(i, radius), 1.dp.toPx())
                val label = measurer.measure(axes[i], textStyle.copy(color = colors.label))
                val p = at(i, radius + 12.dp.toPx())
                val dx = p.x - center.x
                // Anchor labels away from the plot: left of it, right of it, or centred.
                val x = when {
                    dx > 1f -> p.x
                    dx < -1f -> p.x - label.size.width
                    else -> p.x - label.size.width / 2
                }
                drawText(label, topLeft = Offset(x.coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f)), p.y - label.size.height / 2))
            }
            series.forEachIndexed { s, one ->
                fun r(i: Int) = radius * scale.fraction((values[s].getOrNull(i)?.takeIf { it.isFinite() } ?: 0f).coerceAtLeast(0f)) * reveal
                val color = colors.seriesColor(s, one.color)
                val shape = polygon(::r)
                drawPath(shape, color.copy(alpha = 0.12f))
                drawPath(shape, color, style = Stroke(2.5.dp.toPx(), pathEffect = round))
                for (i in 0 until n) drawMarker(s, at(i, r(i)), 8.dp.toPx(), color, colors.surface)
            }
        }
    }
}
