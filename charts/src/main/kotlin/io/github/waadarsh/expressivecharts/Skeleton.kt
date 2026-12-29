package io.github.waadarsh.expressivecharts

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.shapePath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Placeholders for while data is on its way. Charts also take `loading = true`, which keeps their
 * own layout; use these when there is no chart to build yet.
 */
public object ChartSkeleton {
    /** A line chart: grid lines and a thick rounded line. */
    @Composable
    public fun Line(modifier: Modifier = Modifier, height: Dp = ExpressiveChartDefaults.Height) {
        SkeletonPlot(SkeletonKind.Line, modifier.fillMaxWidth().height(height).loadingSemantics())
    }

    /** A bar chart. */
    @Composable
    public fun Bar(modifier: Modifier = Modifier, height: Dp = ExpressiveChartDefaults.Height) {
        SkeletonPlot(SkeletonKind.Bars, modifier.fillMaxWidth().height(height).loadingSemantics())
    }

    /** A donut chart with its legend beside it. */
    @Composable
    public fun Donut(modifier: Modifier = Modifier, height: Dp = 96.dp) {
        val phase = rememberShimmer()
        val (base, glint) = shimmerColors()
        Row(modifier.fillMaxWidth().loadingSemantics(), verticalAlignment = Alignment.CenterVertically) {
            SkeletonPlot(SkeletonKind.Donut, Modifier.size(height))
            Spacer(Modifier.width(16.dp))
            Canvas(Modifier.weight(1f).height(52.dp)) {
                val brush = shimmerBrush(phase.value, size.width, base, glint)
                listOf(0.7f, 0.55f, 0.4f).forEachIndexed { i, share ->
                    drawRoundRect(brush, Offset(0f, i * 20.dp.toPx()), Size(size.width * share, 12.dp.toPx()), CornerRadius(6.dp.toPx()))
                }
            }
        }
    }

    /** A [io.github.waadarsh.expressivecharts.MetricTile] with its cookie badge. */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    public fun MetricTile(modifier: Modifier = Modifier) {
        val phase = rememberShimmer()
        val scheme = MaterialTheme.colorScheme
        val base = scheme.surfaceContainerHighest
        val glint = lerp(base, scheme.onSurface, 0.1f)
        Box(
            modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh)
                .loadingSemantics()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Canvas(Modifier.fillMaxWidth().height(44.dp)) {
                val brush = shimmerBrush(phase.value, size.width, base, glint)
                val badge = 44.dp.toPx()
                val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                fun x(start: Float, width: Float) = if (rtl) size.width - start - width else start
                drawPath(shapePath(MaterialShapes.Cookie9Sided, Offset(x(0f, badge) + badge / 2, badge / 2), badge), brush)
                val start = badge + 12.dp.toPx()
                val room = size.width - start
                drawRoundRect(brush, Offset(x(start, room * 0.4f), 6.dp.toPx()), Size(room * 0.4f, 10.dp.toPx()), CornerRadius(5.dp.toPx()))
                drawRoundRect(brush, Offset(x(start, room * 0.6f), 22.dp.toPx()), Size(room * 0.6f, 20.dp.toPx()), CornerRadius(8.dp.toPx()))
            }
        }
    }
}

/**
 * Replaces the content with a shimmering [shape] of the same size while [visible]. The content is
 * still laid out, so nothing moves when it arrives.
 */
@Composable
public fun Modifier.skeleton(visible: Boolean, shape: Shape = MaterialTheme.shapes.small): Modifier {
    if (!visible) return this
    val phase = rememberShimmer()
    val (base, glint) = shimmerColors()
    return loadingSemantics().drawWithContent {
        drawOutline(shape.createOutline(size, layoutDirection, this), shimmerBrush(phase.value, size.width, base, glint))
    }
}

private fun Modifier.loadingSemantics(): Modifier = clearAndSetSemantics { contentDescription = "Loading" }

/** A highlight that crosses left to right. It stays off screen when animations are turned off. */
@Composable
private fun rememberShimmer(): State<Float> {
    // Resting at the end leaves the highlight off screen.
    if (!LocalChartAnimations.current) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition(label = "shimmer")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "shimmer")
}

@Composable
private fun shimmerColors(): Pair<Color, Color> {
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    return base to lerp(base, MaterialTheme.colorScheme.onSurface, 0.1f)
}

private fun shimmerBrush(phase: Float, width: Float, base: Color, glint: Color): Brush {
    val band = (width * 0.3f).coerceAtLeast(1f)
    val at = -band + (width + band * 2) * phase
    return Brush.linearGradient(listOf(base, glint, base), start = Offset(at - band, 0f), end = Offset(at + band, band * 0.3f))
}

internal enum class SkeletonKind { Line, Bars, Pie, Donut, Gauge, Scatter, Rows, Grid, Radar }

/** What a chart shows above its plot, so a loading chart is the same height as a loaded one. */
internal enum class SkeletonHeader {
    /** The large value of a single series. */
    Headline,

    /** A legend that doubles as a readout. */
    Legend,

    /** A plain legend. */
    Key,

    /** The readout line. */
    Readout,
}

