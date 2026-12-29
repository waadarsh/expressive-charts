package io.github.waadarsh.expressivecharts.internal

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The selected mark's values, on a line of their own above the plot so they never cover it.
 * The line keeps its height when empty, so selecting does not move the chart.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Readout(text: String?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 28.dp), contentAlignment = Alignment.CenterStart) {
        Crossfade(text, animationSpec = motion(MaterialTheme.motionScheme.fastEffectsSpec()), label = "readout") {
            if (it != null) {
                Text(
                    it,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
