package io.github.waadarsh.expressivecharts

import androidx.graphics.shapes.Morph
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.runtime.remember
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.motion
import io.github.waadarsh.expressivecharts.internal.morphPath

/** One step of a [Stepper]. [detail] is shown only when the steps are stacked. */
@Immutable
public data class Step(val title: String, val detail: String? = null)

/** How a [Stepper] lays out its steps. */
public enum class StepperOrientation {
    /** A row, or a column when text is large or a title would not fit on one line. */
    Auto,
    Horizontal,
    Vertical,
}

internal enum class StepState { Done, Current, Upcoming }

internal fun stepState(index: Int, current: Int): StepState = when {
    index < current -> StepState.Done
    index == current -> StepState.Current
    else -> StepState.Upcoming
}

internal fun stacksSteps(orientation: StepperOrientation, fontScale: Float, titlesFit: Boolean): Boolean = when (orientation) {
    StepperOrientation.Horizontal -> false
    StepperOrientation.Vertical -> true
    StepperOrientation.Auto -> fontScale >= 1.3f || !titlesFit
}

/**
 * Progress through a fixed set of steps.
 *
 * @param currentStepIndex the step in progress, from 0. The number of steps marks them all done.
 * @param onStepClick makes the step markers tappable.
 */
@Composable
public fun Stepper(
    steps: List<Step>,
    currentStepIndex: Int,
    modifier: Modifier = Modifier,
    orientation: StepperOrientation = StepperOrientation.Auto,
    onStepClick: ((Int) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val titleStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val slot = constraints.maxWidth / steps.size.coerceAtLeast(1)
        val fits = steps.all { measurer.measure(it.title, titleStyle).size.width <= slot - with(density) { 4.dp.roundToPx() } }
        if (stacksSteps(orientation, density.fontScale, fits)) {
            VerticalSteps(steps, currentStepIndex, onStepClick)
        } else {
            HorizontalSteps(steps, currentStepIndex, onStepClick)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HorizontalSteps(steps: List<Step>, current: Int, onClick: ((Int) -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth()) {
        steps.forEachIndexed { i, step ->
            // The line to the next step fills as this one is finished.
            val filled by animateFloatAsState(if (i < current) 1f else 0f, motion(MaterialTheme.motionScheme.slowSpatialSpec()), label = "line")
            Column(
                Modifier
                    .weight(1f)
                    .drawBehind {
                        if (i == steps.lastIndex) return@drawBehind
                        val y = 24.dp.toPx()
                        val sign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                        val from = size.width / 2 + sign * 24.dp.toPx()
                        val to = size.width / 2 + sign * (size.width - 24.dp.toPx())
                        if ((to - from) * sign <= 0f) return@drawBehind
                        drawLine(scheme.secondaryContainer, Offset(from, y), Offset(to, y), 3.dp.toPx(), StrokeCap.Round)
                        val share = filled.coerceIn(0f, 1f)
                        if (share > 0f) drawLine(scheme.primary, Offset(from, y), Offset(from + (to - from) * share, y), 3.dp.toPx(), StrokeCap.Round)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StepNode(i, step, stepState(i, current), steps.size, onClick)
                val ink by animateColorAsState(
                    if (i == current) scheme.primary else scheme.onSurface,
                    motion(MaterialTheme.motionScheme.fastEffectsSpec()),
                    label = "title",
                )
                Text(
                    step.title,
                    modifier = Modifier.padding(horizontal = 2.dp).clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ink,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VerticalSteps(steps: List<Step>, current: Int, onClick: ((Int) -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        steps.forEachIndexed { i, step ->
            val state = stepState(i, current)
            val line by animateColorAsState(
                if (i < current) scheme.primary else scheme.secondaryContainer,
                motion(MaterialTheme.motionScheme.slowEffectsSpec()),
                label = "line",
            )
            Row(Modifier.height(IntrinsicSize.Min)) {
                Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    StepNode(i, step, state, steps.size, onClick)
                    if (i < steps.lastIndex) {
                        Canvas(Modifier.width(3.dp).weight(1f).heightIn(min = 16.dp)) {
                            drawLine(line, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), size.width, StrokeCap.Round)
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(top = 12.dp, bottom = 12.dp).clearAndSetSemantics {}) {
                    Text(
                        step.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (state == StepState.Current) scheme.primary else scheme.onSurface,
                    )
                    val detail = if (state == StepState.Done) "Done" else step.detail
                    if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** A 48dp target: a tick when done, a cookie for the current step and a ring for the rest. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepNode(index: Int, step: Step, state: StepState, count: Int, onClick: ((Int) -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val size by animateDpAsState(if (state == StepState.Current) 36.dp else 32.dp, motion(MaterialTheme.motionScheme.fastSpatialSpec()), label = "node")
    // 0 is the current step's cookie, 1 the finished circle with its tick.
    val done by animateFloatAsState(if (state == StepState.Done) 1f else 0f, motion(MaterialTheme.motionScheme.fastSpatialSpec()), label = "done")
    val morph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Circle) }
    val measure = remember { PathMeasure() }
    val spoken = "Step ${index + 1} of $count: ${step.title}, " + when (state) {
        StepState.Done -> "completed"
        StepState.Current -> "current"
        StepState.Upcoming -> "not started"
    }
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button) { onClick(index) })
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            if (state == StepState.Upcoming) {
                drawCircle(scheme.outline, this.size.width / 2 - 2.dp.toPx(), style = Stroke(2.dp.toPx()))
            } else {
                val t = done.coerceIn(0f, 1f)
                drawPath(morphPath(morph, t, center, this.size.width), scheme.primary)
                if (t > 0f) {
                    val s = this.size.width
                    val tick = Path().apply {
                        moveTo(s * 0.3f, s * 0.52f)
                        lineTo(s * 0.44f, s * 0.65f)
                        lineTo(s * 0.7f, s * 0.37f)
                    }
                    measure.setPath(tick, false)
                    val drawn = Path()
                    measure.getSegment(0f, measure.length * t, drawn, true)
                    drawPath(drawn, scheme.onPrimary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
        if (state != StepState.Done) {
            // Sized in dp: the number has to stay inside its marker.
            Text(
                "${index + 1}",
                modifier = Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = with(LocalDensity.current) { 13.dp.toSp() },
                    lineHeight = with(LocalDensity.current) { 16.dp.toSp() },
                    fontWeight = FontWeight.Bold,
                ),
                color = if (state == StepState.Current) scheme.onPrimary else scheme.onSurfaceVariant,
            )
        }
    }
}
