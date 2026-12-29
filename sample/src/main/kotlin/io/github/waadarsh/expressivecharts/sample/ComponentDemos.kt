package io.github.waadarsh.expressivecharts.sample

import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.*
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/** A segmented switch whose highlight slides to the tapped option, like a tab indicator. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SlidingPills(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth().background(scheme.surfaceContainerHighest, CircleShape).padding(4.dp)) {
        val each = maxWidth / options.size
        val left by animateDpAsState(
            each * selected,
            if (LocalChartAnimations.current) MaterialTheme.motionScheme.defaultSpatialSpec() else snap(),
            label = "pill",
        )
        Box(Modifier.matchParentSize()) {
            Box(Modifier.offset { IntOffset(left.roundToPx(), 0) }.width(each).fillMaxHeight().background(scheme.primaryContainer, CircleShape))
        }
        Row {
            options.forEachIndexed { i, name ->
                val presses = remember { MutableInteractionSource() }
                val focused by presses.collectIsFocusedAsState()
                Box(
                    Modifier
                        .width(each)
                        .heightIn(min = 40.dp)
                        // No ripple, which would lie over the sliding pill like a shadow.
                        .selectable(i == selected, presses, indication = null, role = Role.RadioButton) { onSelect(i) }
                        .then(if (focused) Modifier.border(2.dp, scheme.outline, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (i == selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private data class Product(val name: String, val units: Int, val revenue: Float, val change: Int)

private val products = listOf(
    Product("Phones", 412, 72_400f, 12),
    Product("Laptops", 61, 54_000f, -9),
    Product("Tablets", 188, 36_100f, -4),
    Product("Watches", 96, 18_900f, 31),
    Product("Earbuds", 254, 15_200f, 6),
)

private val week = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private val Bell = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(
        PathParser().parsePathString("M6,17v-6a6,6 0,0 1,12 0v6l1.5,2h-15z M10,20h4a2,2 0,0 1,-4 0z").toNodes(),
        fill = SolidColor(androidx.compose.ui.graphics.Color.Black),
    )
    .build()

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Switch(checked, onChange)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val componentDemos: List<Demo> = listOf(
    Demo("table", "Data table") {
        var sort by remember { mutableStateOf(TableSort(2, descending = true)) }
        DataTable(
            items = products,
            columns = listOf(
                TableColumn("Product") { it.name },
                TableColumn("Units", numeric = true) { it.units },
                TableColumn("Revenue", numeric = true, dataBar = true, format = { "%.1fk".format(it / 1000f) }) { it.revenue },
                TableColumn("Change", numeric = true, higherIsBetter = true) { it.change },
            ),
            sort = sort,
            onSortChange = { sort = it },
        )
    },
    Demo("stats", "Stats") {
        var month by remember { mutableIntStateOf(1) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SlidingPills(listOf("November", "December"), month, { month = it })
            val dec = month == 1
            val against = if (dec) "vs Nov" else "vs Oct"
            StatGroup(
                listOf(
                    Stat("Revenue", if (dec) "196.6k" else "182.0k", "+8%", TrendDirection.Up, comparedTo = against, trend = listOf(12f, 14f, 13f, 17f, 16f, if (dec) 19f else 17f)),
                    Stat("Orders", if (dec) "1,011" else "981", "+3%", TrendDirection.Up, comparedTo = against, trend = listOf(160f, 150f, 171f, 166f, 175f, 189f)),
                    Stat("Return rate", if (dec) "2.4%" else "3.0%", "−0.6 pt", TrendDirection.Down, higherIsBetter = false, comparedTo = "$against, lower is better", trend = listOf(3.4f, 3.1f, 3.3f, 2.9f, 2.7f, 2.4f)),
                    Stat("Avg order", if (dec) "194" else "198", "−2%", TrendDirection.Down, comparedTo = against, trend = listOf(201f, 199f, 203f, 198f, 196f, 194f)),
                ),
            )
        }
    },
    Demo("compare", "Compare slider") {
        CompareSlider(
            beforeData = listOf(6f, 8f, 5f, 9f, 7f, 11f, 4f),
            afterData = listOf(8f, 9f, 7f, 12f, 8f, 13f, 6f),
            labels = week,
            beforeLabel = "Nov",
            afterLabel = "Dec",
            yRange = 0f..15f,
            goal = Goal(10f, "Goal 10k"),
            position = 0.55f,
            valueFormatter = { "${it.toInt()}k" },
        )
    },
    Demo("rolling", "Rolling numbers and countdown") {
        var steps by remember { mutableIntStateOf(2045) }
        var left by remember { mutableIntStateOf(299) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(1000)
                left = if (left > 0) left - 1 else 299
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Steps today", style = MaterialTheme.typography.labelLarge)
            RollingNumber("%,d".format(steps))
            Button({ steps += 137 }) { Text("Add steps") }
            Text("Time left", style = MaterialTheme.typography.labelLarge)
            CountdownDisplay(left.seconds)
        }
    },
    Demo("skeleton", "Loading skeletons") {
        var loading by remember { mutableStateOf(true) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SwitchRow("Loading", loading) { loading = it }
            MetricTile("Steps", "2,045", progress = 0.25f, loading = loading)
            LineChart(listOf(ChartSeries("Sales", listOf(32f, 45f, 38f, 60f, 54f, 72f))), xLabels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun"), height = 140.dp, loading = loading)
            BarChart(listOf(ChartSeries("Visits", listOf(4f, 7f, 5f, 9f, 6f, 10f))), listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun"), height = 110.dp, showLatest = true, loading = loading)
            DonutChart(listOf(PieEntry("Rent", 42f), PieEntry("Food", 25f), PieEntry("Other", 33f)), height = 140.dp, loading = loading)
            if (loading) {
                Text("Standalone", style = MaterialTheme.typography.labelLarge)
                ChartSkeleton.Donut()
            }
        }
    },
    Demo("events", "Event timeline") {
        var now by remember { mutableIntStateOf(3) }
        val events = listOf(
            TimelineEvent("08:12", "Left home", "Start of trip"),
            TimelineEvent("08:40", "Fuel stop", "12.4 L", shape = MaterialShapes.Cookie9Sided),
            TimelineEvent("09:15", "Slow traffic", "22 min at walking pace", shape = MaterialShapes.Triangle, color = MaterialTheme.colorScheme.tertiary),
            TimelineEvent("09:52", "Arriving", "4 km to go", shape = MaterialShapes.Sunny),
            TimelineEvent("10:05", "Parked", "Expected"),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EventTimeline(
                events.mapIndexed { i, event ->
                    event.copy(state = if (i < now) EventState.Done else if (i == now) EventState.Current else EventState.Upcoming)
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button({ now = if (now >= events.size) 3 else now + 1 }) { Text(if (now >= events.size) "Start over" else "Advance") }
            }
        }
    },
    Demo("stepper", "Stepper") {
        var at by remember { mutableIntStateOf(2) }
        val steps = listOf(Step("Account", "Signed in"), Step("Data", "2 files"), Step("Charts", "Pick a style"), Step("Share", "Last step"))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (at >= steps.size) "All steps complete" else "Step ${at + 1} of ${steps.size} · ${steps[at].title}", style = MaterialTheme.typography.labelLarge)
            Stepper(steps, currentStepIndex = at, onStepClick = { at = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                OutlinedButton({ at = (at - 1).coerceAtLeast(0) }) { Text("Back") }
                Button({ at += 1 }, enabled = at < steps.size) { Text(if (at >= steps.size - 1) "Done" else "Next") }
            }
        }
    },
    Demo("rating", "Rating") {
        var stars by remember { mutableFloatStateOf(4.5f) }
        var hearts by remember { mutableFloatStateOf(3f) }
        var suns by remember { mutableFloatStateOf(2f) }
        var cookies by remember { mutableFloatStateOf(4f) }
        Column {
            Text("$stars of 5 · tap or drag", style = MaterialTheme.typography.labelLarge)
            Rating(stars, onValueChange = { stars = it }, allowHalfSteps = true)
            Rating(hearts, onValueChange = { hearts = it }, shape = RatingShape.Heart)
            Rating(suns, onValueChange = { suns = it }, shape = RatingShape.Sunny)
            Rating(cookies, onValueChange = { cookies = it }, shape = RatingShape.Cookie, color = MaterialTheme.colorScheme.tertiary)
        }
    },
    Demo("status", "Status and badges") {
        var alerts by remember { mutableIntStateOf(3) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                StatusRow("API", "Live, 42 ms", Status.Live)
                StatusRow("Backups", "Up to date, 2 h ago", Status.Ok)
                StatusRow("Storage", "92% full", Status.Warn)
                StatusRow("Sync", "Failed at 09:14", Status.Error)
                StatusRow("CDN", "Offline", Status.Off)
            }
            MetricTile("Alerts", "Needs a look", color = MaterialTheme.colorScheme.error, badgeCount = alerts) { Icon(Bell, contentDescription = null) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalIconButton({ alerts++ }, Modifier.height(48.dp).width(48.dp)) {
                    BadgedBox(badge = { Badge() }) { Icon(Bell, contentDescription = "Notifications, new") }
                }
                Text("Tap the bell to add an alert", style = MaterialTheme.typography.labelMedium)
            }
        }
    },
)
