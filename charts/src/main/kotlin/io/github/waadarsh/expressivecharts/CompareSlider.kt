package io.github.waadarsh.expressivecharts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.PlotRef
import io.github.waadarsh.expressivecharts.internal.Readout
import io.github.waadarsh.expressivecharts.internal.chartPointer
import io.github.waadarsh.expressivecharts.internal.dimmedAlpha
import io.github.waadarsh.expressivecharts.internal.drawBar
import io.github.waadarsh.expressivecharts.internal.drawEmpty
import io.github.waadarsh.expressivecharts.internal.drawFrame
import io.github.waadarsh.expressivecharts.internal.drawGoal
import io.github.waadarsh.expressivecharts.internal.formatValue
import io.github.waadarsh.expressivecharts.internal.niceScale
import io.github.waadarsh.expressivecharts.internal.rememberDim
import io.github.waadarsh.expressivecharts.internal.rememberReveal
import io.github.waadarsh.expressivecharts.internal.signedChange
import io.github.waadarsh.expressivecharts.internal.stepThrough
import io.github.waadarsh.expressivecharts.internal.ticksFor
import io.github.waadarsh.expressivecharts.internal.toggled
import io.github.waadarsh.expressivecharts.internal.wholeTicks
import io.github.waadarsh.expressivecharts.internal.y
import kotlin.math.abs

/** The divider stays far enough from the edges to be grabbed. */
private val Reach = 0.08f..0.92f

/** "Thu · Nov 9 vs Dec 12 (+3)". */
internal fun compareReadout(
    label: String,
    beforeLabel: String,
    before: Float?,
    afterLabel: String,
    after: Float?,
    format: (Float) -> String,
): String {
    val a = before?.takeIf { it.isFinite() }
    val b = after?.takeIf { it.isFinite() }
    val change = if (a != null && b != null) " (" + signedChange(format(abs(b - a)), (b - a).toDouble()) + ")" else ""
    return "$label  ·  $beforeLabel ${format(a ?: Float.NaN)} vs $afterLabel ${format(b ?: Float.NaN)}$change"
}

/**
 * Two sets of bars on one shared axis, split by a divider: [beforeData] to its left and
 * [afterData] to its right. Drag the divider's handle; tap a bar to compare that category.
 *
 * @param yRange the axis for both sets; null covers both and the goal.
 * @param position where the divider starts, as a fraction of the width.
 */
@Composable
public fun CompareSlider(
    beforeData: List<Float>,
    afterData: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    beforeLabel: String = "Before",
    afterLabel: String = "After",
    yRange: ClosedFloatingPointRange<Float>? = null,
    goal: Goal? = null,
    position: Float = 0.5f,
    onPositionChange: ((Float) -> Unit)? = null,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
    valueFormatter: (Float) -> String = ::formatValue,
    height: Dp = ExpressiveChartDefaults.Height,
    loading: Boolean = false,
) {
    if (loading) {
        LoadingChart(SkeletonKind.Bars, modifier, height, SkeletonHeader.Key, SkeletonHeader.Readout)
        return
    }
    val count = maxOf(labels.size, beforeData.size, afterData.size)
    val names = List(count) { labels.getOrNull(it) ?: "${it + 1}" }
    val reveal by rememberReveal(Unit)
    var at by remember(position) { mutableFloatStateOf(position.coerceIn(Reach)) }
    var selected by remember(beforeData, afterData) { mutableStateOf<Int?>(null) }
    val dim by rememberDim(selected != null)
    val haptics = LocalHapticFeedback.current
    val plotRef = remember { PlotRef() }
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val scheme = MaterialTheme.colorScheme
    val beforeColor = scheme.outline
    val afterColor = colors.seriesColor(0)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val values = (beforeData + afterData).filter { it.isFinite() }
    val extremes = values + listOfNotNull(goal?.value?.takeIf { it.isFinite() })
    val fitted = niceScale(
        yRange?.start ?: minOf(0f, extremes.minOrNull() ?: 0f),
        yRange?.endInclusive ?: maxOf(0f, extremes.maxOrNull() ?: 1f),
        ticksFor(height.value),
    )
    val scale = fitted.copy(ticks = wholeTicks(fitted, values))

    fun read(i: Int) = compareReadout(names[i], beforeLabel, beforeData.getOrNull(i), afterLabel, afterData.getOrNull(i), valueFormatter)
    fun select(x: Float) {
        val r = plotRef.rect
        if (count == 0 || r.width <= 0f) return
        val next = toggled(selected, ((x - r.left) / (r.width / count)).toInt().coerceIn(0, count - 1), true)
        if (next != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        selected = next
    }
    fun move(to: Float) {
        at = to.coerceIn(Reach)
        onPositionChange?.invoke(at)
    }

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The pills sit on the side of the divider their bars are on.
            Pill(beforeLabel, scheme.surfaceContainerHighest, scheme.onSurface, beforeColor)
            // Takes only the room the pills leave, and wraps there.
            Text(
                if (goal == null || goal.label.isEmpty()) "" else "- - ${goal.label}",
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                color = colors.label,
                textAlign = TextAlign.Center,
            )
            Pill(afterLabel, scheme.primaryContainer, scheme.onPrimaryContainer, afterColor)
        }
        Readout(selected?.takeIf { it < count }?.let(::read) ?: "Tap a bar to compare")
        BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
            val width = constraints.maxWidth.toFloat()
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .semantics { contentDescription = "Comparison of $beforeLabel and $afterLabel. " + List(count, ::read).joinToString(". ") }
                    .stepThrough(count, selected, ::read) { selected = it }
                    .chartPointer(Triple(beforeData, afterData, labels), drag = false) { p, _ -> select(p.x) },
            ) {
                val plot = drawFrame(measurer, scale, colors, textStyle, names, slotted = true, keepAll = true, format = valueFormatter)
                plotRef.rect = plot
                if (count == 0) {
                    drawEmpty(measurer, colors, textStyle)
                    return@Canvas
                }
                val slot = plot.width / count
                val bar = minOf(slot * 0.62f, 40.dp.toPx())
                val zero = scale.y(0f.coerceIn(scale.min, scale.max), plot)
                val divider = size.width * at
                // Each set is clipped to its own side, so the two never overlap.
                fun side(data: List<Float>, color: Color, from: Float, to: Float) = clipRect(from, 0f, to, size.height) {
                    data.forEachIndexed { i, v ->
                        if (!v.isFinite()) return@forEachIndexed
                        val x = plot.left + slot * (i + 0.5f) - bar / 2
                        val top = scale.y(v.coerceIn(scale.min, scale.max), plot)
                        val end = zero + (top - zero) * reveal
                        if (abs(end - zero) < 0.5f) return@forEachIndexed
                        val rect = Rect(x, minOf(end, zero), x + bar, maxOf(end, zero))
                        drawBar(rect, color.copy(alpha = dimmedAlpha(selected == null || selected == i, dim)), end < zero, 6.dp.toPx(), 2.dp.toPx())
                    }
                }
                // In right-to-left layouts "before" is on the right, matching its pill.
                side(beforeData, beforeColor, if (rtl) divider else 0f, if (rtl) size.width else divider)
                side(afterData, afterColor, if (rtl) 0f else divider, if (rtl) divider else size.width)
                goal?.let { drawGoal(it, scale, plot, colors) }
            }
            if (count > 0) {
                Handle(
                    position = at,
                    width = width,
                    label = "Divider between $beforeLabel and $afterLabel",
                    plot = plotRef,
                    onMove = ::move,
                    onTap = ::select,
                )
            }
        }
    }
}

