package com.example.fitnesstracker.service

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseTimerTest {

    // 2 Minuten, gestartet bei 1.000
    private val timer = ExerciseTimer(exerciseId = 1, endsAtMillis = 121_000, totalMillis = 120_000)

    @Test fun countsDown() {
        assertEquals(120_000L, timer.remainingMillis(1_000))
        assertEquals(75_000L, timer.remainingMillis(46_000))
        assertEquals(0L, timer.remainingMillis(500_000))
    }

    @Test fun heldSecondsWhenStoppedEarly() {
        assertEquals(45, timer.heldSeconds(46_900))
        assertEquals(1, timer.heldSeconds(1_200))
        assertEquals(120, timer.heldSeconds(500_000))
    }
}
