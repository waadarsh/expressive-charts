package io.github.waadarsh.expressivecharts

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon

/** One named series of values. Non-finite values are treated as gaps. */
@Immutable
public data class ChartSeries(
    val label: String,
    val values: List<Float>,
    val color: Color = Color.Unspecified,
)

/** Colours used by every chart. Create with [ExpressiveChartDefaults.colors]. */
@Immutable
public data class ChartColors(
    val series: List<Color>,
    val grid: Color,
    val label: Color,
    val surface: Color,
    val track: Color,
    val tooltip: Color,
    val onTooltip: Color,
    val positive: Color,
    val negative: Color,
) {
    init {
        require(series.isNotEmpty()) { "series needs at least one colour" }
    }

    /** Colour for slot [index], honouring a per-series [override]. */
    public fun seriesColor(index: Int, override: Color = Color.Unspecified): Color =
        if (override != Color.Unspecified) override else series[index.mod(series.size)]
}

public object ExpressiveChartDefaults {
    public val Height: Dp = 220.dp

    /**
     * The default. Chrome comes from the theme. Series use primary, tertiary and secondary where
     * those are easy to tell apart, and hues grown from primary otherwise. Every series colour
     * has at least 3:1 contrast against the surface container.
     */
    @Composable
    public fun colors(): ChartColors {
        val scheme = MaterialTheme.colorScheme
        val dark = scheme.surface.luminance() < 0.5f
        val series = seriesPalette(listOf(scheme.primary, scheme.tertiary, scheme.secondary), dark, scheme.surfaceContainer)
        return themeColors().copy(series = series)
    }

    /** Series colours taken straight from the theme's roles. Some schemes make these look alike. */
    @Composable
    public fun themeColors(): ChartColors {
        val c = MaterialTheme.colorScheme
        return ChartColors(
            series = listOf(c.primary, c.tertiary, c.secondary, c.inversePrimary, c.error, c.outline),
            grid = c.outlineVariant,
            label = c.onSurfaceVariant,
            surface = c.surfaceContainerLow,
            track = c.secondaryContainer,
            tooltip = c.inverseSurface,
            onTooltip = c.inverseOnSurface,
            positive = c.primary,
            negative = c.error,
        )
    }

    /**
     * Theme colours for the chrome, but fixed, clearly separated hues for the series.
     * Use when telling series apart matters more than matching the wallpaper.
     */
    @Composable
    public fun distinctColors(): ChartColors {
        val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val hues = if (dark) {
            listOf(0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05, 0xFFE24D8B, 0xFF0AAC23)
        } else {
            listOf(0xFF257DE0, 0xFFF47230, 0xFF00B894, 0xFFF2A600, 0xFFEE7FAC, 0xFF008A17)
        }
        return themeColors().copy(series = hues.map { Color(it) })
    }

    /** Marker shape for slot [index]: a second cue besides colour. */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    public fun markerShape(index: Int): RoundedPolygon {
        val shapes = listOf(
            MaterialShapes.Circle,
            MaterialShapes.Triangle,
            MaterialShapes.Diamond,
            MaterialShapes.Clover4Leaf,
            MaterialShapes.Pentagon,
            MaterialShapes.Sunny,
        )
        return shapes[index.mod(shapes.size)]
    }
}
