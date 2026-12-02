package com.example.fitnesstracker.ui.phases

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitnesstracker.data.local.CaloriePreferences
import com.example.fitnesstracker.data.local.DatabaseProvider
import com.example.fitnesstracker.data.local.PhasePreferences
import com.example.fitnesstracker.domain.phases.PastPhase
import com.example.fitnesstracker.domain.phases.PhaseBlock
import com.example.fitnesstracker.domain.phases.PhaseCalendar
import com.example.fitnesstracker.domain.phases.PhaseForecast
import com.example.fitnesstracker.domain.phases.PhaseInstance
import com.example.fitnesstracker.domain.phases.PhasePlan
import com.example.fitnesstracker.domain.phases.PhaseProjector
import com.example.fitnesstracker.domain.phases.PhaseRateUnit
import com.example.fitnesstracker.domain.phases.PhaseType
import com.example.fitnesstracker.domain.weight.WeightFormat
import com.example.fitnesstracker.domain.weight.WeightMeasurement
import com.example.fitnesstracker.i18n.L10n
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.weight.ForgeCard
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

// ------------------------------------------------------------
// Texte und Farben
// ------------------------------------------------------------

fun phaseName(type: PhaseType): String = when (type) {
    PhaseType.CUT -> "Cut"
    PhaseType.MAINTENANCE -> "Maintenance"
    PhaseType.BULK -> "Bulk"
}

/** Gedämpfte Farben passend zum dunklen Theme. */
fun phaseColor(type: PhaseType): Color = when (type) {
    PhaseType.CUT -> Color(0xFFE08A5B)
    PhaseType.MAINTENANCE -> Color(0xFF8FA3BF)
    PhaseType.BULK -> Color(0xFF6FBF8A)
}

fun monthName(month: Int, short: Boolean = false): String =
    Month.of(month).getDisplayName(if (short) TextStyle.SHORT else TextStyle.FULL, L10n.locale)

/** z. B. „Dez – Mai“ oder „Juni“. */
fun monthRange(block: PhaseBlock): String =
    if (block.startMonth == block.endMonth) monthName(block.startMonth)
    else "${monthName(block.startMonth, short = true)} – ${monthName(block.endMonth, short = true)}"

/** Tempo, z. B. „0,5 % pro Woche“ oder „500 kcal pro Tag“; leer bei Maintenance. */
fun rateText(block: PhaseBlock): String = when {
    block.type == PhaseType.MAINTENANCE -> tr("Erhaltungsbedarf", "Maintenance calories")
    block.unit == PhaseRateUnit.PERCENT_PER_WEEK ->
        tr("${String.format(L10n.locale, "%.2f", block.percentPerWeek).trimEnd('0').trimEnd(',', '.')} % pro Woche",
            "${String.format(L10n.locale, "%.2f", block.percentPerWeek).trimEnd('0').trimEnd(',', '.')} % per week")
    else -> tr("${block.kcalPerDay} kcal pro Tag", "${block.kcalPerDay} kcal per day")
}

fun phaseDate(epochDay: Long): String = WeightFormat.date(epochDay)

// ------------------------------------------------------------
// Daten
// ------------------------------------------------------------

/** Alles, was die Anzeigen über die Phasen wissen müssen. */
data class PhaseOverview(
    val plan: PhasePlan = PhasePlan(),
    val today: Long = LocalDate.now().toEpochDay(),
    val currentKg: Double? = null,
    /** Laufende Phase (oder null, falls heute keine läuft). */
    val active: PhaseForecast? = null,
    /** Laufende und kommende Phasen der nächsten 12 Monate. */
    val upcoming: List<PhaseForecast> = emptyList(),
    /** Abgeschlossene Phasen des letzten Jahres, neueste zuerst. */
    val past: List<PastPhase> = emptyList(),
    val measurements: List<WeightMeasurement> = emptyList(),
    val maxDeficitKcal: Int? = null
) {
    val isOn: Boolean get() = plan.enabled && plan.blocks.isNotEmpty()

    /** Nächste Phase nach heute (nicht die laufende). */
    val next: PhaseForecast? get() = upcoming.firstOrNull { !it.isCurrent }

    /** Phasen, die den Zeitraum berühren (für die Streifen im Diagramm). */
    fun instancesBetween(from: Long, to: Long): List<PhaseInstance> =
        if (isOn) PhaseCalendar.instancesBetween(plan, from, to) else emptyList()
}

