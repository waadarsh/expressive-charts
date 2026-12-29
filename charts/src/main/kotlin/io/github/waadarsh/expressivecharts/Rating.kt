package io.github.waadarsh.expressivecharts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import io.github.waadarsh.expressivecharts.internal.chartPointer
import io.github.waadarsh.expressivecharts.internal.formatValue
import io.github.waadarsh.expressivecharts.internal.motion
import io.github.waadarsh.expressivecharts.internal.ratingAt
import io.github.waadarsh.expressivecharts.internal.ratingFill
import io.github.waadarsh.expressivecharts.internal.shapePath

/** The mark a [Rating] is made of. */
public enum class RatingShape { Star, Heart, Sunny, Cookie }

/** Five points, the first one straight up. */
private val StarPolygon: RoundedPolygon by lazy {
    RoundedPolygon.star(
        numVerticesPerRadius = 5,
        radius = 1f,
        innerRadius = 0.5f,
        rounding = CornerRounding(0.14f),
        innerRounding = CornerRounding(0.1f),
    )
}

/**
 * A rating out of [max]. With [onValueChange] it can be tapped, or dragged across.
 *
 * @param allowHalfSteps pick and show halves.
 * @param color fill colour; primary by default, tertiary for hearts.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
public fun Rating(
    value: Float,
    modifier: Modifier = Modifier,
    onValueChange: ((Float) -> Unit)? = null,
    max: Int = 5,
    shape: RatingShape = RatingShape.Star,
    allowHalfSteps: Boolean = false,
    color: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val fill = color.takeOrElse { if (shape == RatingShape.Heart) scheme.tertiary else scheme.primary }
    val track = scheme.secondaryContainer
    val clean = if (value.isFinite()) value.coerceIn(0f, max.toFloat().coerceAtLeast(0f)) else 0f
    val shown by animateFloatAsState(clean, motion(MaterialTheme.motionScheme.fastSpatialSpec()), label = "rating")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val change by rememberUpdatedState(onValueChange)
    val current by rememberUpdatedState(clean)
    val step = if (allowHalfSteps) 0.5f else 1f
    val polygon = when (shape) {
        RatingShape.Star -> StarPolygon
        RatingShape.Heart -> MaterialShapes.Heart
        RatingShape.Sunny -> MaterialShapes.Sunny
        RatingShape.Cookie -> MaterialShapes.Cookie9Sided
    }
    // Counts choices made here, so a mark pops when picked and not when first shown.
    var picks by remember { mutableIntStateOf(0) }
    val popSpec = motion(MaterialTheme.motionScheme.fastSpatialSpec<Float>())
    fun pick(to: Float) {
        if (to != current) {
            picks++
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            change?.invoke(to)
        }
    }

    Row(
        modifier
            .semantics(mergeDescendants = true) {
                contentDescription = "Rating"
                stateDescription = "${formatValue(clean)} of $max"
                progressBarRangeInfo = ProgressBarRangeInfo(clean, 0f..max.toFloat())
                if (onValueChange != null) {
                    setProgress {
                        pick((kotlin.math.round(it / step) * step).coerceIn(0f, max.toFloat()))
                        true
                    }
                }
            }
            .then(
                if (onValueChange == null) {
                    Modifier
                } else {
                    Modifier.chartPointer(listOf(max, allowHalfSteps, rtl)) { p, _ ->
                        pick(ratingAt(p.x, size.width.toFloat(), max, allowHalfSteps, rtl))
                    }
                },
            ),
    ) {
        repeat(max) { i ->
            val pop = remember { Animatable(1f) }
            LaunchedEffect(picks) {
                if (picks > 0 && clean > i && clean <= i + 1) {
                    pop.animateTo(1.18f, popSpec)
                    pop.animateTo(1f, popSpec)
                } else {
                    pop.snapTo(1f)
                }
            }
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(32.dp)) {
                    val path = shapePath(polygon, center, size.width)
                    // A star's first vertex points right.
                    val turn = if (shape == RatingShape.Star) -90f else 0f
                    scale(pop.value, pop.value, center) {
                        drawContext.transform.rotate(turn, center)
                        drawPath(path, track)
                        drawContext.transform.rotate(-turn, center)
                        val share = ratingFill(shown, i)
                        if (share > 0f) {
                            val width = size.width * share
                            clipRect(left = if (rtl) size.width - width else 0f, right = if (rtl) size.width else width) {
                                drawContext.transform.rotate(turn, center)
                                drawPath(path, fill)
                                drawContext.transform.rotate(-turn, center)
                            }
                        }
                    }
                }
            }
        }
    }
}
