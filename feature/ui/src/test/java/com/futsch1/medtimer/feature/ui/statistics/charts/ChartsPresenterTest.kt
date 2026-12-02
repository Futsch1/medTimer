package com.futsch1.medtimer.feature.ui.statistics.charts

import com.futsch1.medtimer.feature.ui.statistics.ChartPeriod
import com.futsch1.medtimer.feature.ui.statistics.ChartPoint
import com.futsch1.medtimer.feature.ui.statistics.ChartSample
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals

class ChartsPresenterTest {
    private val monday = LocalDate.of(2026, 2, 2)
    private val friday = monday.plusDays(4)
    private val data = listOf(
        ChartSample("1", "Test", monday, 1.0, 7),
        ChartSample("1", "Test", monday, 3.0, 7),
        ChartSample("1", "Test", friday, 8.0, 7),
        ChartSample("2", "Test", friday, 9.0),
    )

    @Test
    fun `one line per identity and per day with a value`() {
        val lines = chartLines(data, ChartPeriod.DAY, true)
        assertEquals(2, lines.size)
        assertEquals(listOf(ChartPoint(monday, 2.0), ChartPoint(friday, 8.0)), lines.first().points)
        assertEquals(7, lines.first().color)
    }

    @Test
    fun `weekly symptom means give each day equal weight while medication means use doses`() {
        assertEquals(ChartPoint(monday, 5.0), chartLines(data, ChartPeriod.WEEK, true).first().points.single())
        assertEquals(ChartPoint(monday, 4.0), chartLines(data, ChartPeriod.WEEK, false).first().points.single())
    }

    @Test
    fun `months are calendar months and empty periods produce no points`() {
        val points = chartLines(data + ChartSample("1", "Test", monday.plusMonths(2), 8.0), ChartPeriod.MONTH, true).first().points
        assertEquals(listOf(monday.withDayOfMonth(1), monday.plusMonths(2).withDayOfMonth(1)), points.map { it.day })
    }
}
