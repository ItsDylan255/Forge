package com.example.fitnesstracker.domain.phases

import com.example.fitnesstracker.domain.calories.CalorieCalculator
import com.example.fitnesstracker.domain.weight.WeightMeasurement
import java.time.LocalDate

/** Art einer Phase. */
enum class PhaseType { CUT, MAINTENANCE, BULK }

/** Einheit des Tempos: kcal pro Tag oder Prozent des Körpergewichts pro Woche. */
enum class PhaseRateUnit { KCAL_PER_DAY, PERCENT_PER_WEEK }

/**
 * Ein Block im Jahresplan, z. B. Cut von Dezember bis Mai. Darf über den Jahreswechsel gehen
 * ([endMonth] < [startMonth]). Monate 1..12. Bei Maintenance wird das Tempo ignoriert.
 */
data class PhaseBlock(
    val type: PhaseType,
    val startMonth: Int,
    val endMonth: Int,
    val unit: PhaseRateUnit = PhaseRateUnit.PERCENT_PER_WEEK,
    val kcalPerDay: Int = 500,
    val percentPerWeek: Double = 0.5
) {
    /** Alle Monate des Blocks in Reihenfolge (1..12). */
    val months: List<Int>
        get() {
            val count = Math.floorMod(endMonth - startMonth, 12) + 1
            return (0 until count).map { (startMonth - 1 + it) % 12 + 1 }
        }
}

/** Jahresplan: wiederholt sich jedes Jahr gleich. */
data class PhasePlan(
    val enabled: Boolean = false,
    val blocks: List<PhaseBlock> = emptyList()
)

/** Ein Block mit echten Daten: von Montag [startDay] bis Sonntag [endDay] (beide inklusive). */
data class PhaseInstance(val block: PhaseBlock, val startDay: Long, val endDay: Long) {
    val weeks: Int get() = ((endDay - startDay + 1) / 7).toInt()

    /** Laufende Woche (1-basiert) am Tag [day]. */
    fun weekOf(day: Long): Int = ((day - startDay) / 7 + 1).toInt()

    /** Verbleibende Tage inklusive [day]. */
    fun daysLeft(day: Long): Long = endDay - day + 1
}

object PhaseCalendar {

    /** Erster Montag des Monats. */
    fun firstMonday(year: Int, month: Int): Long {
        val first = LocalDate.of(year, month, 1)
        val offset = (8 - first.dayOfWeek.value) % 7
        return first.toEpochDay() + offset
    }

    /** Prüft, ob sich Blöcke überschneiden. Gibt die doppelt belegten Monate zurück (leer = ok). */
    fun overlappingMonths(blocks: List<PhaseBlock>): Set<Int> {
        val seen = mutableSetOf<Int>()
        val doubled = mutableSetOf<Int>()
        blocks.forEach { b -> b.months.forEach { if (!seen.add(it)) doubled += it } }
        return doubled
    }

    /**
     * Ein Block im Jahr [year] (Jahr des Startmonats): beginnt am ersten Montag des Startmonats und
     * endet am Sonntag vor dem ersten Montag des Monats nach dem Endmonat.
     */
    fun instance(block: PhaseBlock, year: Int): PhaseInstance {
        val endYear = if (block.endMonth >= block.startMonth) year else year + 1
        val nextMonthYear = if (block.endMonth == 12) endYear + 1 else endYear
        val nextMonth = block.endMonth % 12 + 1
        return PhaseInstance(
            block = block,
            startDay = firstMonday(year, block.startMonth),
            endDay = firstMonday(nextMonthYear, nextMonth) - 1
        )
    }

    /** Alle Phasen, die den Zeitraum [fromDay]..[toDay] berühren, chronologisch. */
    fun instancesBetween(plan: PhasePlan, fromDay: Long, toDay: Long): List<PhaseInstance> {
        val fromYear = LocalDate.ofEpochDay(fromDay).year
        val toYear = LocalDate.ofEpochDay(toDay).year
        return plan.blocks
            .flatMap { block -> (fromYear - 1..toYear).map { instance(block, it) } }
            .filter { it.endDay >= fromDay && it.startDay <= toDay }
            .sortedBy { it.startDay }
    }

    /** Phase am Tag [day]; null, wenn der Plan aus ist oder an dem Tag keine Phase läuft. */
    fun active(plan: PhasePlan, day: Long): PhaseInstance? {
        if (!plan.enabled) return null
        return instancesBetween(plan, day, day).firstOrNull()
    }
}

/** Erwarteter Verlauf einer kommenden oder laufenden Phase. */
data class PhaseForecast(
    val instance: PhaseInstance,
    val startKg: Double,
    val endKg: Double,
    val isCurrent: Boolean
)

/** Abgeschlossene Phase: Plan gegen Ist. */
data class PastPhase(
    val instance: PhaseInstance,
    val startKg: Double,
    val plannedEndKg: Double,
    val actualEndKg: Double
)

/** Geplanter Gewichtsverlauf einer Phase von [fromDay] bis [toDay] (für die Linie im Diagramm). */
data class PlanSegment(
    val instance: PhaseInstance,
    val fromDay: Long,
    val fromKg: Double,
    val toDay: Long,
    val toKg: Double
)

object PhaseProjector {

