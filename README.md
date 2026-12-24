# Expressive Charts

Charts for Jetpack Compose in the style of **Material 3 Expressive**: rounded and wavy forms, shape-library markers, springy entrances and dynamic colour.

Material 3 has no official chart components. This is an independent design, not a Google product.

- Drawn on Compose `Canvas`. No dependencies beyond Compose and Material 3.
- Colours come from `MaterialTheme`, so dynamic colour and dark theme work without setup.
- Each series gets its own marker shape and legend swatch, so identity does not rely on colour alone.
- Every chart exposes a text summary to screen readers.
- `minSdk` 24.

## Gallery

| Line | Wavy line | Area |
|---|---|---|
| ![Line](docs/screenshots/line.png) | ![Wavy line](docs/screenshots/wavy.png) | ![Area](docs/screenshots/area.png) |
| **Stacked area** | **Bar** | **Grouped bar** |
| ![Stacked area](docs/screenshots/area-stacked.png) | ![Bar](docs/screenshots/bar.png) | ![Grouped bar](docs/screenshots/bar-grouped.png) |
| **Stacked bar** | **Pie** | **Donut** |
| ![Stacked bar](docs/screenshots/bar-stacked.png) | ![Pie](docs/screenshots/pie.png) | ![Donut](docs/screenshots/donut.png) |
| **Rings** | **Gauge** | **Scatter** |
| ![Rings](docs/screenshots/ring.png) | ![Gauge](docs/screenshots/gauge.png) | ![Scatter](docs/screenshots/scatter.png) |
| **Histogram** | **Heatmap** | **Radar** |
| ![Histogram](docs/screenshots/histogram.png) | ![Heatmap](docs/screenshots/heatmap.png) | ![Radar](docs/screenshots/radar.png) |
| **Box plot** | **Candlestick** | **Timeline** |
| ![Box plot](docs/screenshots/box.png) | ![Candlestick](docs/screenshots/candlestick.png) | ![Timeline](docs/screenshots/timeline.png) |

Tap or drag to read values:

| Line | Donut | Stacked bar |
|---|---|---|
| ![Line tooltip](docs/screenshots/tap-line.png) | ![Donut selection](docs/screenshots/tap-donut.png) | ![Bar tooltip](docs/screenshots/tap-bar-stacked.png) |

## Install

The library is not on Maven Central. Publish it to your local Maven repository:

```sh
./gradlew :charts:publishToMavenLocal
```

Then, in the app that uses it:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        google()
        mavenCentral()
    }
}

// app/build.gradle.kts
dependencies {
    implementation("io.github.waadarsh:expressive-charts:0.1.0")
}
```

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

Every composable takes a `modifier` and `colors`. Plots are 220 dp tall (`ExpressiveChartDefaults.Height`); legends add to that. The height is currently fixed.

| Composable | Main parameters | Touch |
|---|---|---|
| `LineChart` | `series`, `xLabels`, `style` (`Straight`, `Smooth`, `Wavy`), `showMarkers` | tap, drag |
| `AreaChart` | `series`, `xLabels`, `stacked`, `style` | tap, drag |
| `BarChart` | `series`, `categories`, `mode` (`Grouped`, `Stacked`) | tap, drag |
| `PieChart` / `DonutChart` | `entries`, `holeFraction` | tap |
| `RingChart` | `rings`, `wavy`, `animateWave` | |
| `GaugeChart` | `value`, `range`, `label`, `valueLabel`, `wavy`, `animateWave` | |
| `ScatterChart` | `series` of `ScatterPoint` | tap |
| `Histogram` | `values`, `binCount` | tap, drag |
| `Heatmap` | `values` (rows), `rowLabels`, `columnLabels` | tap, drag |
| `RadarChart` | `series`, `axes` (three or more) | |
| `BoxPlot` | `groups` of `BoxStats.from(samples)` | |
| `CandlestickChart` | `candles` | tap, drag |
| `TimelineChart` | `spans`, `formatTick` | |

```kotlin
AreaChart(series = sales, xLabels = months, stacked = true)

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

## Colour and theming

`ExpressiveChartDefaults.colors()` maps the theme's roles onto chart parts. Wallpaper-derived schemes can produce series colours that are close to each other. When telling series apart matters more, use the fixed hues:

```kotlin
LineChart(sales, colors = ExpressiveChartDefaults.distinctColors())
```

Override one series with `ChartSeries(..., color = Color(0xFF00897B))`, or everything with `ExpressiveChartDefaults.colors().copy(...)`. There are six series colours; after that they repeat, so group the tail into "Other".

## Behaviour and limits

- `NaN` and infinite values are gaps in line charts and are ignored or treated as zero elsewhere.
- Smooth lines use monotone interpolation, so they never overshoot the data. The wavy style is decorative: the line ripples between points but passes through them.
- Stacked areas treat negative values as zero. Stacked bars grow negatives downward.
- Charts replay their entrance when data changes; they do not morph from the old values.
- No zoom, pan or scrolling for long series. Crowded x labels are thinned.
- `animateWave` redraws every frame, so it is off by default.
- Screen readers get one summary per chart, not point-by-point navigation.

## Build

JDK 21, Android SDK with platform 37.1.

```sh
./gradlew :charts:testDebugUnitTest lint assembleDebug
./gradlew :sample:installDebug
```

`sample/` is a gallery of every chart. To open a single one:

```sh
adb shell am start -n io.github.waadarsh.expressivecharts.sample/.MainActivity --es chart donut
```

The unit tests cover the maths (scales, interpolation, stacking, slices, bins, quartiles). There are no UI or screenshot tests.

## Licence

Not chosen yet.
