package io.github.waadarsh.expressivecharts.internal

import io.github.waadarsh.expressivecharts.LocalChartAnimations
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

private class Transition(initial: List<List<Float>>) {
    var from by mutableStateOf(initial)
    var to by mutableStateOf(initial)

    val progress: Animatable<Float, AnimationVector1D> = Animatable(1f)

    /** False between a new target arriving and the animation being rewound for it. */
    var rewound by mutableStateOf(true)

    fun current(): List<List<Float>> = blend(from, to, if (rewound) progress.value else 0f)
}

/** Returns [target], springing from whatever was on screen whenever it changes. */
@Composable
internal fun morphing(target: List<List<Float>>): List<List<Float>> {
    val spec = defaultSpatial()
    val state = remember { Transition(target) }
    if (!LocalChartAnimations.current) {
        state.from = target
        state.to = target
        state.rewound = true
        return target
    }
    if (target != state.to) {
            // Capture what is visible now, so an interrupted animation continues without a jump.
            state.from = state.current()
            state.to = target
            state.rewound = false
    }
    LaunchedEffect(target) {
        if (!state.rewound) {
            state.progress.snapTo(0f)
            state.rewound = true
        }
        state.progress.animateTo(1f, spec)
    }
    return state.current()
}
