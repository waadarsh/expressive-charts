package io.github.waadarsh.expressivecharts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A glanceable pill whose background fills with progress toward a goal, for dashboards.
 *
 * @param progress 0 to 1, or null for a plain tile.
 * @param icon drawn in a circle at the start.
 */
@Composable
public fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    icon: (@Composable () -> Unit)? = null,
) {
    val target = progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val shown by animateFloatAsState(target, spring(0.75f, 120f), label = "progress")
    val description = "$label $value" + if (progress != null) ", ${(target * 100).roundToInt()} percent of goal" else ""
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .drawBehind {
                val width = size.width * shown.coerceIn(0f, 1f)
                if (width > 0f) {
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                    drawRoundRect(color.copy(alpha = 0.32f), Offset(x, 0f), Size(width, size.height), CornerRadius(8.dp.toPx()))
                }
            }
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                Modifier.size(40.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) { icon() }
            Spacer(Modifier.width(12.dp))
        }
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
