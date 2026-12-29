<p align="center"><img src="docs/logo.svg" alt="Expressive Charts logo" width="96" height="96"></p>

# Expressive Charts

[![Maven Central](https://img.shields.io/maven-central/v/io.github.waadarsh/expressive-charts)](https://central.sonatype.com/artifact/io.github.waadarsh/expressive-charts)
[![CI](https://github.com/waadarsh/expressive-charts/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/waadarsh/expressive-charts/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue)](LICENSE)
![minSdk 24](https://img.shields.io/badge/minSdk-24-brightgreen)

Charts for Jetpack Compose in the style of **Material 3 Expressive**: rounded and wavy forms, shape-library markers, springy entrances and dynamic colour.

Material 3 has no official chart components. This is an independent design, not a Google product.

- Drawn on Compose `Canvas`. No dependencies beyond Compose and Material 3.
- Colours come from `MaterialTheme`, so dynamic colour and dark theme work without setup.
- Each series gets its own marker shape and legend swatch, so identity does not rely on colour alone.
- Every chart has a text summary for screen readers, and tappable charts can be stepped through mark by mark.
- `minSdk` 24.

## Gallery

| Line | Area | Histogram |
|---|---|---|
| ![Line](docs/screenshots/line.png) | ![Area](docs/screenshots/area.png) | ![Histogram](docs/screenshots/histogram.png) |
| **Stacked area** | **Bar** | **Grouped bar** |
| ![Stacked area](docs/screenshots/area-stacked.png) | ![Bar](docs/screenshots/bar.png) | ![Grouped bar](docs/screenshots/bar-grouped.png) |
| **Stacked bar** | **Pie** | **Donut** |
| ![Stacked bar](docs/screenshots/bar-stacked.png) | ![Pie](docs/screenshots/pie.png) | ![Donut](docs/screenshots/donut.png) |
| **Rings** | **Gauge** | **Scatter** |
| ![Rings](docs/screenshots/ring.png) | ![Gauge](docs/screenshots/gauge.png) | ![Scatter](docs/screenshots/scatter.png) |
| **Heatmap** | **Radar** | **Timeline** |
| ![Heatmap](docs/screenshots/heatmap.png) | ![Radar](docs/screenshots/radar.png) | ![Timeline](docs/screenshots/timeline.png) |
| **Box plot** | **Candlestick** | **Selected bar** |
| ![Box plot](docs/screenshots/box.png) | ![Candlestick](docs/screenshots/candlestick.png) | ![Selected bar](docs/screenshots/tap-bar.png) |

| **Metric tiles and sparkline** | **Goal line** | **Light theme** |
|---|---|---|
| ![Tiles](docs/screenshots/tiles.png) | ![Goal](docs/screenshots/goal.png) | ![Light donut](docs/screenshots/light-donut.png) |

Tap or drag to read values. They appear above the plot, never over the data: a large headline value, a legend that turns into a readout, or a readout line.

| Line | Donut | Stacked bar |
|---|---|---|
| ![Selected line point](docs/screenshots/tap-line.png) | ![Selected donut slice](docs/screenshots/tap-donut.png) | ![Selected stack](docs/screenshots/tap-bar-stacked.png) |
| **Box plot** | **Candlestick** | **Histogram** |
| ![Selected box](docs/screenshots/tap-box.png) | ![Selected candle](docs/screenshots/tap-candlestick.png) | ![Selected bin](docs/screenshots/tap-histogram.png) |

## Components

New in 0.3.0, along with `loading` on every chart, `badgeCount` on `MetricTile` and the `LocalChartAnimations` switch.

| Composable | Main parameters | Touch |
|---|---|---|
| `DataTable<T>` | `items`, `columns` of `TableColumn` (`numeric`, `dataBar`, `higherIsBetter`, `format`), `sort`, `onSortChange` | tap a header to sort, scroll sideways |
| `StatGroup` | `items` of `Stat(label, value, deltaText, direction, higherIsBetter, comparedTo, trend)`, `columns` | |
| `CompareSlider` | `beforeData`, `afterData`, `labels`, `yRange`, `goal`, `position` | drag the handle, tap bars |
| `RollingNumber` | `value`, `style` | |
| `CountdownDisplay` | `remaining`, `format` | |
| `ChartSkeleton` | `Line`, `Bar`, `Donut`, `MetricTile` | |
| `EventTimeline` | `events` of `TimelineEvent(time, title, detail, shape, color, state)` | |
| `Stepper` | `steps` of `Step`, `currentStepIndex`, `orientation`, `onStepClick` | tap a marker |
| `Rating` | `value`, `onValueChange`, `max`, `shape` (`Star`, `Heart`, `Sunny`, `Cookie`), `allowHalfSteps` | tap, drag |
| `StatusDot` / `StatusRow` | `status` (`Live`, `Ok`, `Warn`, `Error`, `Off`) | |

| Data table | Stats | Compare slider |
|---|---|---|
| ![Data table](docs/screenshots/table.png) | ![Stats](docs/screenshots/stats.png) | ![Compare slider](docs/screenshots/compare.png) |
| **Rolling numbers** | **Loading** | **Event timeline** |
| ![Rolling numbers and countdown](docs/screenshots/rolling.png) | ![Loading skeletons](docs/screenshots/skeleton.png) | ![Event timeline](docs/screenshots/events.png) |
| **Stepper** | **Rating** | **Status and badges** |
| ![Stepper](docs/screenshots/stepper.png) | ![Rating](docs/screenshots/rating.png) | ![Status and badges](docs/screenshots/status.png) |

```kotlin
DataTable(
    items = products,
    columns = listOf(
        TableColumn("Product") { it.name },
        TableColumn("Revenue", numeric = true, dataBar = true, format = { "${it / 1000}k" }) { it.revenue },
        TableColumn("Change", numeric = true, higherIsBetter = true) { it.changePct },   // written "+12%"
    ),
    sort = sort,
    onSortChange = { sort = it },
)

StatGroup(listOf(Stat("Return rate", "2.4%", "−0.6 pt", TrendDirection.Down, higherIsBetter = false, comparedTo = "vs Nov")))

CompareSlider(novSteps, decSteps, days, beforeLabel = "Nov", afterLabel = "Dec", yRange = 0f..15f, goal = Goal(10f, "Goal 10k"))

RollingNumber("2,045")
CountdownDisplay(4.minutes + 59.seconds)          // shows what you pass; you do the counting

EventTimeline(listOf(TimelineEvent("09:52", "Arriving", "4 km to go", state = EventState.Current)))
Stepper(listOf(Step("Account"), Step("Data", "2 files"), Step("Share")), currentStepIndex = 1, onStepClick = { current = it })
Rating(4.5f, onValueChange = { rating = it }, allowHalfSteps = true)

StatusRow("API", "Live, 42 ms", Status.Live)
MetricTile("Alerts", "Needs a look", badgeCount = 3)   // for icon badges use Material 3's BadgedBox and Badge
```

### Loading

Every chart, `Sparkline` and `MetricTile` take `loading = true`, which shows a shimmering placeholder where the chart will be. `ChartSkeleton` gives the same placeholders on their own, and `Modifier.skeleton(visible, shape)` turns anything else into one.

```kotlin
LineChart(series, xLabels = months, loading = data == null)
```

### Turning animations off

```kotlin
CompositionLocalProvider(LocalChartAnimations provides false) {
    // Nothing in the library moves in here: no entrances, sliding, rolling, morphing, shimmer or pulse.
}
```

The system's "remove animations" accessibility setting is honoured either way.

### Large text

At a font scale of 1.5 and up, `StatGroup` becomes one column and `EventTimeline` puts each time above its title. `Stepper` stacks from 1.3, or sooner if a title would not fit. `RollingNumber` and `CountdownDisplay` stop growing at 1.4 times their size. `DataTable` scrolls sideways.

## Design notes

Google publishes no Material 3 Expressive chart guide that I could find, so these choices borrow from the nearest sources:

- [Material 2 data visualization](https://m2.material.io/design/communication/data-visualization.html) (no longer maintained): slightly rounded bar tops that keep lengths readable, zero baselines, details on demand without covering the plot, legends above the chart on phones, threshold lines, motion between data states.
- [Material 3 progress indicators](https://m3.material.io/components/progress-indicators/specs): wavy active indicator and separated track, with the wave easing out at both ends.
- A critique and mockup generated with Google Gemini: no waves on data, larger headline values, muted unselected bars, a mean line, bubble sizes and better separated series colours.
- The [Google Health app](https://9to5google.com/2026/12/04/google-health-5-14-update-search-today/): pill tiles whose background fills toward a goal.

If you need scrolling, zooming or very large datasets, use a mature library such as [Vico](https://github.com/patrykandpatrick/vico). This one aims at the Expressive look for small, glanceable data.

## Install

The library is on Maven Central:

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("io.github.waadarsh:expressive-charts:0.3.0")
}
```

`mavenCentral()` is already in the repositories of a new Android project.

The library is built with Compose BOM 2026.12.00, so the app needs `compileSdk` 37.1 or later.

## Quick start

```kotlin
val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun")
val sales = listOf(
    ChartSeries("Phones", listOf(32f, 45f, 38f, 60f, 54f, 72f)),
    ChartSeries("Tablets", listOf(18f, 22f, 30f, 26f, 40f, 36f)),
)

LineChart(series = sales, xLabels = months)
BarChart(series = sales, categories = months, mode = BarMode.Stacked)
```

## Charts

Every composable takes a `modifier` and `colors`. Plots are 220 dp tall (`ExpressiveChartDefaults.Height`) unless you pass `height`; legends and readouts add to that. Horizontal bar, funnel and bullet charts grow with their rows, and the calendar heatmap is sized by `cellSize`.

The charts and options below from `HorizontalBarChart` onwards, along with `height`, `viewport`, `annotations` and `LineStyle.Step`, arrived in 0.2.0.

| Composable | Main parameters | Touch |
|---|---|---|
| `LineChart` | `series`, `xLabels`, `style` (`Straight`, `Smooth`), `showMarkers`, `xValues`, `xFormatter`, `valueFormatter`, `showLatest` | tap, drag |
| `AreaChart` | `series`, `xLabels`, `stacked`, `style`, `xValues`, `xFormatter`, `valueFormatter`, `showLatest` | tap, drag |
| `BarChart` | `series`, `categories`, `mode` (`Grouped`, `Stacked`), `valueFormatter`, `barColor`, `showLatest` | tap, drag |
| `PieChart` / `DonutChart` | `entries`, `holeFraction`, `valueFormatter`, `centerValue`, `centerLabel` | tap |
| `RingChart` | `rings`, `wavy`, `animateWave` | |
| `GaugeChart` | `value`, `range`, `label`, `valueLabel`, `unit`, `wavy`, `animateWave` | |
| `ScatterChart` | `series` of `ScatterPoint(x, y, size?)` | tap |
| `Histogram` | `values`, `binCount` (approximate; bins get round edges), `showMean` | tap, drag |
| `Heatmap` | `values` (rows), `rowLabels`, `columnLabels` | tap, drag |
| `RadarChart` | `series`, `axes` (three or more) | |
| `BoxPlot` | `groups` of `BoxStats.from(samples)` | |
| `CandlestickChart` | `candles` | tap, drag |
| `TimelineChart` | `spans`, `formatTick` | |
| `MetricTile` | `label`, `value`, `progress`, `icon`, `indicator` (`Fill`, `Wave`) | |
| `Sparkline` | `values` | |
| `HorizontalBarChart` | `series`, `categories`, `mode`, `valueFormatter`, `barColor` | tap |
| `ComboChart` | `bars` (left axis), `lines` (right axis), `categories`, `barFormatter`, `lineFormatter`, `annotations` | tap, drag |
| `WaterfallChart` | `steps` of `WaterfallStep(label, value, isTotal)` | tap, drag |
| `FunnelChart` | `stages` of `FunnelStage(label, value)` | tap |
| `BulletChart` | `items` of `Bullet(label, value, target, max, bands)` | |
| `RangeBandChart` | `low`, `high`, `line`, `xLabels`, `style` | tap, drag |
| `CalendarHeatmap` | `values` (one per day), `firstRow`, `weekLabel`, `dayLabel`, `cellSize` | tap, scroll |

```kotlin
// Show 14 points at a time: pinch to zoom, drag to scroll, tap to select
LineChart(series, xLabels = dates, viewport = rememberChartViewport(visibleItems = 14))

// Notes on a line, area, bar or combo chart
LineChart(series, annotations = listOf(ChartAnnotation.Range(4, 6, "Traffic"), ChartAnnotation.Point(3, "Top speed")))

LineChart(prices, style = LineStyle.Step, height = 320.dp)

ComboChart(bars = orders, lines = returnRate, categories = months, lineFormatter = { "$it%" })

WaterfallChart(listOf(WaterfallStep("Start", 420f), WaterfallStep("Fees", -90f), WaterfallStep("End", isTotal = true)))
```

`viewport` works on `LineChart`, `AreaChart`, `BarChart` and `CandlestickChart`. A tap still selects, but a drag scrolls instead of scrubbing. When zoomed in, the bar under the axis can be dragged, or tapped to jump.

`LineChart`, `AreaChart` and `BarChart` also take `goal = Goal(value, label)`.

```kotlin
AreaChart(series = sales, xLabels = months, stacked = true)

BarChart(series = sales, categories = months, goal = Goal(50f, "Target"))

MetricTile("Steps", "2,045", progress = 0.25f)

Sparkline(listOf(61f, 64f, 60f, 67f, 72f))

DonutChart(listOf(PieEntry("Rent", 42f), PieEntry("Food", 25f), PieEntry("Other", 33f)))

RingChart(listOf(Ring("Move", 0.82f), Ring("Stand", 0.7f)))

GaugeChart(value = 68f, range = 0f..100f, label = "Battery health")

ScatterChart(listOf(ScatterSeries("A", listOf(ScatterPoint(1f, 2f), ScatterPoint(3f, 5f)))))

Histogram(values = samples, binCount = 9)

Heatmap(values = listOf(listOf(1f, 2f), listOf(3f, 4f)), rowLabels = listOf("AM", "PM"), columnLabels = listOf("Mon", "Tue"))

RadarChart(series = listOf(ChartSeries("X", listOf(80f, 65f, 90f))), axes = listOf("Speed", "Battery", "Camera"))

BoxPlot(listOf(BoxGroup("North", BoxStats.from(samples)!!)))   // from() returns null for no data

CandlestickChart(listOf(Candle("1", open = 100f, high = 108f, low = 96f, close = 104f)))

TimelineChart(listOf(TimelineSpan("Design", 9f, 11.5f)), formatTick = { "${it.toInt()}:00" })
```

### Units, uneven times, colours and events

```kotlin
// Units on the axis, header and screen reader text
BarChart(series, categories, valueFormatter = { "${it.roundToInt()} min" })

// A colour per bar; Color.Unspecified keeps the series colour
BarChart(series, categories, barColor = { _, i -> eventColors[i] })

// Samples at uneven times
LineChart(speed, xValues = listOf(0f, 1f, 3f, 9f), xFormatter = { "${it.roundToInt()} min" })

// Events on a line: a series that is NaN except where something happened draws as isolated markers
LineChart(listOf(ChartSeries("Speed", listOf(20f, 40f, 30f)), ChartSeries("Brake", listOf(Float.NaN, 40f, Float.NaN))))

DonutChart(entries, centerValue = "15.6 min", centerLabel = "Moving")

GaugeChart(value = 26f, range = 0f..50f, unit = "dB-Hz")
```

`xValues` is shared by every series in a chart and must be ascending.

## Colour and theming

Chrome (grid, labels, tracks) comes from `MaterialTheme`. Series use the theme's `primary`, `tertiary` and `secondary` where those are easy to tell apart (including with simulated red-green colour blindness), and hues grown from `primary` otherwise. Every default series colour has at least 3:1 contrast against `surfaceContainer`. Marker shapes differ too.

```kotlin
ExpressiveChartDefaults.colors()          // default, described above
ExpressiveChartDefaults.themeColors()     // series taken straight from theme roles
ExpressiveChartDefaults.distinctColors()  // fixed hues that ignore the theme
```

Override one series with `ChartSeries(..., color = Color(0xFF00897B))`, or everything with `colors().copy(...)`. After six series the colours repeat, so group the tail into "Other".

Motion uses the theme's `motionScheme`, so wrap your app in `MaterialExpressiveTheme` to get the expressive springs.

## Behaviour and limits

- `NaN` and infinite values are gaps in line charts and are ignored or treated as zero elsewhere.
- Smooth lines use monotone interpolation, so they never overshoot the data. Waves are used only for progress (gauge, optional rings and metric tiles), never on data lines.
- Stacked areas treat negative values as zero. Stacked bars grow negatives downward.
- Line, area, bar, pie, donut, ring, gauge and radar charts, and sparklines, spring from old values to new ones; axes jump to their new range. Histogram, heatmap, scatter, box plot, candlestick and timeline replay their entrance. Selecting a mark mutes the others.
- Overlapping area charts get hard to read past two series; use `stacked = true`.
- These are in-app Compose components. They cannot be used in home-screen widgets (Glance), which do not support `Canvas`.
- With nothing selected, a single-series line or area chart headlines its latest value and a bar chart shows none. `showLatest` changes either.
- Crowded category labels on bar and box plots wrap onto up to three lines, or slant when a word will not fit (long slanted ones are cut with an ellipsis). Other crowded x labels, and categories too thin even to slant, are thinned.
- Zoom stops at three items. With a `viewport`, line, area and bar charts keep one y axis for the whole series; the candlestick axis follows what is on screen.
- A combo chart's two scales can suggest a link that is not there; use two charts when the measures are not closely related.
- `animateWave` redraws every frame, so it is off by default.
- Screen readers get a summary per chart. Line, area, bar, histogram, candlestick, box plot, pie, donut, scatter and heatmap charts also offer "Next item" and "Previous item" actions. This has not been tested with TalkBack.

## Releasing

Publishing a GitHub release tagged like `v0.2.0` runs [the release workflow](.github/workflows/release.yml), which tests, signs and publishes that version to Maven Central. It needs four repository secrets: `MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD` (a Central Portal user token), and `SIGNING_KEY` and `SIGNING_PASSWORD` (an armored GPG private key and its passphrase). The `io.github.waadarsh` namespace must be verified in the Central Portal. A version published to Maven Central cannot be changed or removed.

## Build

JDK 21, Android SDK with platform 37.1.

```sh
./gradlew :charts:testDebugUnitTest lint assembleDebug
./gradlew :sample:installDebug
```

`sample/` is a gallery of every chart and component, with a switch for animations (`--es motion off` starts without them). To open a single one:

```sh
adb shell am start -n io.github.waadarsh.expressivecharts.sample/.MainActivity --es chart donut
```

The unit tests cover the maths (scales, interpolation, stacking, slices, bins, quartiles). They also cover the components' rules, such as sorting, signs, countdown text and rating positions. There are no UI or screenshot tests.

## Licence

[Apache License 2.0](LICENSE). You may use, modify and redistribute it, including commercially.

Copyright 2026 waadarsh
