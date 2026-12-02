package com.example.fitnesstracker.domain.body

import com.example.fitnesstracker.data.local.BodyMeasurement
import com.example.fitnesstracker.domain.calories.Sex
import kotlin.math.log10

/** Ein Körpermaß mit Name, Messanleitung und Zugriff auf den Wert eines Tages. */
enum class BodyMetric(
    val key: String,
    val nameDe: String,
    val nameEn: String,
    val hintDe: String,
    val hintEn: String
) {
    WAIST("waist", "Bauch", "Waist", "Auf Höhe des Bauchnabels. Der wichtigste Wert.", "At belly button height. The most important value."),
    NECK("neck", "Hals", "Neck", "Direkt unter dem Kehlkopf. Mit dem Bauch für den Körperfettanteil.", "Just below the larynx. With the waist for body fat."),
    CHEST("chest", "Brust", "Chest", "Auf Höhe der Brustwarzen.", "At nipple height."),
    ARM("arm", "Oberarm", "Upper arm", "Dickste Stelle, angespannt, immer derselbe Arm.", "Thickest point, flexed, always the same arm."),
    THIGH("thigh", "Oberschenkel", "Thigh", "Dickste Stelle, immer dasselbe Bein.", "Thickest point, always the same leg."),
    HIP("hip", "Hüfte / Po", "Hips / glutes", "An der breitesten Stelle.", "At the widest point.");

    fun valueOf(m: BodyMeasurement?): Double? = when (this) {
        WAIST -> m?.waistCm
        NECK -> m?.neckCm
        CHEST -> m?.chestCm
        ARM -> m?.armCm
        THIGH -> m?.thighCm
        HIP -> m?.hipCm
    }

    /** Kopie mit neuem Wert (null = löschen). */
    fun withValue(m: BodyMeasurement, value: Double?): BodyMeasurement = when (this) {
        WAIST -> m.copy(waistCm = value)
        NECK -> m.copy(neckCm = value)
        CHEST -> m.copy(chestCm = value)
        ARM -> m.copy(armCm = value)
        THIGH -> m.copy(thighCm = value)
        HIP -> m.copy(hipCm = value)
    }

    companion object {
        fun byKey(key: String): BodyMetric? = entries.firstOrNull { it.key == key }
    }
}

/** Ein Punkt im Verlauf eines Werts. */
data class MetricPoint(val dateEpochDay: Long, val value: Double)

object BodyMetrics {

    /** Alle Tage mit einem Wert für [metric], älteste zuerst. */
    fun history(metric: BodyMetric, all: List<BodyMeasurement>): List<MetricPoint> =
        all.mapNotNull { m -> metric.valueOf(m)?.let { MetricPoint(m.dateEpochDay, it) } }
            .sortedBy { it.dateEpochDay }

    /** Ist ein Maß plausibel (in cm)? */
    fun isValidCm(value: Double): Boolean = value in 10.0..250.0

    /**
     * Körperfett nach der US-Navy-Formel (in %). Männer: Bauch, Hals, Größe. Frauen zusätzlich Hüfte.
     * Null, wenn ein Wert fehlt oder die Rechnung keinen sinnvollen Wert ergibt.
     */
    fun bodyFatPercent(sex: Sex, heightCm: Int, waistCm: Double?, neckCm: Double?, hipCm: Double?): Double? {
        if (waistCm == null || neckCm == null || heightCm <= 0) return null
        val result = when (sex) {
            Sex.MALE -> {
                val diff = waistCm - neckCm
                if (diff <= 0) return null
                495.0 / (1.0324 - 0.19077 * log10(diff) + 0.15456 * log10(heightCm.toDouble())) - 450.0
            }
            Sex.FEMALE -> {
                if (hipCm == null) return null
                val sum = waistCm + hipCm - neckCm
                if (sum <= 0) return null
                495.0 / (1.29579 - 0.35004 * log10(sum) + 0.22100 * log10(heightCm.toDouble())) - 450.0
            }
        }
        return result.takeIf { it in 2.0..70.0 }
    }
}
