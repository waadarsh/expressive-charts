package io.github.waadarsh.expressivecharts.internal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp

/** A block arrow, sized with the text beside it. A second cue besides colour. */
@Composable
internal fun TrendArrow(up: Boolean, color: Color, modifier: Modifier = Modifier) {
    val side = with(LocalDensity.current) { 13.sp.toDp() }
    Canvas(modifier.size(side)) {
        fun p(x: Float, y: Float) = size.width * x / 24f to size.height * (if (up) y else 24f - y) / 24f
        val path = Path()
        listOf(p(12f, 3f), p(20f, 12f), p(15f, 12f), p(15f, 21f), p(9f, 21f), p(9f, 12f), p(4f, 12f)).forEachIndexed { i, (x, y) ->
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color)
    }
}
