package com.example.fitnesstracker.domain.weight

import com.example.fitnesstracker.i18n.tr

enum class ChartRange(private val de: String, private val en: String, val days: Int?) {
    WEEK("7 Tage", "7 days", 7),
    MONTH("30 Tage", "30 days", 30),
    QUARTER("90 Tage", "90 days", 90),
    YEAR("1 Jahr", "1 year", 365),
    ALL("Gesamt", "All", null);

    /** Text in der aktuellen Sprache. */
    val label: String get() = tr(de, en)
}

/**
 * Ausschnitt für ein verschiebbares Diagramm: [visible] liegt im Fenster [startDay]..[endDay],
 * [line] enthält zusätzlich je den nächsten Punkt davor und danach, damit die Linie bis zum Rand läuft.
 */
data class WeightChartSlice(
    val visible: List<WeightMeasurement>,
    val line: List<WeightMeasurement>,
    val startDay: Long,
    val endDay: Long
)

/** Durchschnitt aller Messungen einer Kalenderwoche. [startDay] ist der Montag. */
data class WeekAverage(val startDay: Long, val weightKg: Double)

object WeightChartData {

    /** Ab dieser Anzahl Messungen im Zeitraum wird ein Diagramm gezeichnet. */
    const val MIN_POINTS = 2

    /** Echte Messungen im gewählten Zeitraum, chronologisch aufsteigend. Nichts wird erfunden. */
    fun pointsFor(
        measurements: List<WeightMeasurement>,
        range: ChartRange,
        today: Long
    ): List<WeightMeasurement> {
        val sorted = measurements.sortedBy { it.dateEpochDay }
        val days = range.days ?: return sorted
        return sorted.filter { it.dateEpochDay in (today - days)..today }
    }

    fun hasEnoughPoints(points: List<WeightMeasurement>): Boolean =
        points.size >= MIN_POINTS

    /**
     * Ende des Fensters beim Öffnen: heute. Liegt im Zeitraum bis heute keine Messung, endet es
     * am letzten Eintrag, damit die Ansicht nie leer ist, solange es Messungen gibt.
     */
    fun defaultEnd(measurements: List<WeightMeasurement>, range: ChartRange, today: Long): Long {
        val last = measurements.maxOfOrNull { it.dateEpochDay } ?: return today
        val days = range.days ?: return today
        return if (last < today - days) last else today
    }

    /**
     * Fenster des Zeitraums mit dem Ende [endDay] (statt heute). Bei „Gesamt“ reicht es vom ersten
     * bis zum letzten Eintrag. Ohne Messungen null.
     */
    fun sliceFor(measurements: List<WeightMeasurement>, range: ChartRange, endDay: Long): WeightChartSlice? {
        val sorted = measurements.sortedBy { it.dateEpochDay }
        if (sorted.isEmpty()) return null

        val days = range.days ?: return WeightChartSlice(
            sorted, sorted, sorted.first().dateEpochDay, sorted.last().dateEpochDay
        )
        val start = endDay - days
        val visible = sorted.filter { it.dateEpochDay in start..endDay }
        val before = sorted.lastOrNull { it.dateEpochDay < start }
        val after = sorted.firstOrNull { it.dateEpochDay > endDay }
        return WeightChartSlice(
            visible, listOfNotNull(before) + visible + listOfNotNull(after), start, endDay
        )
    }

    /** Montag der Woche, in der [epochDay] liegt (Tag 0 = Donnerstag, 1.1.1970). */
    fun weekStart(epochDay: Long): Long = epochDay - Math.floorMod(epochDay + 3, 7L)

    /** Durchschnitt pro Kalenderwoche (Mo–So), chronologisch. Wochen ohne Messung fehlen. */
    fun weeklyAverages(measurements: List<WeightMeasurement>): List<WeekAverage> =
        measurements
            .groupBy { weekStart(it.dateEpochDay) }
            .toSortedMap()
            .map { (monday, list) -> WeekAverage(monday, list.sumOf { it.weightKg } / list.size) }
}
