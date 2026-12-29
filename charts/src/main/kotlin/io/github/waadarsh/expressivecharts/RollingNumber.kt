package io.github.waadarsh.expressivecharts

import io.github.waadarsh.expressivecharts.internal.motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import io.github.waadarsh.expressivecharts.internal.clampedTextPx
import io.github.waadarsh.expressivecharts.internal.countdownText
import io.github.waadarsh.expressivecharts.internal.isRising
import io.github.waadarsh.expressivecharts.internal.rollTarget
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.coroutines.launch

/** What a [CountdownDisplay] shows. */
public enum class CountdownFormat { MinutesSeconds, HoursMinutesSeconds }

/**
 * A number whose digits roll to their new values with a little bounce. It is always one line:
 * it stops growing at large text sizes and shrinks to fit a narrow space.
 *
 * @param value the text to show, already formatted, such as "2,045".
 */
@Composable
public fun RollingNumber(
    value: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val last = remember { arrayOf(value, value) }
    // The direction is fixed when the value changes, not on every recomposition.
    if (last[1] != value) {
        last[0] = last[1]
        last[1] = value
    }
    RollingText(value, isRising(last[0], value), motion(spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow)), style, color, modifier)
}

/**
 * Time left, rolling down. It only shows [remaining]; the caller counts. Ticks settle without
 * bounce, which would be tiring once a second.
 */
@Composable
public fun CountdownDisplay(
    remaining: Duration,
    modifier: Modifier = Modifier,
    format: CountdownFormat = CountdownFormat.MinutesSeconds,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val text = countdownText(remaining, format == CountdownFormat.HoursMinutesSeconds)
    RollingText(text, up = false, motion(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)), style, color, modifier)
}

@Composable
private fun RollingText(
    text: String,
    up: Boolean,
    spec: FiniteAnimationSpec<Float>,
    style: TextStyle,
    color: Color,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val base: TextUnit = if (style.fontSize.isSpecified) style.fontSize else 45.sp
    // Large display text is clamped; the line height is scaled with it.
    val px = with(density) { clampedTextPx(base.toPx(), base.value * this.density) }
    val shrink = with(density) { px / base.toPx() }
    val drawn = style.copy(
        color = color,
        fontSize = base * shrink,
        lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * shrink else TextUnit.Unspecified,
        fontWeight = style.fontWeight ?: FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val measurer = rememberTextMeasurer()
    val digits = remember(drawn, density) { List(10) { measurer.measure(it.toString(), drawn) } }
    val others = remember(drawn, density, text) { text.map { if (it.isDigit()) null else measurer.measure(it.toString(), drawn) } }

    // Keyed from the right, so digits keep their place when the number grows.
    val columns = remember { DigitColumns() }
    val slots = text.mapIndexed { i, char ->
        char.digitToIntOrNull()?.let { digit -> columns.at(text.length - i, digit) to digit }
    }
    LaunchedEffect(text) {
        slots.filterNotNull().forEach { (column, digit) ->
            launchRoll(column, digit, up, spec)
        }
    }

    val line = digits[0].size.height
    val width = text.indices.sumOf { others[it]?.size?.width ?: digits[0].size.width }
    val margin = (px * 0.15f).roundToInt()
    val height = line + margin * 2
    Canvas(
        modifier
            .clearAndSetSemantics { contentDescription = text }
            .layout { measurable, constraints ->
                // Narrower than the text: scale the whole line down rather than clip or wrap.
                val fit = if (width > 0 && constraints.maxWidth < width) constraints.maxWidth / width.toFloat() else 1f
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(width, height))
                val w = (width * fit).roundToInt()
                val h = (height * fit).roundToInt()
                layout(w, h) {
                    placeable.placeWithLayer((w - width) / 2, (h - height) / 2) {
                        scaleX = fit
                        scaleY = fit
                    }
                }
            }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                clip = true
            }
            .size(with(density) { width.toDp() }, with(density) { height.toDp() }),
    ) {
        var x = 0f
        text.indices.forEach { i ->
            val still = others[i]
            val slot = slots[i]
            if (still != null) {
                drawText(still, topLeft = Offset(x, margin.toFloat()))
                x += still.size.width
            } else if (slot != null) {
                val at = slot.first.value
                val below = floor(at)
                val shift = (at - below) * line
                drawText(digits[below.toInt().mod(10)], topLeft = Offset(x, margin - shift))
                drawText(digits[(below.toInt() + 1).mod(10)], topLeft = Offset(x, margin - shift + line))
                x += digits[0].size.width
            }
        }
        // Digits fade through the margins, so a resting one is never dimmed.
        val edge = margin / size.height
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, edge to Color.Black, 1f - edge to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }
}

/** One animation per digit place, outliving changes to the text. */
private class DigitColumns {
    private val places = mutableMapOf<Int, Animatable<Float, AnimationVector1D>>()

    fun at(place: Int, digit: Int): Animatable<Float, AnimationVector1D> = places.getOrPut(place) { Animatable(digit.toFloat()) }
}

private fun kotlinx.coroutines.CoroutineScope.launchRoll(
    column: Animatable<Float, AnimationVector1D>,
    digit: Int,
    up: Boolean,
    spec: FiniteAnimationSpec<Float>,
) {
    if (column.targetValue.roundToInt().mod(10) == digit) return
    launch {
        column.animateTo(rollTarget(column.targetValue, digit, up), spec)
        column.snapTo(digit.toFloat())
    }
}
