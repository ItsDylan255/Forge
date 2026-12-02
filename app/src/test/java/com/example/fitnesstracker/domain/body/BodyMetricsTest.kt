package com.example.fitnesstracker.domain.body

import com.example.fitnesstracker.data.local.BodyMeasurement
import com.example.fitnesstracker.domain.calories.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyMetricsTest {

    @Test fun withValueAndValueOfRoundTrip() {
        var m = BodyMeasurement(dateEpochDay = 1)
        BodyMetric.entries.forEachIndexed { i, metric -> m = metric.withValue(m, 50.0 + i) }
        BodyMetric.entries.forEachIndexed { i, metric -> assertEquals(50.0 + i, metric.valueOf(m)!!, 1e-9) }
        assertNull(BodyMetric.WAIST.valueOf(BodyMetric.WAIST.withValue(m, null)))
    }

    @Test fun historySkipsDaysWithoutValue() {
        val all = listOf(
            BodyMeasurement(dateEpochDay = 3, waistCm = 90.0),
            BodyMeasurement(dateEpochDay = 1, waistCm = 92.0),
            BodyMeasurement(dateEpochDay = 2, neckCm = 40.0)
        )
        assertEquals(listOf(1L, 3L), BodyMetrics.history(BodyMetric.WAIST, all).map { it.dateEpochDay })
    }

    @Test fun byKey() {
        assertEquals(BodyMetric.THIGH, BodyMetric.byKey("thigh"))
        assertNull(BodyMetric.byKey("weight"))
    }

    @Test fun bodyFatMale() {
        // Bauch 90, Hals 40, Größe 180 -> etwa 18,4 %
        val bf = BodyMetrics.bodyFatPercent(Sex.MALE, 180, 90.0, 40.0, null)!!
        assertEquals(18.4, bf, 0.1)
    }

    @Test fun bodyFatFemaleNeedsHip() {
        assertNull(BodyMetrics.bodyFatPercent(Sex.FEMALE, 165, 75.0, 33.0, null))
        val bf = BodyMetrics.bodyFatPercent(Sex.FEMALE, 165, 75.0, 33.0, 100.0)!!
        assertTrue(bf in 20.0..40.0)
    }

    @Test fun bodyFatNeedsValidInput() {
        assertNull(BodyMetrics.bodyFatPercent(Sex.MALE, 180, null, 40.0, null))
        assertNull(BodyMetrics.bodyFatPercent(Sex.MALE, 180, 40.0, 45.0, null))
    }

    @Test fun validRange() {
        assertTrue(BodyMetrics.isValidCm(35.5))
        assertFalse(BodyMetrics.isValidCm(5.0))
        assertFalse(BodyMetrics.isValidCm(300.0))
    }
}
