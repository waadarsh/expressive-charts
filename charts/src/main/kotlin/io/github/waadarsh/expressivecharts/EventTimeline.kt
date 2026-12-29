package io.github.waadarsh.expressivecharts

import io.github.waadarsh.expressivecharts.internal.rememberPulse
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import io.github.waadarsh.expressivecharts.internal.LARGE_TEXT
import io.github.waadarsh.expressivecharts.internal.motion
import io.github.waadarsh.expressivecharts.internal.shapePath

/** Where a [TimelineEvent] stands. */
public enum class EventState { Done, Current, Upcoming }

/**
 * One entry of an [EventTimeline].
 *
 * @param time shown beside the title, already formatted.
 * @param shape the marker; a circle when null. Use it to tell kinds of event apart.
 * @param color the marker's colour; the theme's primary when unspecified.
 */
@Immutable
public data class TimelineEvent(
    val time: String,
    val title: String,
    val detail: String? = null,
    val shape: RoundedPolygon? = null,
    val color: Color = Color.Unspecified,
    val state: EventState = EventState.Done,
)

/**
 * A vertical list of events joined by a line, which turns dashed where it reaches what has not
 * happened yet. The current marker gives off a slow halo, and when an event is reached the line
 * fills towards it. At large text sizes the time moves above the title.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
public fun EventTimeline(events: List<TimelineEvent>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val density = LocalDensity.current
    val stacked = density.fontScale >= LARGE_TEXT
    val timeStyle = type.labelMedium.copy(fontFeatureSettings = "tnum")
    val measurer = rememberTextMeasurer()
    // One width for every time, so the line stays straight.
    val timeWidth = with(density) { (events.maxOfOrNull { measurer.measure(it.time, timeStyle).size.width } ?: 0).toDp() }
    // Tall enough to sit level with the first line of text.
    val firstLine = with(density) { (if (stacked) timeStyle else type.bodyMedium).lineHeight.toDp() }

    Column(modifier.fillMaxWidth()) {
        events.forEachIndexed { i, event ->
            val current = event.state == EventState.Current
            val upcoming = event.state == EventState.Upcoming
            val next = events.getOrNull(i + 1)
            val color by animateColorAsState(event.color.takeOrElse { scheme.primary }, motion(MaterialTheme.motionScheme.fastEffectsSpec()), label = "marker")
            val markerSize by animateDpAsState(if (current) 22.dp else 16.dp, motion(MaterialTheme.motionScheme.defaultSpatialSpec()), label = "size")
            // How much of the line to the next event is solid.
            val filled by animateFloatAsState(
                if (next?.state == EventState.Upcoming) 0f else 1f,
                motion(MaterialTheme.motionScheme.defaultSpatialSpec()),
                label = "line",
            )
            val halo = rememberPulse(current && LocalChartAnimations.current, millis = 2400)
            Row(
                Modifier
                    .height(IntrinsicSize.Min)
                    .semantics(mergeDescendants = true) {
                        if (current) stateDescription = "current"
                        if (upcoming) stateDescription = "upcoming"
                    },
            ) {
                if (!stacked) {
                    Text(
                        event.time,
                        modifier = Modifier.width(timeWidth + 2.dp),
                        style = timeStyle,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.width(24.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(24.dp, maxOf(24.dp, firstLine)), contentAlignment = Alignment.Center) {
                        val shape = event.shape ?: MaterialShapes.Circle
                        val ring = scheme.outline
                        Canvas(Modifier.size(24.dp)) {
                            val t = halo.value
                            if (current && t < 1f) {
                                // A ring outside the marker, so nothing is laid over it.
                                drawCircle(color.copy(alpha = 0.45f * (1f - t)), (12f + 4f * t).dp.toPx(), style = Stroke(2.dp.toPx()))
                            }
                            if (upcoming) {
                                drawCircle(ring, 7.dp.toPx(), style = Stroke(2.dp.toPx()))
                            } else {
                                drawPath(shapePath(shape, center, markerSize.toPx()), color)
                            }
                        }
                    }
                    if (next != null) {
                        val ahead = scheme.outline
                        val passed = scheme.primary
                        Canvas(Modifier.width(3.dp).weight(1f).padding(vertical = 3.dp)) {
                            val x = size.width / 2
                            val reach = size.height * filled.coerceIn(0f, 1f)
                            if (reach < size.height) {
                                val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                                drawLine(ahead, Offset(x, reach), Offset(x, size.height), size.width, pathEffect = dashes)
                            }
                            if (reach > 0f) drawLine(passed, Offset(x, 0f), Offset(x, reach), size.width, StrokeCap.Round)
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(bottom = if (next == null) 0.dp else 14.dp)) {
                    if (stacked) Text(event.time, style = timeStyle, color = scheme.onSurfaceVariant)
                    Text(
                        event.title,
                        style = type.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (current) scheme.primary else scheme.onSurface,
                    )
                    val detail = listOfNotNull(event.detail, "current".takeIf { current }).joinToString("  ·  ")
                    if (detail.isNotEmpty()) Text(detail, style = type.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}
