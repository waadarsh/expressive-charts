package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.formatValue
import io.github.waadarsh.expressivecharts.internal.monotoneTangents
import io.github.waadarsh.expressivecharts.internal.morphing

/** A small trend line with no axes, for tiles and list rows. The dot marks the latest value. */
@Composable
public fun Sparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = ExpressiveChartDefaults.colors().seriesColor(0),
    loading: Boolean = false,
) {
    if (loading) {
        SkeletonPlot(SkeletonKind.Line, modifier.fillMaxWidth().height(40.dp))
        return
    }
    val clean = values.filter { it.isFinite() }
    val shown = morphing(listOf(clean)).first()
    val description = if (clean.isEmpty()) "No data" else "Trend from ${formatValue(clean.first())} to ${formatValue(clean.last())}"
    Canvas(modifier.fillMaxWidth().height(40.dp).semantics { contentDescription = description }) {
        if (shown.isEmpty()) return@Canvas
        val pad = 5.dp.toPx()
        val min = shown.min()
        val span = (shown.max() - min).takeIf { it > 0f }
        val step = (size.width - pad * 2) / (shown.size - 1).coerceAtLeast(1)
        val points = shown.mapIndexed { i, v ->
            val t = if (span == null) 0.5f else (v - min) / span
            Offset(pad + step * i, size.height - pad - t * (size.height - pad * 2))
        }
        val tangents = monotoneTangents(points.map { it.y })
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                val a = points[i - 1]
                val b = points[i]
                cubicTo(a.x + step / 3, a.y + tangents[i - 1] / 3, b.x - step / 3, b.y - tangents[i] / 3, b.x, b.y)
            }
        }
        drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color, pad * 0.8f, points.last())
    }
}
