package io.github.waadarsh.expressivecharts

import io.github.waadarsh.expressivecharts.internal.AxisScale
import io.github.waadarsh.expressivecharts.internal.MINUS
import io.github.waadarsh.expressivecharts.internal.badgeText
import io.github.waadarsh.expressivecharts.internal.clampedTextPx
import io.github.waadarsh.expressivecharts.internal.countdownText
import io.github.waadarsh.expressivecharts.internal.isRising
import io.github.waadarsh.expressivecharts.internal.niceScale
import io.github.waadarsh.expressivecharts.internal.ratingAt
import io.github.waadarsh.expressivecharts.internal.ratingFill
import io.github.waadarsh.expressivecharts.internal.rollTarget
import io.github.waadarsh.expressivecharts.internal.signedChange
import io.github.waadarsh.expressivecharts.internal.sortCaption
import io.github.waadarsh.expressivecharts.internal.statColumns
import io.github.waadarsh.expressivecharts.internal.wholeTicks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ComponentsTest {
    private data class Row(val name: String, val units: Int, val change: Float?)

    private val rows = listOf(Row("tablets", 188, -4f), Row("Phones", 412, 12f), Row("Watches", 96, null))
    private val columns: List<TableColumn<Row, *>> = listOf(
        TableColumn("Product") { row: Row -> row.name },
        TableColumn("Units", numeric = true) { row: Row -> row.units },
        TableColumn("Change", numeric = true, higherIsBetter = true) { row: Row -> row.change },
    )

    private fun names(sort: TableSort?) = sorted(rows, columns, sort).map { it.name }

    @Test
    fun tableSortsByColumnType() {
        assertEquals(listOf("Phones", "tablets", "Watches"), names(TableSort(0)))
        assertEquals(listOf("Phones", "tablets", "Watches"), names(TableSort(1, descending = true)))
        assertEquals(listOf("Watches", "tablets", "Phones"), names(TableSort(1)))
    }

    @Test
    fun missingCellsStayLastInBothDirections() {
        assertEquals(listOf("tablets", "Phones", "Watches"), names(TableSort(2)))
        assertEquals(listOf("Phones", "tablets", "Watches"), names(TableSort(2, descending = true)))
    }

    @Test
    fun noSortOrAnUnknownColumnKeepsTheOrderGiven() {
        assertEquals(listOf("tablets", "Phones", "Watches"), names(null))
        assertEquals(listOf("tablets", "Phones", "Watches"), names(TableSort(9)))
    }

    @Test
    fun tappingAHeaderFlipsItOrStartsAFittingDirection() {
        assertEquals(TableSort(1, descending = true), nextSort(null, 1, numeric = true))
        assertEquals(TableSort(0, descending = false), nextSort(TableSort(1, true), 0, numeric = false))
        assertEquals(TableSort(1, descending = false), nextSort(TableSort(1, true), 1, numeric = true))
    }

    @Test
    fun captionNamesTheOrder() {
        assertEquals("Tap a column to sort.", sortCaption(null, false, false))
        assertEquals("Tap a column to sort. Sorted by revenue, highest first.", sortCaption("Revenue", true, true))
        assertEquals("Tap a column to sort. Sorted by product, A to Z.", sortCaption("Product", false, false))
    }

    @Test
    fun changesAlwaysCarryASign() {
        assertEquals("+8%", signedChange("8%", 8.0))
        assertEquals("+8%", signedChange("+8%", 8.0))
        assertEquals("${MINUS}9%", signedChange("-9%", -9.0))
        assertEquals("${MINUS}9k", signedChange("9k", -9.0))
        assertEquals("0%", signedChange("0%", 0.0))
    }

    @Test
    fun changeColumnsDefaultToSignedPercentages() {
        Locale.setDefault(Locale.US)
        assertEquals("+12%", columns[2].text(rows[1]))
        assertEquals("${MINUS}4%", columns[2].text(rows[0]))
        assertEquals("–", columns[2].text(rows[2]))
        assertEquals("412", columns[1].text(rows[1]))
    }

    @Test
    fun statsStackAtLargeText() {
        assertEquals(2, statColumns(2, 1f))
        assertEquals(2, statColumns(2, 1.3f))
        assertEquals(1, statColumns(2, 2f))
        assertEquals(1, statColumns(0, 1f))
    }

    @Test
    fun aFallIsGoodWhenLowerIsBetter() {
        val rate = Stat("Returns", "2.4%", direction = TrendDirection.Down, higherIsBetter = false)
        assertEquals(true, rate.isGood())
        assertEquals(false, rate.copy(higherIsBetter = true).isGood())
        assertNull(rate.copy(direction = TrendDirection.Flat).isGood())
    }

    @Test
    fun compareReadoutGivesBothValuesAndTheSignedChange() {
        val whole: (Float) -> String = { if (it.isFinite()) it.toInt().toString() else "–" }
        assertEquals("Thu  ·  Nov 9 vs Dec 12 (+3)", compareReadout("Thu", "Nov", 9f, "Dec", 12f, whole))
        assertEquals("Sun  ·  Nov 9 vs Dec 6 (${MINUS}3)", compareReadout("Sun", "Nov", 9f, "Dec", 6f, whole))
        assertEquals("Mon  ·  Nov – vs Dec 6", compareReadout("Mon", "Nov", null, "Dec", 6f, whole))
    }

    @Test
    fun wholeNumberDataGetsWholeTicks() {
        val scale: AxisScale = niceScale(0f, 2f, 4)
        assertEquals(listOf(0f, 1f, 2f), wholeTicks(scale, listOf(1f, 2f)))
        assertEquals(scale.ticks, wholeTicks(scale, listOf(0.5f, 2f)))
    }

    @Test
    fun digitsRollTheShortWayInTheDirectionOfChange() {
        assertEquals(10f, rollTarget(9f, 0, up = true))
        assertEquals(-1f, rollTarget(0f, 9, up = false))
        assertEquals(5f, rollTarget(2f, 5, up = true))
        assertEquals(15f, rollTarget(12f, 5, up = true))
        assertEquals(4f, rollTarget(4f, 4, up = false))
    }

    @Test
    fun risingIsJudgedByTheNumber() {
        assertEquals(true, isRising("999", "1,000"))
        assertEquals(false, isRising("2,045", "2,044"))
    }

    @Test
    fun countdownRoundsUpAndStopsAtZero() {
        assertEquals("04:59", countdownText(4.minutes + 59.seconds, hours = false))
        assertEquals("00:01", countdownText(200.milliseconds, hours = false))
        assertEquals("00:00", countdownText((-5).seconds, hours = false))
        assertEquals("75:00", countdownText(75.minutes, hours = false))
        assertEquals("1:05:09", countdownText(1.hours + 5.minutes + 9.seconds, hours = true))
    }

    @Test
    fun displayTextStopsGrowing() {
        assertEquals(45f, clampedTextPx(45f, 45f))
        assertEquals(63f, clampedTextPx(90f, 45f))
    }

    @Test
    fun ratingFollowsThePointer() {
        assertEquals(3f, ratingAt(110f, 200f, 5, halfSteps = false, rtl = false))
        assertEquals(3f, ratingAt(110f, 200f, 5, halfSteps = true, rtl = false))
        assertEquals(2.5f, ratingAt(90f, 200f, 5, halfSteps = true, rtl = false))
        assertEquals(1f, ratingAt(-20f, 200f, 5, halfSteps = false, rtl = false))
        assertEquals(0.5f, ratingAt(-20f, 200f, 5, halfSteps = true, rtl = false))
        assertEquals(5f, ratingAt(400f, 200f, 5, halfSteps = false, rtl = false))
        assertEquals(5f, ratingAt(0f, 200f, 5, halfSteps = false, rtl = true))
    }

    @Test
    fun ratingFillsWholeAndPartMarks() {
        assertEquals(1f, ratingFill(4.5f, 3))
        assertEquals(0.5f, ratingFill(4.5f, 4))
        assertEquals(0f, ratingFill(Float.NaN, 0))
    }

    @Test
    fun badgesHideZeroAndCapLargeCounts() {
        assertNull(badgeText(0))
        assertEquals("3", badgeText(3))
        assertEquals("999+", badgeText(1000))
    }

    @Test
    fun steps() {
        assertEquals(StepState.Done, stepState(0, 2))
        assertEquals(StepState.Current, stepState(2, 2))
        assertEquals(StepState.Upcoming, stepState(3, 2))
        assertEquals(false, stacksSteps(StepperOrientation.Auto, 1f, titlesFit = true))
        assertEquals(true, stacksSteps(StepperOrientation.Auto, 2f, titlesFit = true))
        assertEquals(true, stacksSteps(StepperOrientation.Auto, 1f, titlesFit = false))
        assertEquals(false, stacksSteps(StepperOrientation.Horizontal, 2f, titlesFit = false))
    }
}
