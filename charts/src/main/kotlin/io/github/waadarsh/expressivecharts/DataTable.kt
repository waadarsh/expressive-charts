package io.github.waadarsh.expressivecharts

import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.border
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.coroutineScope
import io.github.waadarsh.expressivecharts.internal.motion
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.internal.TrendArrow
import io.github.waadarsh.expressivecharts.internal.compareCells
import io.github.waadarsh.expressivecharts.internal.formatValue
import io.github.waadarsh.expressivecharts.internal.signedChange
import io.github.waadarsh.expressivecharts.internal.sortCaption
import java.text.NumberFormat
import kotlin.math.abs

/**
 * One column of a [DataTable].
 *
 * @param numeric right-align, and sort highest first when first tapped.
 * @param dataBar draw a small bar under each number, scaled to the largest in the column.
 * @param higherIsBetter set it for a column of changes: values get a sign and an arrow, coloured
 *   by whether that direction is good. Without [format] they are written as percentages.
 * @param format text for a value.
 * @param value the value of this column for a row. It is what the column sorts by.
 */
@Immutable
public class TableColumn<T, V : Comparable<V>>(
    public val header: String,
    public val numeric: Boolean = false,
    public val dataBar: Boolean = false,
    public val higherIsBetter: Boolean? = null,
    public val format: ((V) -> String)? = null,
    public val value: (T) -> V?,
) {
    internal fun number(item: T): Double? = (value(item) as? Number)?.toDouble()?.takeIf { it.isFinite() }

    internal fun text(item: T): String {
        val v = value(item) ?: return "–"
        val plain = format?.invoke(v) ?: when (v) {
            is Int, is Long -> NumberFormat.getIntegerInstance().format(v)
            is Number -> formatValue(v.toFloat())
            else -> v.toString()
        }
        val change = number(item)
        if (higherIsBetter == null || change == null) return plain
        return signedChange(if (format == null) "$plain%" else plain, change)
    }

    internal fun compare(a: T, b: T, descending: Boolean): Int = compareCells(value(a), value(b), descending)
}

/** Which column a [DataTable] is sorted by. */
@Immutable
public data class TableSort(val column: Int, val descending: Boolean = false)

/** What tapping [column] does: flips the sorted column, or starts a new one. */
internal fun nextSort(current: TableSort?, column: Int, numeric: Boolean): TableSort =
    if (current?.column == column) current.copy(descending = !current.descending) else TableSort(column, descending = numeric)

/** [items] in the order [sort] asks for. */
internal fun <T> sorted(items: List<T>, columns: List<TableColumn<T, *>>, sort: TableSort?): List<T> {
    val column = sort?.let { columns.getOrNull(it.column) } ?: return items
    return items.sortedWith { a, b -> column.compare(a, b, sort.descending) }
}

/**
 * A sortable table with typed columns. It scrolls sideways when the columns do not fit, fading
 * at the edge with more to see. Every row is composed, so keep it to tens of rows.
 *
 * @param sort the current order. With [onSortChange] the caller holds it; without, the table
 *   starts from [sort] and remembers taps itself.
 */