class PhaseViewModel(application: Application) : AndroidViewModel(application) {

    private val db = DatabaseProvider.getDatabase(application)

    val overview: StateFlow<PhaseOverview> = combine(
        PhasePreferences.planFlow(application),
        db.weightEntryDao().getAllEntries(),
        CaloriePreferences.settingsFlow(application)
    ) { plan, entries, settings ->
        val today = LocalDate.now().toEpochDay()
        val measurements = entries.map { WeightMeasurement(it.dateEpochDay, it.weightKg, it.id) }
        val currentKg = entries.filter { it.dateEpochDay <= today }.maxByOrNull { it.dateEpochDay }?.weightKg
        val maxDeficit = settings.maxDeficitKcal
        val upcoming = if (currentKg != null) PhaseProjector.upcoming(plan, today, currentKg, maxDeficitKcal = maxDeficit) else emptyList()
        PhaseOverview(
            plan = plan,
            today = today,
            currentKg = currentKg,
            active = if (plan.enabled) upcoming.firstOrNull { it.isCurrent } else null,
            upcoming = upcoming,
            past = PhaseProjector.past(plan, today, measurements, maxDeficitKcal = maxDeficit),
            measurements = measurements,
            maxDeficitKcal = maxDeficit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PhaseOverview())

    fun savePlan(plan: PhasePlan) = PhasePreferences.setPlan(getApplication(), plan)
}

// ------------------------------------------------------------
// Karte „Aktuelle Phase“ (Startseite und Gewicht-Tab)
// ------------------------------------------------------------

@Composable
fun PhaseDot(type: PhaseType, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(phaseColor(type))
    )
}

/**
 * Aktuelle Phase mit Woche, Restzeit und erwartetem Endgewicht, darunter die nächste Phase.
 * Läuft gerade keine Phase, steht dort die nächste.
 */