@Composable
private fun Pill(text: String, container: Color, ink: Color, swatch: Color) {
    Row(
        Modifier.background(container, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.width(8.dp).height(8.dp)) { drawCircle(swatch) }
        Text(text, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1, softWrap = false)
    }
}

/** The divider line and its grip, in a 48dp column that is the only part that drags. */
@Composable
private fun Handle(position: Float, width: Float, label: String, plot: PlotRef, onMove: (Float) -> Unit, onTap: (Float) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val half = with(density) { 24.dp.toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val left = width * position - half
    val current by rememberUpdatedState(position)
    val move by rememberUpdatedState(onMove)
    val tap by rememberUpdatedState(onTap)
    val from by rememberUpdatedState(left)
    Box(
        Modifier
            // Offsets are mirrored in right-to-left layouts, so measure from the other edge there.
            .offset(x = with(density) { (if (rtl) width - left - half * 2 else left).toDp() })
            .width(48.dp)
            .fillMaxHeight()
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(position, Reach)
                setProgress {
                    onMove(it)
                    true
                }
            }
            // A tap on the handle still picks the bar under it.
            .pointerInput(width) { detectTapGestures { tap(from + it.x) } }
            .pointerInput(width) {
                var dragged = 0f
                detectHorizontalDragGestures(onDragStart = { dragged = current }) { change, amount ->
                    change.consume()
                    dragged = (dragged + amount / width).coerceIn(Reach)
                    move(dragged)
                }
            },
    ) {
        Canvas(Modifier.width(48.dp).fillMaxHeight()) {
            // Stops at the axis, so it never crosses a category name.
            val bottom = plot.rect.bottom.takeIf { it > 0f } ?: size.height
            drawLine(scheme.onSurface, Offset(size.width / 2, 0f), Offset(size.width / 2, bottom), 2.dp.toPx())
            val grip = Size(28.dp.toPx(), 40.dp.toPx())
            val corner = Offset((size.width - grip.width) / 2, (bottom - grip.height) / 2)
            drawRoundRect(scheme.onSurface, corner, grip, CornerRadius(14.dp.toPx()))
            val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            listOf(-1f, 1f).forEach { sign ->
                val middle = bottom / 2
                val tip = center.x + sign * 9.dp.toPx()
                val back = center.x + sign * 4.dp.toPx()
                val chevron = androidx.compose.ui.graphics.Path().apply {
                    moveTo(back, middle - 5.dp.toPx())
                    lineTo(tip, middle)
                    lineTo(back, middle + 5.dp.toPx())
                }
                drawPath(chevron, scheme.surface, style = stroke)
            }
        }
    }
}
