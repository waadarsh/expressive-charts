package io.github.waadarsh.expressivecharts.internal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import io.github.waadarsh.expressivecharts.ChartColors
import io.github.waadarsh.expressivecharts.ExpressiveChartDefaults
import androidx.compose.ui.graphics.asComposePath
import kotlin.math.roundToInt

/** 0 to 1 entrance progress. Restarts when [key] changes; the default spring overshoots a little. */
@Composable
internal fun rememberReveal(key: Any?, spec: FiniteAnimationSpec<Float>? = null): State<Float> {
    val animatable = remember(key) { Animatable(0f) }
    LaunchedEffect(animatable) {
        animatable.animateTo(1f, spec ?: spring(dampingRatio = 0.75f, stiffness = 120f))
    }
    return animatable.asState()
}

/** Reports the position of a tap or a horizontal drag, leaving vertical scrolling to the parent. */
internal fun Modifier.chartPointer(key: Any?, onPoint: PointerInputScope.(position: Offset, isTap: Boolean) -> Unit): Modifier = this
    .pointerInput(key) {
        awaitEachGesture {
            awaitFirstDown()
            waitForUpOrCancellation()?.let { this@pointerInput.onPoint(it.position, true) }
        }
    }
    .pointerInput(key) {
        detectHorizontalDragGestures { change, _ -> this@pointerInput.onPoint(change.position, false) }
    }

/** The plot area of the last draw, read back by hit testing. */
internal class PlotRef {
    var rect: Rect = Rect.Zero
}

/** Tapping the selected item clears it; dragging never does. */
internal fun <T> toggled(current: T?, hit: T?, isTap: Boolean): T? = if (isTap && current == hit) null else hit

/** A [polygon] (normalised to 0..1, as MaterialShapes are) scaled to [size] around [center]. */
internal fun shapePath(polygon: RoundedPolygon, center: Offset, size: Float): Path {
    val path = polygon.toPath().asComposePath()
    val bounds = path.getBounds()
    val scale = size / maxOf(bounds.width, bounds.height)
    val matrix = Matrix()
    matrix.translate(center.x, center.y)
    matrix.scale(scale, scale)
    matrix.translate(-bounds.center.x, -bounds.center.y)
    path.transform(matrix)
    return path
}

/** A marker with a surface-coloured ring so overlapping marks stay separable. */
internal fun DrawScope.drawMarker(index: Int, center: Offset, size: Float, color: Color, ring: Color) {
    val path = shapePath(ExpressiveChartDefaults.markerShape(index), center, size)
    drawPath(path, ring, style = Stroke(width = 4.dp.toPx()))
    drawPath(path, color)
}

/** A floating value label near [anchor], kept inside the canvas. */
internal fun DrawScope.drawTooltip(
    measurer: TextMeasurer,
    text: String,
    anchor: Offset,
    colors: ChartColors,
    style: TextStyle,
) {
    val layout = measurer.measure(text, style.copy(color = colors.onTooltip))
    val padX = 12.dp.toPx()
    val padY = 8.dp.toPx()
    val w = layout.size.width + padX * 2
    val h = layout.size.height + padY * 2
    val x = (anchor.x - w / 2).coerceIn(0f, (size.width - w).coerceAtLeast(0f))
    val above = anchor.y - h - 12.dp.toPx()
    val y = if (above >= 0f) above else (anchor.y + 12.dp.toPx()).coerceAtMost(size.height - h)
    translate(x, y) {
        drawRoundRect(colors.tooltip, size = Size(w, h), cornerRadius = CornerRadius(16.dp.toPx()))
        drawText(layout, topLeft = Offset(padX, padY))
    }
}

/** Swatches use each series' marker shape, matching the plot. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChartLegend(labels: List<String>, colors: List<Color>, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        labels.forEachIndexed { i, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Canvas(Modifier.size(12.dp)) {
                    drawPath(shapePath(ExpressiveChartDefaults.markerShape(i), center, size.width), colors[i])
                }
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

internal fun Float.toIndex(count: Int): Int = roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))