@Composable
public fun <T> DataTable(
    items: List<T>,
    columns: List<TableColumn<T, *>>,
    modifier: Modifier = Modifier,
    sort: TableSort? = null,
    onSortChange: ((TableSort) -> Unit)? = null,
    colors: ChartColors = ExpressiveChartDefaults.colors(),
) {
    var own by remember { mutableStateOf(sort) }
    val order = if (onSortChange != null) sort else own
    val rows = sorted(items, columns, order)
    val largest = columns.map { column -> if (column.dataBar) items.maxOfOrNull { abs(column.number(it) ?: 0.0) } ?: 0.0 else 0.0 }
    val sortedColumn = order?.let { columns.getOrNull(it.column) }

    Column(modifier) {
        Text(
            sortCaption(sortedColumn?.header, sortedColumn?.numeric == true, order?.descending == true),
            modifier = Modifier.padding(bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelMedium,
            color = colors.label,
        )
        val scroll = rememberScrollState()
        val pill = remember { SortPill() }
        val pillColor = MaterialTheme.colorScheme.secondaryContainer
        pill.Follow(order?.column)
        // Rows glide from where they were to where the new order puts them.
        val previous = remember { PreviousOrder<T>() }
        previous.note(rows)
        val glide = remember(order) { Animatable(if (previous.moved) 0f else 1f) }
        val glideSpec = motion(MaterialTheme.motionScheme.defaultSpatialSpec<Float>())
        LaunchedEffect(glide) { glide.animateTo(1f, glideSpec) }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = constraints.maxWidth
            Box(
                // Fades the content itself, so it works on any background.
                Modifier
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        if (scroll.canScrollForward) {
                            val fade = 24.dp.toPx()
                            val rtl = layoutDirection == LayoutDirection.Rtl
                            val from = if (rtl) fade else size.width - fade
                            val to = if (rtl) 0f else size.width
                            drawRect(
                                Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), from, to),
                                topLeft = Offset(if (rtl) 0f else size.width - fade, 0f),
                                size = Size(fade, size.height),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    },
            ) {
                TableGrid(
                    columns = columns.size,
                    minWidth = width,
                    modifier = Modifier
                        .horizontalScroll(scroll)
                        .onPlaced { pill.table = it }
                        // One pill for the whole header, so it travels between columns like a tab indicator.
                        .drawBehind { pill.draw(this, pillColor) }
                        .semantics { collectionInfo = CollectionInfo(rows.size + 1, columns.size) },
                ) {
                    columns.forEachIndexed { c, column ->
                        HeaderCell(column.header, column.numeric, order?.takeIf { it.column == c }, c, pill) {
                            val next = nextSort(order, c, column.numeric)
                            if (onSortChange != null) onSortChange(next) else own = next
                        }
                    }
                    rows.forEachIndexed { r, item ->
                        val from = previous.rowOf(item) ?: r
                        columns.forEachIndexed { c, column ->
                            val move = Modifier.graphicsLayer { translationY = (from - r) * size.height * (1f - glide.value) }
                            Cell(column, item, largest[c], colors, r, c, move)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(title: String, numeric: Boolean, sort: TableSort?, column: Int, pill: SortPill, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val on = sort != null
    val ink by animateColorAsState(
        if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        motion(MaterialTheme.motionScheme.fastEffectsSpec()),
        label = "header",
    )
    val presses = remember { MutableInteractionSource() }
    val focused by presses.collectIsFocusedAsState()
    // The whole cell, at least 48 dp tall, takes the tap; the visible pill is smaller. There is no
    // ripple, which would lie over the sliding pill like a shadow.
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clickable(presses, indication = null, role = Role.Button, onClickLabel = "Sort by $title", onClick = onClick)
            .semantics(mergeDescendants = true) {
                collectionItemInfo = CollectionItemInfo(0, 1, column, 1)
                if (sort != null) stateDescription = if (sort.descending) "Sorted descending" else "Sorted ascending"
            },
        contentAlignment = if (numeric) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Row(
            Modifier
                .onGloballyPositioned { pill.place(column, it) }
                .clip(CircleShape)
                .then(if (focused) Modifier.border(2.dp, scheme.outline, CircleShape) else Modifier)
                .heightIn(min = 32.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = ink, maxLines = 1, softWrap = false)
            if (sort != null) {
                val turn by animateFloatAsState(if (sort.descending) 0f else 180f, motion(MaterialTheme.motionScheme.fastSpatialSpec()), label = "arrow")
                Canvas(Modifier.size(10.dp)) {
                    // Drawn pointing down; half a turn points it up.
                    val base = size.height * 0.2f
                    val tip = size.height * 0.8f
                    rotate(turn) {
                        drawPath(Path().apply { moveTo(0f, base); lineTo(size.width, base); lineTo(size.width / 2, tip); close() }, ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> Cell(column: TableColumn<T, *>, item: T, largest: Double, colors: ChartColors, row: Int, index: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val text = column.text(item)
    val change = column.number(item)
    val good = column.higherIsBetter?.let { better -> change?.takeIf { it != 0.0 }?.let { (it > 0) == better } }
    val ink = when (good) {
        true -> colors.positive
        false -> colors.negative
        null -> scheme.onSurface
    }
    Column(
        Modifier
            .drawBehind { drawLine(colors.grid, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .then(modifier)
            .padding(horizontal = 8.dp, vertical = 11.dp)
            .semantics(mergeDescendants = true) {
                collectionItemInfo = CollectionItemInfo(row + 1, 1, index, 1)
                contentDescription = if (index == 0) text else "${column.header} $text"
            },
        horizontalAlignment = if (column.numeric) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (good != null) TrendArrow(up = change!! > 0, color = ink)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
                color = ink,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (column.dataBar && largest > 0.0) {
            val share = (abs(change ?: 0.0) / largest).toFloat().coerceIn(0f, 1f)
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier.width(48.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.track),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(Modifier.width(48.dp * share).fillMaxHeight().background(colors.series[0], RoundedCornerShape(2.dp)))
            }
        }
    }
}

/** The highlight behind the sorted header, springing from one header to the next. */
private class SortPill {
    var table: LayoutCoordinates? = null
    private val headers = mutableStateMapOf<Int, Rect>()
    private val left = Animatable(0f)
    private val width = Animatable(0f)
    private var shown by mutableStateOf(false)

    /** Records where a header is, again whenever it moves or changes width. */
    fun place(column: Int, header: LayoutCoordinates) {
        val root = table?.takeIf { it.isAttached && header.isAttached } ?: return
        headers[column] = root.localBoundingBoxOf(header, clipBounds = false)
    }

    @Composable
    fun Follow(column: Int?) {
        val spec = motion(MaterialTheme.motionScheme.defaultSpatialSpec<Float>())
        LaunchedEffect(column) {
            if (column == null) {
                shown = false
                return@LaunchedEffect
            }
            // Retargets if the header is laid out again, for example to make room for its arrow.
            snapshotFlow { headers[column] }.filterNotNull().collectLatest { to ->
                if (!shown) {
                    left.snapTo(to.left)
                    width.snapTo(to.width)
                    shown = true
                } else {
                    coroutineScope {
                        launch { left.animateTo(to.left, spec) }
                        launch { width.animateTo(to.width, spec) }
                    }
                }
            }
        }
    }

    fun draw(scope: DrawScope, color: Color) = with(scope) {
        val header = headers.values.firstOrNull()
        if (shown && header != null) {
            drawRoundRect(color, Offset(left.value, header.top), Size(width.value, header.height), CornerRadius(header.height / 2))
        }
    }
}

/** The order the rows were in before the current one. */
private class PreviousOrder<T> {
    private var now: List<T> = emptyList()
    private var before: Map<T, Int> = emptyMap()
    var moved = false
        private set

    fun note(rows: List<T>) {
        if (rows == now) return
        before = now.withIndex().associate { it.value to it.index }
        moved = now.isNotEmpty()
        now = rows
    }

    fun rowOf(item: T): Int? = before[item]
}

/**
 * Cells in row order. Each column is as wide as its widest cell and each row as tall as its
 * tallest; spare width, up to [minWidth], is shared between the columns.
 */
@Composable
private fun TableGrid(columns: Int, minWidth: Int, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { cells, _ ->
        if (columns == 0 || cells.isEmpty()) return@Layout layout(0, 0) {}
        val widths = IntArray(columns)
        cells.forEachIndexed { i, cell -> widths[i % columns] = maxOf(widths[i % columns], cell.maxIntrinsicWidth(Constraints.Infinity)) }
        val spare = minWidth - widths.sum()
        if (spare > 0) {
            for (c in 0 until columns) widths[c] += spare / columns + if (c < spare % columns) 1 else 0
        }
        val rows = cells.chunked(columns)
        val heights = rows.map { row -> row.mapIndexed { c, cell -> cell.minIntrinsicHeight(widths[c]) }.max() }
        val placed = rows.mapIndexed { r, row -> row.mapIndexed { c, cell -> cell.measure(Constraints.fixed(widths[c], heights[r])) } }
        layout(widths.sum(), heights.sum()) {
            var y = 0
            placed.forEachIndexed { r, row ->
                var x = 0
                row.forEachIndexed { c, cell ->
                    cell.placeRelative(x, y)
                    x += widths[c]
                }
                y += heights[r]
            }
        }
    }
}
