package com.example.fitnesstracker.domain.weight

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeightWeeklyAverageTest {

    private fun day(y: Int, mo: Int, d: Int) = LocalDate.of(y, mo, d).toEpochDay()
    private fun m(day: Long, kg: Double) = WeightMeasurement(dateEpochDay = day, weightKg = kg)

    @Test fun weekStartIsMonday() {
        for (offset in 0L..13L) {
            val d = day(2026, 11, 23) + offset
            assertEquals(DayOfWeek.MONDAY, LocalDate.ofEpochDay(WeightChartData.weekStart(d)).dayOfWeek)
        }
        assertEquals(day(2026, 11, 23), WeightChartData.weekStart(day(2026, 11, 29)))
        assertEquals(day(2026, 11, 30), WeightChartData.weekStart(day(2026, 11, 30)))
    }

    @Test fun averagesPerCalendarWeek() {
        // Mo 23.11. bis So 29.11. = eine Woche, Mo 30.11. gehört zur nächsten
        val weeks = WeightChartData.weeklyAverages(
            listOf(m(day(2026, 11, 23), 80.0), m(day(2026, 11, 29), 82.0), m(day(2026, 11, 30), 79.0))
        )
        assertEquals(2, weeks.size)
        assertEquals(day(2026, 11, 23), weeks[0].startDay)
        assertEquals(81.0, weeks[0].weightKg, 1e-9)
        assertEquals(day(2026, 11, 30), weeks[0].endDay)
        assertEquals(79.0, weeks[1].weightKg, 1e-9)
    }

    @Test fun sliceKeepsWeeksTouchingTheWindow() {
        val data = listOf(m(day(2026, 11, 2), 85.0), m(day(2026, 11, 18), 82.0), m(day(2026, 11, 27), 80.0))
        val slice = WeightChartData.sliceFor(data, ChartRange.WEEK, day(2026, 11, 29))!!
        // Fenster 22.11.–29.11.: berührt die Woche ab 16.11. (bis 22.11.) und die ab 23.11.
        assertEquals(listOf(day(2026, 11, 16), day(2026, 11, 23)), slice.weeks.map { it.startDay })
    }
}