@Composable
fun PhaseStatusCard(overview: PhaseOverview, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ForgeCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(18.dp)) {
            val active = overview.active
            if (active != null) {
                val inst = active.instance
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PhaseDot(inst.block.type)
                    Text(
                        text = phaseName(inst.block.type),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = phaseColor(inst.block.type),
                        modifier = Modifier.padding(start = 10.dp)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(rateText(inst.block), style = MaterialTheme.typography.bodySmall, color = muted)
                }
                Spacer(modifier = Modifier.height(6.dp))
                val left = inst.daysLeft(overview.today)
                Text(
                    text = tr(
                        "Woche ${inst.weekOf(overview.today)} von ${inst.weeks} · noch $left ${if (left == 1L) "Tag" else "Tage"}",
                        "Week ${inst.weekOf(overview.today)} of ${inst.weeks} · $left ${if (left == 1L) "day" else "days"} left"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = tr(
                        "Ende ${phaseDate(inst.endDay)} · voraussichtlich ${WeightFormat.weight(active.endKg)}",
                        "Ends ${phaseDate(inst.endDay)} · expected ${WeightFormat.weight(active.endKg)}"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            } else {
                Text(tr("Gerade keine Phase", "No phase right now"), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (overview.currentKg == null) tr("Trag ein Gewicht ein, damit die Phasen berechnet werden.", "Log a weight so phases can be calculated.")
                    else tr("Es gelten deine normalen Kalorien-Einstellungen.", "Your normal calorie settings apply."),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }

            overview.next?.let { next ->
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PhaseDot(next.instance.block.type, Modifier.size(8.dp))
                    Text(
                        text = tr(
                            "Danach: ${phaseName(next.instance.block.type)} ab ${phaseDate(next.instance.startDay)}",
                            "Next: ${phaseName(next.instance.block.type)} from ${phaseDate(next.instance.startDay)}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Kompakte Phase für die Übersicht: Name, Tempo, Woche x / y, Fortschrittsbalken,
 * Resttage und erwartetes Endgewicht.
 */
@Composable
fun PhaseCompactCard(overview: PhaseOverview, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ForgeCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val active = overview.active
            if (active == null) {
                Text(tr("Gerade keine Phase", "No phase right now"), style = MaterialTheme.typography.titleMedium)
                overview.next?.let { next ->
                    Text(
                        tr("${phaseName(next.instance.block.type)} ab ${phaseDate(next.instance.startDay)}", "${phaseName(next.instance.block.type)} from ${phaseDate(next.instance.startDay)}"),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
                return@Column
            }
            val inst = active.instance
            val type = inst.block.type
            Row(verticalAlignment = Alignment.CenterVertically) {
                PhaseDot(type, Modifier.size(8.dp))
                Text(phaseName(type), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                Text(shortRate(inst.block), style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(start = 8.dp))
                Spacer(modifier = Modifier.weight(1f))
                Text("${tr("Woche", "Week")} ${inst.weekOf(overview.today)} / ${inst.weeks}", style = MaterialTheme.typography.bodySmall, color = muted)
            }
            val elapsed = (overview.today - inst.startDay + 1).toFloat() / (inst.endDay - inst.startDay + 1)
            com.example.fitnesstracker.ui.components.ProgressBar(fraction = elapsed, color = phaseColor(type))
            Row {
                val left = inst.daysLeft(overview.today)
                Text(tr("noch $left ${if (left == 1L) "Tag" else "Tage"}", "$left ${if (left == 1L) "day" else "days"} left"), style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    tr("Ende ${shortDate(inst.endDay)} · ≈ ${WeightFormat.weight(active.endKg)}", "Ends ${shortDate(inst.endDay)} · ≈ ${WeightFormat.weight(active.endKg)}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
        }
    }
}

/** z. B. „+250 kcal/Tag“, „−0,5 %/Woche“ oder leer bei Maintenance. */
fun shortRate(block: PhaseBlock): String {
    if (block.type == PhaseType.MAINTENANCE) return ""
    val sign = if (block.type == PhaseType.CUT) "−" else "+"
    return if (block.unit == PhaseRateUnit.KCAL_PER_DAY) tr("$sign${block.kcalPerDay} kcal/Tag", "$sign${block.kcalPerDay} kcal/day")
    else tr("$sign${String.format(L10n.locale, "%.2f", block.percentPerWeek).trimEnd('0').trimEnd(',', '.')} %/Woche", "$sign${String.format(L10n.locale, "%.2f", block.percentPerWeek).trimEnd('0').trimEnd(',', '.')} %/week")
}

private fun shortDate(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(java.time.format.DateTimeFormatter.ofPattern(tr("dd.MM.", "dd/MM"), L10n.locale))

/** Liste kommender Phasen mit erwartetem Endgewicht und abgeschlossener Phasen mit Plan gegen Ist. */
@Composable
fun PhaseTimeline(overview: PhaseOverview, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ForgeCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (overview.currentKg == null) {
                Text(tr("Noch kein Gewicht eingetragen.", "No weight logged yet."), color = muted)
            }
            if (overview.upcoming.isNotEmpty()) {
                Text(tr("Nächste 12 Monate", "Next 12 months"), style = MaterialTheme.typography.titleSmall)
                overview.upcoming.forEach { f ->
                    TimelineRow(
                        type = f.instance.block.type,
                        title = "${phaseName(f.instance.block.type)} · ${phaseDate(f.instance.startDay)} – ${phaseDate(f.instance.endDay)}",
                        detail = "${rateText(f.instance.block)} · ${f.instance.weeks} " + tr("Wochen", "weeks") +
                            (if (f.isCurrent) tr(" · läuft", " · running") else ""),
                        right = "${WeightFormat.weight(f.startKg)} → ${WeightFormat.weight(f.endKg)}"
                    )
                }
            }
            if (overview.past.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(tr("Abgeschlossen (Plan / Ist)", "Completed (plan / actual)"), style = MaterialTheme.typography.titleSmall)
                overview.past.forEach { p ->
                    TimelineRow(
                        type = p.instance.block.type,
                        title = "${phaseName(p.instance.block.type)} · ${phaseDate(p.instance.startDay)} – ${phaseDate(p.instance.endDay)}",
                        detail = tr("Start ${WeightFormat.weight(p.startKg)}", "Start ${WeightFormat.weight(p.startKg)}"),
                        right = "${WeightFormat.weight(p.plannedEndKg)} / ${WeightFormat.weight(p.actualEndKg)}"
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(type: PhaseType, title: String, detail: String, right: String) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        PhaseDot(type)
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = muted)
        }
        Text(right, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
    }
}
