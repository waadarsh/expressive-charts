package io.github.waadarsh.expressivecharts

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.shapePath

/** A state of health. Each has its own shape, so colour is never the only cue. */
public enum class Status { Live, Ok, Warn, Error, Off }

internal val Status.spoken: String
    get() = when (this) {
        Status.Live -> "Live"
        Status.Ok -> "OK"
        Status.Warn -> "Warning"
        Status.Error -> "Error"
        Status.Off -> "Off"
    }

/**
 * A small mark for [status]. [Status.Live] is a ringed dot with a pulse; without motion the ring
 * remains, so it still differs from [Status.Ok].
 *
 * @param contentDescription what a screen reader says; null when the text beside it says it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
public fun StatusDot(status: Status, modifier: Modifier = Modifier, contentDescription: String? = status.spoken) {
    val scheme = MaterialTheme.colorScheme
    val pulse = rememberPulse(status == Status.Live && LocalChartAnimations.current)
    val described = if (contentDescription == null) Modifier else Modifier.semantics { this.contentDescription = contentDescription }
    Canvas(modifier.then(described).size(20.dp)) {
        when (status) {
            Status.Live -> {
                val t = pulse.value
                if (t < 1f) {
                    // A ring, not a disc, so nothing is laid over the dot.
                    drawCircle(scheme.primary.copy(alpha = 0.5f * (1f - t)), (7f + 4f * t).dp.toPx(), style = Stroke(1.5.dp.toPx()))
                }
                drawCircle(scheme.primary, 7.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                drawCircle(scheme.primary, 3.5.dp.toPx())
            }
            Status.Ok -> drawCircle(scheme.primary, 7.dp.toPx())
            Status.Warn -> drawPath(shapePath(MaterialShapes.Triangle, center, 16.dp.toPx()), scheme.tertiary)
            Status.Error -> drawPath(shapePath(MaterialShapes.Diamond, center, 16.dp.toPx()), scheme.error)
            Status.Off -> drawCircle(scheme.outline, 5.5.dp.toPx(), style = Stroke(2.5.dp.toPx()))
        }
    }
}

/** A [StatusDot] with a name and a line of detail. */
@Composable
public fun StatusRow(title: String, detail: String?, status: Status, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(status)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 0 to 1 while running, resting at 1 otherwise. */
@Composable
private fun rememberPulse(running: Boolean): State<Float> {
    if (!running) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition(label = "live")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing)), label = "live")
}
