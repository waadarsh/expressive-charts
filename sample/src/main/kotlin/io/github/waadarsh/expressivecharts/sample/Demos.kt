package io.github.waadarsh.expressivecharts.sample

import androidx.compose.runtime.Composable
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

val demos: List<Demo> = listOf(
    Demo("line", "Line · smooth") { LineChart(sales, xLabels = months) },
    Demo("wavy", "Line · wavy") { LineChart(sales.take(1), xLabels = months, style = LineStyle.Wavy) },
    Demo("area", "Area") { AreaChart(traffic, xLabels = days) },
    Demo("area-stacked", "Area · stacked") { AreaChart(traffic, xLabels = days, stacked = true) },
    Demo("bar", "Bar") {
        BarChart(listOf(ChartSeries("Profit", listOf(24f, 38f, -12f, 45f, 30f, 52f))), months)
    },
    Demo("bar-grouped", "Bar · grouped") { BarChart(sales, months) },
    Demo("bar-stacked", "Bar · stacked") { BarChart(sales, months, mode = BarMode.Stacked) },
    Demo("pie", "Pie") { PieChart(share) },
    Demo("donut", "Donut") { DonutChart(share) },
    Demo("ring", "Rings") { RingChart(listOf(Ring("Move", 0.82f), Ring("Exercise", 0.56f), Ring("Stand", 0.7f))) },
    Demo("gauge", "Gauge") { GaugeChart(68f, label = "Battery health") },
    Demo("scatter", "Scatter") {
        ScatterChart(
            listOf(
                ScatterSeries("Group A", List(18) { ScatterPoint(it * 2.6f + 4, 18f + it * 2.2f + (it * 37 % 17)) }),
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
