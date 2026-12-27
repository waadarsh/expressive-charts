package io.github.waadarsh.expressivecharts.sample

import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import io.github.waadarsh.expressivecharts.*
import kotlin.math.roundToInt

class Demo(val id: String, val title: String, val content: @Composable () -> Unit)

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun")
private val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val sales = listOf(
    ChartSeries("Phones", listOf(32f, 45f, 38f, 60f, 54f, 72f)),
    ChartSeries("Tablets", listOf(18f, 22f, 30f, 26f, 40f, 36f)),
)
private val traffic = listOf(
    ChartSeries("Web", listOf(20f, 34f, 28f, 45f, 39f, 52f, 48f)),
    ChartSeries("App", listOf(12f, 18f, 25f, 22f, 33f, 30f, 41f)),
)
private val share = listOf(PieEntry("Rent", 42f), PieEntry("Food", 25f), PieEntry("Travel", 18f), PieEntry("Other", 15f))
private val samples = List(120) { 50f + 14f * kotlin.math.sin(it * 1.7f) + 9f * kotlin.math.sin(it * 0.31f) + (it % 7) }

private fun icon(path: String) = ImageVector.Builder(defaultWidth = 20.dp, defaultHeight = 20.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black))
    .build()

private val Bolt = icon("M13,2L4,14h6l-1,8 9,-12h-6z")
private val Steps = icon("M7,2c2,0 3,2 3,5s-1,5 -3,5s-3,-2 -3,-5s1,-5 3,-5z M5,14h4v1c0,3 -4,3 -4,0z M17,7c2,0 3,2 3,5s-1,5 -3,5s-3,-2 -3,-5s1,-5 3,-5z M15,19h4v1c0,3 -4,3 -4,0z")