/** The `loading = true` form of a chart. */
@Composable
internal fun LoadingChart(
    kind: SkeletonKind,
    modifier: Modifier,
    height: Dp,
    vararg headers: SkeletonHeader,
) {
    Column(modifier.loadingSemantics()) {
        headers.forEach { SkeletonHeaderLine(it) }
        SkeletonPlot(kind, Modifier.fillMaxWidth().height(height))
    }
}

@Composable
private fun SkeletonHeaderLine(header: SkeletonHeader) {
    val type = MaterialTheme.typography
    val style = when (header) {
        SkeletonHeader.Headline -> type.headlineLarge
        SkeletonHeader.Readout -> type.titleSmall
        else -> type.labelMedium
    }
    val minimum = if (header == SkeletonHeader.Legend || header == SkeletonHeader.Readout) 28.dp else 0.dp
    Box(Modifier.padding(bottom = 8.dp).heightIn(min = minimum), contentAlignment = Alignment.CenterStart) {
        // An empty line of the real text style holds the real height at any font size.
        Text(" ", style = style)
        val width = if (header == SkeletonHeader.Headline) 96.dp else 160.dp
        Spacer(Modifier.width(width).height(if (header == SkeletonHeader.Headline) 24.dp else 12.dp).skeleton(true, CircleShape))
    }
}

@Composable
internal fun SkeletonPlot(kind: SkeletonKind, modifier: Modifier) {
    val phase = rememberShimmer()
    val (base, glint) = shimmerColors()
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val brush = shimmerBrush(phase.value, size.width, base, glint)
        when (kind) {
            SkeletonKind.Line -> {
                gridLines(grid)
                drawPath(wave(), brush, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(brush, 5.dp.toPx(), Offset(size.width - 6.dp.toPx(), size.height * 0.2f))
            }
            SkeletonKind.Bars -> {
                gridLines(grid)
                val shares = listOf(0.45f, 0.7f, 0.55f, 0.85f, 0.6f, 0.95f)
                val slot = size.width / shares.size
                val width = minOf(slot * 0.68f, 40.dp.toPx())
                shares.forEachIndexed { i, share ->
                    val tall = size.height * share * 0.9f
                    drawRoundRect(brush, Offset(slot * i + (slot - width) / 2, size.height - tall), Size(width, tall), CornerRadius(6.dp.toPx()))
                }
            }
            SkeletonKind.Pie -> drawCircle(brush, size.minDimension / 2f - 8.dp.toPx())
            SkeletonKind.Donut -> {
                val thick = size.minDimension * 0.17f
                drawCircle(brush, size.minDimension / 2f - thick / 2 - 2.dp.toPx(), style = Stroke(thick))
            }
            SkeletonKind.Gauge -> {
                val thick = minOf(18.dp.toPx(), size.minDimension * 0.085f)
                val radius = size.minDimension / 2f - thick
                drawArc(brush, 135f, 270f, false, center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(thick, cap = StrokeCap.Round))
            }
            SkeletonKind.Scatter -> {
                gridLines(grid)
                repeat(18) { i ->
                    val x = size.width * (0.06f + 0.88f * ((i * 7) % 18) / 17f)
                    val y = size.height * (0.12f + 0.76f * ((i * 11) % 13) / 12f)
                    drawCircle(brush, 5.dp.toPx(), Offset(x, y))
                }
            }
            SkeletonKind.Rows -> {
                val rows = (size.height / 48.dp.toPx()).toInt().coerceAtLeast(1)
                val row = size.height / rows
                repeat(rows) { i ->
                    val share = 1f - 0.6f * i / rows
                    drawRoundRect(brush, Offset(0f, row * i + row * 0.2f), Size(size.width * share, row * 0.5f), CornerRadius(row * 0.25f))
                }
            }
            SkeletonKind.Grid -> {
                val rows = 5
                val columns = 7
                val gap = 3.dp.toPx()
                val cell = Size((size.width - gap * (columns - 1)) / columns, (size.height - gap * (rows - 1)) / rows)
                repeat(rows) { r ->
                    repeat(columns) { c ->
                        drawRoundRect(brush, Offset(c * (cell.width + gap), r * (cell.height + gap)), cell, CornerRadius(8.dp.toPx()))
                    }
                }
            }
            SkeletonKind.Radar -> {
                val radius = size.minDimension / 2f - 20.dp.toPx()
                listOf(1f, 0.66f, 0.33f).forEach { share ->
                    val path = Path()
                    for (i in 0 until 5) {
                        val a = -PI / 2 + 2 * PI * i / 5
                        val p = center + Offset((radius * share * cos(a)).toFloat(), (radius * share * sin(a)).toFloat())
                        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    path.close()
                    drawPath(path, brush, style = Stroke(3.dp.toPx()))
                }
            }
        }
    }
}

private fun DrawScope.gridLines(color: Color) {
    for (i in 0..3) {
        val y = (size.height - 1.dp.toPx()) * i / 3
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }
}

private fun DrawScope.wave(): Path = Path().apply {
    val w = size.width - 6.dp.toPx()
    val h = size.height
    moveTo(6.dp.toPx(), h * 0.72f)
    cubicTo(w * 0.18f, h * 0.45f, w * 0.3f, h * 0.68f, w * 0.46f, h * 0.42f)
    cubicTo(w * 0.62f, h * 0.2f, w * 0.76f, h * 0.48f, w, h * 0.2f)
}
