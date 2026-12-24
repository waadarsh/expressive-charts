package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/**
 * Lets screen readers walk the marks one at a time: "Next item" and "Previous item" select them,
 * and the selected one is announced as the chart's state.
 */
internal fun Modifier.stepThrough(
    count: Int,
    selected: Int?,
    describe: (Int) -> String,
    onSelect: (Int) -> Unit,
): Modifier = if (count <= 0) this else semantics {
    stateDescription = selected?.takeIf { it < count }?.let(describe) ?: ""
    customActions = listOf(
        CustomAccessibilityAction("Next item") {
            onSelect(if (selected == null) 0 else (selected + 1) % count)
            true
        },
        CustomAccessibilityAction("Previous item") {
            onSelect(if (selected == null) count - 1 else (selected - 1 + count) % count)
            true
        },
    )
}
