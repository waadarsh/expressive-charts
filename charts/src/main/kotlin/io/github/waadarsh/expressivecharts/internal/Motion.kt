package io.github.waadarsh.expressivecharts.internal

import androidx.compose.animation.core.snap
import io.github.waadarsh.expressivecharts.LocalChartAnimations
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember

/** Large movement (entrances, data changes), from the theme's motion scheme. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun slowSpatial(): FiniteAnimationSpec<Float> = motion(MaterialTheme.motionScheme.slowSpatialSpec())

/** Small, quick movement (selection), from the theme's motion scheme. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun fastSpatial(): FiniteAnimationSpec<Float> = motion(MaterialTheme.motionScheme.fastSpatialSpec())

/** Data moving to new values, from the theme's motion scheme. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun defaultSpatial(): FiniteAnimationSpec<Float> = motion(MaterialTheme.motionScheme.defaultSpatialSpec())

/** 0 to 1 while something is selected. An effects spring, so fading never overshoots. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberDim(active: Boolean): State<Float> =
    animateFloatAsState(if (active) 1f else 0f, motion(MaterialTheme.motionScheme.fastEffectsSpec<Float>()), label = "dim")

/** Opacity of a mark while [dim] runs towards muting the unselected ones. */
internal fun dimmedAlpha(isSelected: Boolean, dim: Float): Float = if (isSelected) 1f else 1f - 0.65f * dim.coerceIn(0f, 1f)

/** 0 to 1 entrance progress, restarting when [key] changes. */
@Composable
internal fun rememberReveal(key: Any?): State<Float> {
    val spec = slowSpatial()
    val still = !LocalChartAnimations.current
    val animatable = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(animatable) { animatable.animateTo(1f, spec) }
    return animatable.asState()
}

/** 0 to 1 each time something new is selected, so the selected mark can spring into shape. */
@Composable
internal fun rememberEmphasis(selected: Any?): State<Float> {
    val spec = fastSpatial()
    val still = !LocalChartAnimations.current
    val animatable = remember(selected) { Animatable(if (still && selected != null) 1f else 0f) }
    LaunchedEffect(animatable) { if (selected != null) animatable.animateTo(1f, spec) }
    return animatable.asState()
}

/** [spec], or an immediate jump while [LocalChartAnimations] is off. */
@Composable
internal fun <T> motion(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> = if (LocalChartAnimations.current) spec else snap()
