package io.github.waadarsh.expressivecharts.internal

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember

/** Runs from 0 to 1 again and again while [running]; otherwise rests at 1, where nothing is drawn. */
@Composable
internal fun rememberPulse(running: Boolean, millis: Int = 1800): State<Float> {
    if (!running) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition(label = "pulse")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearOutSlowInEasing)), label = "pulse")
}
