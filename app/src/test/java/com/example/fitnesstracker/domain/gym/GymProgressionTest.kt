package com.example.fitnesstracker.domain.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GymProgressionTest {

    private fun session(id: Long, start: Long, ended: Long? = start + 1000) =
        WorkoutSessionData(id, dateEpochDay = id, startedAt = start, endedAt = ended)

    private fun set(sessionId: Long, exerciseId: Long, reps: Int, order: Long, kg: Double = 50.0) =
        WorkoutSetData(sessionId, exerciseId, "Ü", kg, reps, order)

    @Test fun lastPerformancePicksNewestFinishedWithExercise() {
        val sessions = listOf(session(1, 100), session(2, 200), session(3, 300, null), session(4, 400))
        val sets = listOf(
            set(1, 7, 10, 1), set(2, 7, 9, 2), set(2, 7, 8, 3),
            set(3, 7, 5, 4), set(4, 9, 5, 5)
        )
        val r = GymCalculator.lastPerformance(7, currentSessionId = 4, sessions, sets)
        assertNotNull(r)
        assertEquals(2L, r!!.sessionId)
        assertEquals(listOf(9, 8), r.sets.map { it.reps })
    }

    @Test fun lastPerformanceIgnoresCurrentAndUnfinished() {
        val sessions = listOf(session(1, 100, null), session(2, 200))
        val sets = listOf(set(1, 7, 10, 1), set(2, 7, 10, 2))
        assertNull(GymCalculator.lastPerformance(7, 2, sessions, sets))
    }

    /** Übung 7: Routine 1 und 3 mit 6 Wdh., Routine 2 mit 8 Wdh. */
    private val targets = mapOf(1L to 6..6, 2L to 8..8, 3L to 6..6)

    private fun last(routineId: Long?, vararg history: Pair<Long?, Double>): Double? {
        val sessions = history.mapIndexed { i, (routine, _) -> session(i + 1L, i * 100L).copy(routineId = routine) }
        val sets = history.mapIndexed { i, (_, kg) -> set(i + 1L, 7, 6, i + 1L, kg) }
        return GymCalculator.lastPerformance(7, 99, sessions, sets, routineId, targets)?.sets?.single()?.weightKg
    }

    @Test fun lastPerformanceSeparatesRepTargets() {
        assertEquals(100.0, last(1, 1L to 100.0, 2L to 80.0)!!, 0.0)
        assertEquals(80.0, last(2, 2L to 80.0, 1L to 100.0)!!, 0.0)
        // Gleiches Ziel in einer anderen Routine zählt mit
        assertEquals(105.0, last(1, 1L to 100.0, 3L to 105.0, 2L to 80.0)!!, 0.0)
    }

    @Test fun lastPerformanceWithoutMatchingTarget() {
        assertNull(last(1, 2L to 80.0))
        // Gelöschte Routine oder freies Workout: Ziel unbekannt, besser als nichts
        assertEquals(90.0, last(1, 55L to 90.0, 2L to 80.0)!!, 0.0)
        // Ohne eigenes Ziel zählt jedes Training
        assertEquals(80.0, last(null, 1L to 100.0, 2L to 80.0)!!, 0.0)
    }

    @Test fun recentPerformancesAreLimitedAndNewestFirst() {
        // Trainings 1..14, abwechselnd Routine 1 (6 Wdh.) und 2 (8 Wdh.)
        val sessions = (1L..14L).map { session(it, it * 100).copy(routineId = if (it % 2 == 1L) 1L else 2L) }
        val sets = (1L..14L).map { set(it, 7, 6, it) }
        val r = GymCalculator.recentPerformances(7, 99, sessions, sets, routineId = 1, targets = targets)
        assertEquals(listOf(13L, 11L, 9L, 7L, 5L), r.map { it.sessionId })
    }

    @Test fun reduceWhenAnySetBelowMin() {
        val last = listOf(set(1, 7, 12, 1), set(1, 7, 7, 2), set(1, 7, 12, 3))
        assertEquals(ProgressionHint.REDUCE, GymCalculator.progressionHint(3, 8, 12, last))
    }

    @Test fun increaseWhenAllSetsAtMax() {
        val last = listOf(set(1, 7, 12, 1), set(1, 7, 12, 2), set(1, 7, 13, 3))
        assertEquals(ProgressionHint.INCREASE, GymCalculator.progressionHint(3, 8, 12, last))
    }

    @Test fun noIncreaseWithFewerSetsThanPlanned() {
        val last = listOf(set(1, 7, 12, 1), set(1, 7, 12, 2))
        assertEquals(ProgressionHint.NONE, GymCalculator.progressionHint(3, 8, 12, last))
    }

    @Test fun noneInBetweenOrEmpty() {
        val last = listOf(set(1, 7, 10, 1), set(1, 7, 12, 2), set(1, 7, 9, 3))
        assertEquals(ProgressionHint.NONE, GymCalculator.progressionHint(3, 8, 12, last))
        assertEquals(ProgressionHint.NONE, GymCalculator.progressionHint(3, 8, 12, emptyList()))
    }

    @Test fun equalMinAndMaxAtTargetGivesIncrease() {
        val last = listOf(set(1, 7, 5, 1), set(1, 7, 5, 2))
        assertEquals(ProgressionHint.INCREASE, GymCalculator.progressionHint(2, 5, 5, last))
    }
}
