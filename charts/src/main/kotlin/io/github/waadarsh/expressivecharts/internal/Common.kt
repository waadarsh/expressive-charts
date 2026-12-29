package io.github.waadarsh.expressivecharts.internal

import androidx.graphics.shapes.Morph
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import io.github.waadarsh.expressivecharts.ExpressiveChartDefaults
import androidx.compose.ui.graphics.asComposePath
import kotlin.math.roundToInt

/**
 * Reports the position of a tap or a horizontal drag, leaving vertical scrolling to the parent.
 * With [drag] false only taps are taken, so horizontal drags reach the parent too.
 */
internal fun Modifier.chartPointer(
    key: Any?,
    drag: Boolean = true,
    onPoint: PointerInputScope.(position: Offset, isTap: Boolean) -> Unit,
): Modifier = this
    .pointerInput(key) {
        awaitEachGesture {
            awaitFirstDown()
            waitForUpOrCancellation()?.let { this@pointerInput.onPoint(it.position, true) }
        }
    }
    .pointerInput(key, drag) {
        if (drag) detectHorizontalDragGestures { change, _ -> this@pointerInput.onPoint(change.position, false) }
    }

/** The plot area of the last draw, read back by hit testing. */
internal class PlotRef {
    var rect: Rect = Rect.Zero
}

/** Tapping the selected item clears it; dragging never does. */
internal fun <T> toggled(current: T?, hit: T?, isTap: Boolean): T? = if (isTap && current == hit) null else hit

/** A tick each time the selection moves to another item. */
internal fun <T> HapticFeedback.tickOnChange(old: T?, new: T?) {
    if (old != new) performHapticFeedback(HapticFeedbackType.SegmentTick)
}

/** A [polygon] (normalised to 0..1, as MaterialShapes are) scaled to [size] around [center]. */
internal fun shapePath(polygon: RoundedPolygon, center: Offset, size: Float): Path =
    polygon.toPath().asComposePath().fit(center, size)

/** [morph] at [progress], between two polygons normalised to 0..1, sized as [shapePath] is. */
internal fun morphPath(morph: Morph, progress: Float, center: Offset, size: Float): Path =
    morph.toPath(progress).asComposePath().fit(center, size)

private fun Path.fit(center: Offset, size: Float): Path {
    val path = this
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
internal fun DrawScope.drawMarker(index: Int, center: Offset, size: Float, color: Color, halo: Color, ring: Float = 4.dp.toPx()) {
    val path = shapePath(ExpressiveChartDefaults.markerShape(index), center, size)
    drawPath(path, halo, style = Stroke(width = ring))
    drawPath(path, color)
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
                Text(label, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

internal fun Float.toIndex(count: Int): Int = roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))