    /**
     * Gewicht nach [days] Tagen in einer Phase, Woche für Woche gerechnet
     * (bei % pro Woche bezieht sich der Wert immer auf das aktuelle Gewicht).
     * Cut wird durch [maxDeficitKcal] begrenzt (falls gesetzt), Bulk durch das maximale Plus.
     */
    fun endWeight(block: PhaseBlock, startKg: Double, days: Long, maxDeficitKcal: Int? = null): Double {
        if (block.type == PhaseType.MAINTENANCE || days <= 0) return startKg
        var kg = startKg
        var remaining = days
        while (remaining > 0) {
            val step = minOf(7L, remaining)
            kg += signedKcalPerDay(block, kg, maxDeficitKcal) * step / CalorieCalculator.KCAL_PER_KG
            remaining -= step
        }
        return kg
    }

    /** kcal pro Tag mit Vorzeichen (Cut negativ, Bulk positiv), mit Grenzen. */
    fun signedKcalPerDay(block: PhaseBlock, currentKg: Double, maxDeficitKcal: Int? = null): Double {
        val raw = when (block.unit) {
            PhaseRateUnit.KCAL_PER_DAY -> block.kcalPerDay.coerceAtLeast(0).toDouble()
            PhaseRateUnit.PERCENT_PER_WEEK ->
                CalorieCalculator.kcalForPercentPerWeek(currentKg, block.percentPerWeek.coerceAtLeast(0.0))
        }
        return when (block.type) {
            PhaseType.MAINTENANCE -> 0.0
            PhaseType.CUT -> -(maxDeficitKcal?.let { minOf(raw, it.toDouble()) } ?: raw)
            PhaseType.BULK -> minOf(raw, CalorieCalculator.MAX_SURPLUS_KCAL)
        }
    }

    /**
     * Laufende und kommende Phasen der nächsten [horizonDays] Tage. Die laufende Phase startet beim
     * heutigen Gewicht, jede weitere beim erwarteten Endgewicht der vorherigen.
     */
    fun upcoming(
        plan: PhasePlan,
        today: Long,
        currentKg: Double,
        horizonDays: Long = 365,
        maxDeficitKcal: Int? = null
    ): List<PhaseForecast> {
        var kg = currentKg
        return PhaseCalendar.instancesBetween(plan, today, today + horizonDays)
            .filter { it.endDay >= today }
            .map { inst ->
                val isCurrent = inst.startDay <= today
                val days = if (isCurrent) inst.daysLeft(today) else inst.endDay - inst.startDay + 1
                val start = kg
                kg = endWeight(inst.block, start, days, maxDeficitKcal)
                PhaseForecast(inst, start, kg, isCurrent)
            }
    }

    /**
     * Geplanter Verlauf einer Phase als Strecke: vom Gewicht zu Phasenbeginn (letzte Messung bis
     * zum Start, sonst die erste in der Phase) bis zum Tag [untilDay] (höchstens Phasenende).
     * Null, wenn es keine passende Messung gibt.
     */
    fun planSegment(
        inst: PhaseInstance,
        measurements: List<WeightMeasurement>,
        untilDay: Long,
        maxDeficitKcal: Int? = null
    ): PlanSegment? {
        val sorted = measurements.sortedBy { it.dateEpochDay }
        val start = sorted.lastOrNull { it.dateEpochDay <= inst.startDay }
            ?: sorted.firstOrNull { it.dateEpochDay in inst.startDay..inst.endDay }
            ?: return null
        val fromDay = maxOf(start.dateEpochDay, inst.startDay)
        val toDay = minOf(untilDay, inst.endDay + 1)
        if (toDay <= fromDay) return null
        return PlanSegment(
            inst, fromDay, start.weightKg, toDay,
            endWeight(inst.block, start.weightKg, toDay - fromDay, maxDeficitKcal)
        )
    }

    /**
     * Abgeschlossene Phasen der letzten [lookbackDays] Tage, neueste zuerst. Start = letzte Messung
     * bis zum Phasenbeginn (sonst die erste in der Phase), Ist = letzte Messung in der Phase.
     */
    fun past(
        plan: PhasePlan,
        today: Long,
        measurements: List<WeightMeasurement>,
        lookbackDays: Long = 365,
        maxDeficitKcal: Int? = null
    ): List<PastPhase> {
        val sorted = measurements.sortedBy { it.dateEpochDay }
        return PhaseCalendar.instancesBetween(plan, today - lookbackDays, today)
            .filter { it.endDay < today }
            .mapNotNull { inst ->
                val start = sorted.lastOrNull { it.dateEpochDay <= inst.startDay }
                    ?: sorted.firstOrNull { it.dateEpochDay in inst.startDay..inst.endDay }
                    ?: return@mapNotNull null
                val end = sorted.lastOrNull { it.dateEpochDay in inst.startDay..inst.endDay }
                    ?: return@mapNotNull null
                if (end.dateEpochDay <= start.dateEpochDay) return@mapNotNull null
                // Geplant bis zum Tag der letzten Messung, damit Plan und Ist denselben Tag vergleichen
                val days = end.dateEpochDay - maxOf(start.dateEpochDay, inst.startDay)
                val planned = endWeight(inst.block, start.weightKg, days, maxDeficitKcal)
                PastPhase(inst, start.weightKg, planned, end.weightKg)
            }
            .reversed()
    }
}
