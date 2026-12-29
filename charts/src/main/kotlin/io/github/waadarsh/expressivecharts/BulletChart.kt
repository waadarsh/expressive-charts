package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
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

/**
 * One measure against a target.
 *
 * @param max end of the scale; defaults to the largest of the other numbers.
 * @param bands upper ends of background grades, ascending, such as poor and fair.
 */
@Immutable
public data class Bullet(
    val label: String,
    val value: Float,
    val target: Float = Float.NaN,
    val max: Float = Float.NaN,
    val bands: List<Float> = emptyList(),
)

/**
 * Compact rows of value bars with a target tick over graded tracks. Each row has its own scale
 * starting at zero; negative values count as zero.
 *
 * @param height height of the chart; unspecified grows with the number of rows.
 */
@Composable
public fun BulletChart(
    items: List<Bullet>,
    modifier: Modifier = Modifier,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    height: Dp = Dp.Unspecified,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Rows, modifier, if (height != Dp.Unspecified) height else (52 * items.size.coerceAtLeast(3)).dp)
        return
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    val strong = MaterialTheme.colorScheme.onSurface
    val reveal by rememberReveal(Unit)
    val shown = morphing(listOf(items.map { it.value }))[0]
    // A triangle marks a target passed, which otherwise looks much like one missed.
    fun figures(it: Bullet) = valueFormatter(it.value) +
        if (it.target.isFinite()) " / ${valueFormatter(it.target)}" + (if (it.value >= it.target) "  ▲" else "") else ""
    val description = items.joinToString { "${it.label} ${valueFormatter(it.value)}" + if (it.target.isFinite()) ", target ${valueFormatter(it.target)}" + (if (it.value >= it.target) ", reached" else "") else "" }
    val total = if (height != Dp.Unspecified) height else (52 * items.size.coerceAtLeast(1)).dp

    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(total).semantics { contentDescription = "Bullet chart. $description" }) {
            if (items.isEmpty()) {
                drawEmpty(measurer, colors, style)
                return@Canvas
            }
            val row = size.height / items.size
            items.forEachIndexed { i, item ->
                val top = row * i
                val numbers = measurer.measure(figures(item), style.copy(color = strong, fontWeight = FontWeight.Bold))
                val name = measurer.measure(
                    item.label, style.copy(color = colors.label), overflow = TextOverflow.Ellipsis, maxLines = 1,
                    constraints = Constraints(maxWidth = (size.width - numbers.size.width - 12.dp.toPx()).toInt().coerceAtLeast(1)),
                )
                drawText(name, topLeft = Offset(0f, top))
                drawText(numbers, topLeft = Offset(size.width - numbers.size.width, top))

                val max = item.max.takeIf { it.isFinite() && it > 0f }
                    ?: (listOf(item.value, item.target) + item.bands).filter { it.isFinite() }.maxOrNull()?.takeIf { it > 0f } ?: 1f
                val trackTop = top + name.size.height + 6.dp.toPx()
                val thick = 18.dp.toPx()
                fun x(v: Float) = size.width * share(v.coerceAtLeast(0f), max)
                // Widest grade first; lower grades are darker.
                val grades = (item.bands.filter { it.isFinite() && it < max }.sorted() + max)
                grades.indices.reversed().forEach { g ->
                    val strength = if (grades.size == 1) 0f else 1f - g / (grades.size - 1f)
                    drawRoundRect(
                        lerp(colors.track, colors.label, strength * 0.35f),
                        Offset(0f, trackTop), Size(x(grades[g]), thick), CornerRadius(6.dp.toPx()),
                    )
                }
                val width = x(shown.getOrElse(i) { item.value }) * reveal
                if (width > 0f) {
                    val bar = 8.dp.toPx()
                    drawRoundRect(colors.series[0], Offset(0f, trackTop + (thick - bar) / 2), Size(width, bar), CornerRadius(minOf(bar / 2, width / 2)))
                }
                if (item.target.isFinite()) {
                    val at = x(item.target).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
                    drawLine(strong, Offset(at, trackTop - 1.dp.toPx()), Offset(at, trackTop + thick + 1.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}