val demos: List<Demo> = listOf(
    Demo("tiles", "Metric tiles") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Steps", "2,045", progress = 0.25f) { Icon(Steps, contentDescription = null) }
            MetricTile("Zone minutes", "16", progress = 0.72f, color = MaterialTheme.colorScheme.tertiary, indicator = MetricIndicator.Wave) { Icon(Bolt, contentDescription = null) }
            Sparkline(listOf(61f, 64f, 60f, 67f, 72f, 69f, 75f))
        }
    },
    Demo("goal", "Goal · tap to switch range") {
        var week by remember { mutableStateOf(true) }
        Column {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("This week", "Last week").forEachIndexed { i, name ->
                    SegmentedButton(week == (i == 0), { week = i == 0 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(name) }
                }
            }
            val steps = if (week) listOf(6f, 9f, 7f, 11f, 8f, 12f, 10f) else listOf(9f, 5f, 10f, 6f, 12f, 7f, 8f)
            BarChart(listOf(ChartSeries("Steps (k)", steps)), days, goal = Goal(10f, "Goal 10k"), showLatest = true)
        }
    },
    Demo("line", "Line · smooth") { LineChart(sales, xLabels = months) },
    Demo("area", "Area") { AreaChart(traffic, xLabels = days) },
    Demo("area-stacked", "Area · stacked") { AreaChart(traffic, xLabels = days, stacked = true) },
    Demo("bar", "Bar") {
        BarChart(listOf(ChartSeries("Profit", listOf(24f, 38f, -12f, 45f, 30f, 52f))), months)
    },
    Demo("bar-grouped", "Bar · grouped") { BarChart(sales, months) },
    Demo("bar-stacked", "Bar · stacked") { BarChart(sales, months, mode = BarMode.Stacked) },
    Demo("bar-crowded", "Bar · crowded labels") {
        BarChart(
            listOf(ChartSeries("Used", listOf(9f, 7f, 8f, 12f, 3f, 2f)), ChartSeries("Seen", listOf(14f, 9f, 11f, 13f, 4f, 5f))),
            listOf("BeiDou", "GLONASS", "Galileo", "GPS", "QZSS", "NavIC"),
        )
    },
    Demo("bar-long", "Bar · long labels, units, colours") {
        val hues = listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.tertiary, Color.Unspecified)
        BarChart(
            listOf(ChartSeries("Time", listOf(14f, 6f, 22f, 31f, 0f))),
            listOf("Stopped (under 5 km/h)", "Crawling (5-20)", "City (20-60)", "Open road (60-90)", "Fast (90+)"),
            valueFormatter = { "${it.roundToInt()} min" },
            barColor = { _, i -> hues.getOrElse(i) { Color.Unspecified } },
        )
    },
    Demo("bar-zero", "Bar · all zero") {
        BarChart(listOf(ChartSeries("Events", listOf(0f, 0f, 0f))), listOf("Hard brake", "Fast start", "Sharp turn"))
    },
    Demo("line-time", "Line · uneven times") {
        LineChart(
            listOf(
                ChartSeries("Speed", listOf(0f, 18f, 42f, 39f, 7f, 55f, 61f)),
                ChartSeries("Brake", listOf(Float.NaN, Float.NaN, Float.NaN, 39f, Float.NaN, Float.NaN, Float.NaN)),
            ),
            xValues = listOf(0f, 1f, 3f, 4f, 9f, 17f, 20f),
            xFormatter = { "${it.roundToInt()} min" },
        )
    },
    Demo("gauge-unit", "Gauge · long value") { GaugeChart(26f, range = 0f..50f, label = "Signal", valueLabel = "26.0 dB-Hz") },
    Demo("gauge-small", "Gauge · small, with unit") { GaugeChart(26f, Modifier.width(140.dp).height(140.dp), range = 0f..50f, unit = "dB-Hz") },
    Demo("donut-center", "Donut · own centre") {
        DonutChart(listOf(PieEntry("Moving", 936_000f), PieEntry("Stopped", 214_000f)), centerValue = "15.6 min", centerLabel = "Moving")
    },
    Demo("zoom-line", "Zoom and scroll · line") {
        LineChart(
            listOf(ChartSeries("Resting heart rate", List(60) { 62f + 6f * kotlin.math.sin(it * 0.45f) + (it * 7 % 5) })),
            xLabels = List(60) { "D${it + 1}" },
            viewport = rememberChartViewport(visibleItems = 14),
        )
    },
    Demo("zoom-bar", "Zoom and scroll · bars") {
        BarChart(
            listOf(ChartSeries("Steps (k)", List(45) { 4f + (it * 37 % 11) })),
            List(45) { "${it + 1}" },
            viewport = rememberChartViewport(visibleItems = 12),
            showLatest = true,
        )
    },
    Demo("zoom-candle", "Zoom and scroll · candles") {
        val closes = List(60) { 110f + 14f * kotlin.math.sin(it * 0.17f) + 5f * kotlin.math.sin(it * 1.3f) }
        CandlestickChart(
            closes.mapIndexed { i, close ->
                val open = if (i == 0) 108f else closes[i - 1]
                Candle("${i + 1}", open, maxOf(open, close) + 3, minOf(open, close) - 3, close)
            },
            viewport = rememberChartViewport(visibleItems = 16),
        )
    },
    Demo("tall", "Flexible height · 120 dp and 320 dp") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LineChart(listOf(ChartSeries("Web", traffic[0].values)), xLabels = days, height = 120.dp, showLatest = false)
            AreaChart(traffic, xLabels = days, height = 320.dp)
        }
    },
    Demo("hbar", "Horizontal bars") {
        HorizontalBarChart(
            listOf(ChartSeries("Minutes", listOf(96f, 74f, 52f, 31f, 18f))),
            listOf("Open road (60-90)", "City (20-60)", "Stopped (under 5 km/h)", "Crawling (5-20)", "Fast (90+)"),
            valueFormatter = { "${it.roundToInt()} min" },
        )
    },
    Demo("hbar-grouped", "Horizontal bars · grouped") {
        HorizontalBarChart(sales, months.take(4) + months.drop(4))
    },
    Demo("hbar-stacked", "Horizontal bars · stacked and negative") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HorizontalBarChart(sales, months.take(3), mode = BarMode.Stacked)
            HorizontalBarChart(listOf(ChartSeries("Change", listOf(24f, -12f, 8f, -5f))), listOf("North", "South", "East", "West"))
        }
    },
    Demo("combo", "Combo · two axes") {
        ComboChart(
            bars = listOf(ChartSeries("Orders", listOf(120f, 180f, 150f, 240f, 210f, 300f))),
            lines = listOf(ChartSeries("Return rate", listOf(4.2f, 3.8f, 4.6f, 3.1f, 3.4f, 2.6f))),
            categories = months,
            lineFormatter = { "%.0f%%".format(it) },
        )
    },
    Demo("waterfall", "Waterfall") {
        WaterfallChart(
            listOf(
                WaterfallStep("Start", 420f),
                WaterfallStep("Sales", 260f),
                WaterfallStep("Fees", -90f),
                WaterfallStep("Refunds", -140f),
                WaterfallStep("Other", 60f),
                WaterfallStep("End", isTotal = true),
            ),
        )
    },
    Demo("funnel", "Funnel") {
        FunnelChart(
            listOf(FunnelStage("Visited", 12400f), FunnelStage("Signed up", 5200f), FunnelStage("Activated", 3100f), FunnelStage("Subscribed", 940f), FunnelStage("Renewed", 610f)),
        )
    },
    Demo("bullet", "Bullet") {
        BulletChart(
            listOf(
                Bullet("Revenue (k)", 270f, target = 250f, max = 300f, bands = listOf(150f, 225f)),
                Bullet("Profit (k)", 56f, target = 70f, max = 100f, bands = listOf(40f, 75f)),
                Bullet("New customers", 1650f, target = 2100f, max = 2500f, bands = listOf(1200f, 2000f)),
            ),
        )
    },
    Demo("step", "Step line") {
        LineChart(
            listOf(ChartSeries("Price", listOf(9f, 9f, 12f, 12f, 10f, 15f, 15f))),
            xLabels = days,
            style = LineStyle.Step,
        )
    },
    Demo("range", "Range band") {
        RangeBandChart(
            low = listOf(58f, 55f, 60f, 57f, 63f, 61f, 59f),
            high = listOf(92f, 104f, 98f, 121f, 110f, 132f, 101f),
            line = listOf(71f, 74f, 73f, 79f, 77f, 84f, 75f),
            xLabels = days,
        )
    },
    Demo("calendar", "Calendar heatmap") {
        val monthStarts = mapOf(0 to "Jul", 5 to "Aug", 9 to "Sep", 14 to "Oct", 18 to "Nov", 22 to "Dec")
        CalendarHeatmap(
            List(182) { if (it % 13 == 0) 0f else ((it * 29 % 17) + it / 40).toFloat() },
            weekLabel = { monthStarts[it] },
        )
    },
    Demo("notes-line", "Annotations · line") {
        LineChart(
            listOf(ChartSeries("Speed", listOf(12f, 28f, 46f, 71f, 38f, 22f, 35f, 52f, 60f, 41f))),
            xLabels = List(10) { "${it * 2}m" },
            annotations = listOf(ChartAnnotation.Range(4, 6, "Traffic"), ChartAnnotation.Point(3, "Top speed")),
            showLatest = false,
        )
    },
    Demo("notes-bar", "Annotations · bars") {
        BarChart(
            listOf(ChartSeries("Sales", listOf(32f, 45f, 38f, 60f, 54f, 72f))),
            months,
            annotations = listOf(ChartAnnotation.Range(1, 2, "Promo"), ChartAnnotation.Point(3, "Launch")),
        )
    },
    Demo("pie", "Pie") { PieChart(share) },
    Demo("donut", "Donut") { DonutChart(share) },
    Demo("ring", "Rings") { RingChart(listOf(Ring("Move", 0.82f), Ring("Exercise", 0.56f), Ring("Stand", 0.7f))) },
    Demo("gauge", "Gauge") { GaugeChart(68f, label = "Battery health") },
    Demo("scatter", "Scatter") {
        ScatterChart(
            listOf(
                ScatterSeries("Group A", List(18) { ScatterPoint(it * 2.6f + 4, 18f + it * 2.2f + (it * 37 % 17), size = 1f + it % 5) }),
                ScatterSeries("Group B", List(18) { ScatterPoint(it * 2.4f + 8, 62f - it * 1.9f + (it * 7 % 19)) }),
            ),
        )
    },
    Demo("histogram", "Histogram") { Histogram(samples, binCount = 9) },
    Demo("heatmap", "Heatmap") {
        Heatmap(
            values = List(5) { r -> List(7) { c -> ((r * 3 + c * 5) % 11 + r).toFloat() } },
            rowLabels = listOf("6h", "9h", "12h", "15h", "18h"),
            columnLabels = days,
        )
    },
    Demo("radar", "Radar") {
        RadarChart(
            listOf(
                ChartSeries("Model X", listOf(80f, 65f, 90f, 55f, 70f)),
                ChartSeries("Model Y", listOf(55f, 85f, 60f, 75f, 50f)),
            ),
            axes = listOf("Speed", "Battery", "Camera", "Price", "Display"),
        )
    },
    Demo("box", "Box plot") {
        BoxPlot(
            listOf("North", "South", "East", "West").mapIndexed { i, name ->
                BoxGroup(name, BoxStats.from(List(30) { 30f + i * 6 + (it * (17 + i) % 31) } + if (i == 2) listOf(95f) else emptyList())!!)
            },
        )
    },
    Demo("candlestick", "Candlestick") {
        val closes = listOf(104f, 110f, 107f, 115f, 121f, 117f, 112f, 119f, 126f, 123f)
        CandlestickChart(
            closes.mapIndexed { i, close ->
                val open = if (i == 0) 100f else closes[i - 1]
                Candle("${i + 1}", open, maxOf(open, close) + 3, minOf(open, close) - 4, close)
            },
        )
    },
    Demo("timeline", "Timeline") {
        TimelineChart(
            listOf(
                TimelineSpan("Design", 9f, 11.5f),
                TimelineSpan("Build", 10.5f, 15f),
                TimelineSpan("Review", 14f, 16f),
                TimelineSpan("Ship", 16.5f, 17.5f),
                TimelineSpan("Design", 15f, 16f),
            ),
            formatTick = { "${it.roundToInt()}:00" },
        )
    },
)
