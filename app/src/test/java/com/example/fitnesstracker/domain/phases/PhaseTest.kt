package com.example.fitnesstracker.domain.phases

import com.example.fitnesstracker.domain.calories.ActivityLevel
import com.example.fitnesstracker.domain.calories.CalorieCalculator
import com.example.fitnesstracker.domain.calories.CalorieDirection
import com.example.fitnesstracker.domain.calories.CalorieNote
import com.example.fitnesstracker.domain.calories.CalorieProfile
import com.example.fitnesstracker.domain.calories.MacroSplit
import com.example.fitnesstracker.domain.calories.Sex
import com.example.fitnesstracker.domain.weight.WeightMeasurement
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseTest {

    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()

    private val cut = PhaseBlock(PhaseType.CUT, 12, 5, PhaseRateUnit.PERCENT_PER_WEEK, percentPerWeek = 0.5)
    private val maint = PhaseBlock(PhaseType.MAINTENANCE, 6, 7)
    private val bulk = PhaseBlock(PhaseType.BULK, 8, 11, PhaseRateUnit.KCAL_PER_DAY, kcalPerDay = 300)
    private val plan = PhasePlan(enabled = true, blocks = listOf(cut, maint, bulk))

    @Test fun firstMondayOfMonth() {
        assertEquals(day(2026, 12, 7), PhaseCalendar.firstMonday(2026, 12))
        assertEquals(day(2027, 6, 7), PhaseCalendar.firstMonday(2027, 6))
        assertEquals(day(2027, 3, 1), PhaseCalendar.firstMonday(2027, 3)) // 1.3.2027 ist ein Montag
    }

    @Test fun phaseRunsFromFirstMondayToSundayBeforeNextPhase() {
        val inst = PhaseCalendar.instance(cut, 2026)
        assertEquals(day(2026, 12, 7), inst.startDay)
        assertEquals(day(2027, 6, 6), inst.endDay)
        assertEquals(DayOfWeek.SUNDAY, LocalDate.ofEpochDay(inst.endDay).dayOfWeek)
        assertEquals(26, inst.weeks)
    }

    @Test fun everyMonthHasAtLeastFourWeeks() {
        for (year in 2026..2030) for (month in 1..12) {
            val inst = PhaseCalendar.instance(PhaseBlock(PhaseType.CUT, month, month), year)
            assertTrue("$year-$month", inst.weeks in 4..5)
        }
    }

    @Test fun monthsWrapOverYearEnd() {
        assertEquals(listOf(8, 9, 10, 11, 12, 1), PhaseBlock(PhaseType.BULK, 8, 1).months)
        assertEquals(listOf(6), PhaseBlock(PhaseType.CUT, 6, 6).months)
        assertEquals(12, PhaseBlock(PhaseType.CUT, 1, 12).months.size)
    }

    @Test fun overlapDetection() {
        assertTrue(PhaseCalendar.overlappingMonths(plan.blocks).isEmpty())
        assertEquals(setOf(5), PhaseCalendar.overlappingMonths(plan.blocks + PhaseBlock(PhaseType.BULK, 5, 5)))
    }

    @Test fun activePhase() {
        assertEquals(PhaseType.CUT, PhaseCalendar.active(plan, day(2027, 6, 6))?.block?.type)
        assertEquals(PhaseType.MAINTENANCE, PhaseCalendar.active(plan, day(2027, 6, 7))?.block?.type)
        // Dezember beginnt erst am 7.12.: davor läuft noch der Bulk (Aug–Nov endet am So 6.12.)
        assertEquals(PhaseType.BULK, PhaseCalendar.active(plan, day(2026, 12, 6))?.block?.type)
        assertNull(PhaseCalendar.active(plan.copy(enabled = false), day(2027, 1, 10)))
    }

    @Test fun gapMonthHasNoPhase() {
        val p = PhasePlan(true, listOf(cut))
        assertNull(PhaseCalendar.active(p, day(2027, 7, 1)))
    }

    @Test fun percentCutProjection() {
        // 26 Wochen à 0,5 %: 85 * 0,995^26 ≈ 74,6 kg
        assertEquals(85.0 * Math.pow(0.995, 26.0), PhaseProjector.endWeight(cut, 85.0, 26 * 7), 0.01)
    }

    @Test fun bulkIsCappedAt500() {
        val big = PhaseBlock(PhaseType.BULK, 8, 8, PhaseRateUnit.KCAL_PER_DAY, kcalPerDay = 800)
        assertEquals(80.0 + 500.0 * 7 / 7700, PhaseProjector.endWeight(big, 80.0, 7), 1e-9)
    }

    @Test fun cutRespectsMaxDeficit() {
        val c = PhaseBlock(PhaseType.CUT, 1, 1, PhaseRateUnit.KCAL_PER_DAY, kcalPerDay = 1000)
        assertEquals(-600.0, PhaseProjector.signedKcalPerDay(c, 80.0, 600), 1e-9)
    }

    @Test fun upcomingChainsWeights() {
        val f = PhaseProjector.upcoming(plan, day(2026, 12, 10), 85.0)
        assertTrue(f.first().isCurrent)
        assertEquals(PhaseType.CUT, f.first().instance.block.type)
        assertEquals(85.0, f.first().startKg, 1e-9)
        assertEquals(f[0].endKg, f[1].startKg, 1e-9)
        assertEquals(f[1].startKg, f[1].endKg, 1e-9) // Maintenance
        assertTrue(f[2].endKg > f[2].startKg) // Bulk
        assertFalse(f[1].isCurrent)
    }

    @Test fun pastPhaseComparesPlanAndActual() {
        val p = PhasePlan(true, listOf(PhaseBlock(PhaseType.CUT, 1, 1, PhaseRateUnit.KCAL_PER_DAY, kcalPerDay = 770)))
        val inst = PhaseCalendar.instance(p.blocks[0], 2026) // 5.1.2026 bis 1.2.2026
        val m = listOf(
            WeightMeasurement(inst.startDay, 80.0),
            WeightMeasurement(inst.startDay + 14, 79.2)
        )
        val past = PhaseProjector.past(p, day(2026, 3, 1), m)
        assertEquals(1, past.size)
        assertEquals(78.6, past[0].plannedEndKg, 1e-9) // 14 Tage à 770 kcal = 1,4 kg weniger
        assertEquals(79.2, past[0].actualEndKg, 1e-9)
    }

    // ---------- Kalorienziel aus der Phase ----------
    // 85 kg: BMR 1830, TDEE 2836,5

    private val male = CalorieProfile(180, 30, Sex.MALE, ActivityLevel.MODERATE, MacroSplit(30, 40, 30))

    @Test fun maintenancePhaseGivesTdee() {
        val r = CalorieCalculator.calculate(male, 85.0, null, 0, phase = maint)
        assertEquals(CalorieNote.PHASE, r.note)
        assertEquals(CalorieDirection.MAINTAIN, r.direction)
        assertEquals(PhaseType.MAINTENANCE, r.phase)
        assertEquals(0, r.appliedDeltaKcal)
    }

    @Test fun cutPhaseUsesKcal() {
        val c = PhaseBlock(PhaseType.CUT, 1, 1, PhaseRateUnit.KCAL_PER_DAY, kcalPerDay = 500)
        val r = CalorieCalculator.calculate(male, 85.0, null, 0, phase = c)
        assertEquals(CalorieNote.PHASE, r.note)
        assertEquals(500, r.appliedDeltaKcal)
    }

    @Test fun bulkPhaseIsCapped() {
        val b = PhaseBlock(PhaseType.BULK, 1, 1, PhaseRateUnit.KCAL_PER_DAY, kcalPerDay = 800)
        val r = CalorieCalculator.calculate(male, 85.0, null, 0, phase = b)
        assertEquals(CalorieDirection.GAIN, r.direction)
        assertEquals(500, r.appliedDeltaKcal)
    }

    @Test fun cutPhaseIsCappedByDefaultMaxDeficit() {
        val c = PhaseBlock(PhaseType.CUT, 1, 1, PhaseRateUnit.KCAL_PER_DAY, kcalPerDay = 1500)
        val r = CalorieCalculator.calculate(male, 85.0, null, 0, phase = c)
        assertEquals(CalorieNote.PHASE_CAPPED, r.note)
        // Standard: 25 % von 2836,5 = 709
        assertEquals(709, r.appliedDeltaKcal)
    }
}
