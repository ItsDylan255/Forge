package com.example.fitnesstracker.ui.settings

import com.example.fitnesstracker.ui.components.ForgeAlertDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.fitnesstracker.data.local.PhasePreferences
import com.example.fitnesstracker.domain.phases.PhaseBlock
import com.example.fitnesstracker.domain.phases.PhaseCalendar
import com.example.fitnesstracker.domain.phases.PhasePlan
import com.example.fitnesstracker.domain.phases.PhaseRateUnit
import com.example.fitnesstracker.domain.phases.PhaseType
import com.example.fitnesstracker.i18n.L10n
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.gym.ConfirmDialog
import com.example.fitnesstracker.ui.phases.PhaseDot
import com.example.fitnesstracker.ui.phases.PhaseOverview
import com.example.fitnesstracker.ui.phases.PhaseTimeline
import com.example.fitnesstracker.ui.phases.monthName
import com.example.fitnesstracker.ui.phases.monthRange
import com.example.fitnesstracker.ui.phases.phaseName
import com.example.fitnesstracker.ui.phases.rateText
import com.example.fitnesstracker.ui.weight.ForgeCard

/**
 * Jahresplan mit Phasen: an/aus, Blöcke (Typ, Monate, Tempo) bearbeiten und darunter die
 * Hochrechnung der nächsten 12 Monate.
 */
@Composable
internal fun PhaseSettingsSection(overview: PhaseOverview, onSave: (PhasePlan) -> Unit) {
    val plan = overview.plan
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // -1 = neuer Block, sonst Index in plan.blocks
    var editIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var deleteIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("Phasen aktiv", "Phases on"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = tr(
                            "Dein Jahresplan gilt jedes Jahr gleich. Während einer Phase kommt dein Kalorienziel aus der Phase, Zielgewicht und Defizit-Einstellungen werden dann nicht verwendet. Jede Phase beginnt am ersten Montag ihres Startmonats.",
                            "Your yearly plan repeats every year. During a phase your calorie target comes from the phase; goal weight and deficit settings are not used. Each phase starts on the first Monday of its start month."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
                Switch(
                    checked = plan.enabled,
                    onCheckedChange = { onSave(plan.copy(enabled = it)) },
                    modifier = Modifier.padding(start = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val sorted = plan.blocks.withIndex().sortedBy { it.value.startMonth }
            if (sorted.isEmpty()) {
                Text(tr("Noch keine Phase angelegt.", "No phase yet."), style = MaterialTheme.typography.bodyMedium, color = muted)
            }
            sorted.forEach { (index, block) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PhaseDot(block.type)
                    Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                        Text("${phaseName(block.type)} · ${monthRange(block)}", style = MaterialTheme.typography.bodyMedium)
                        Text(rateText(block), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    TextButton(onClick = { editIndex = index }) { Text(tr("Ändern", "Edit")) }
                    TextButton(onClick = { deleteIndex = index }) {
                        Text("✕", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            val used = plan.blocks.flatMap { it.months }.toSet()
            val free = (1..12).filter { it !in used }
            if (plan.blocks.isNotEmpty() && free.isNotEmpty()) {
                Text(
                    text = tr("Ohne Phase: ", "No phase: ") + free.joinToString(", ") { monthName(it, short = true) },
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }

            if (free.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { editIndex = -1 }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("+ Phase hinzufügen", "+ Add phase"))
                }
            }
        }
    }

    if (plan.blocks.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        PhaseTimeline(overview)
    }

    editIndex?.let { index ->
        val others = plan.blocks.filterIndexed { i, _ -> i != index }
        val initial = plan.blocks.getOrNull(index) ?: run {
            // Neuer Block: erster freier Monat
            val used = plan.blocks.flatMap { it.months }.toSet()
            val month = (1..12).firstOrNull { it !in used } ?: 1
            PhaseBlock(PhaseType.CUT, month, month)
        }
        PhaseBlockDialog(
            initial = initial,
            others = others,
            onSave = { block ->
                val blocks = if (index < 0) plan.blocks + block
                else plan.blocks.mapIndexed { i, b -> if (i == index) block else b }
                // Die erste Phase schaltet den Plan direkt ein
                onSave(plan.copy(blocks = blocks, enabled = plan.enabled || plan.blocks.isEmpty()))
                editIndex = null
            },
            onDismiss = { editIndex = null }
        )
    }

    deleteIndex?.let { index ->
        val block = plan.blocks.getOrNull(index)
        if (block == null) {
            deleteIndex = null
        } else {
            ConfirmDialog(
                title = tr("Phase löschen?", "Delete phase?"),
                message = "${phaseName(block.type)} · ${monthRange(block)}",
                confirmLabel = tr("Löschen", "Delete"),
                onConfirm = {
                    onSave(plan.copy(blocks = plan.blocks.filterIndexed { i, _ -> i != index }))
                    deleteIndex = null
                },
                onDismiss = { deleteIndex = null }
            )
        }
    }
}

@Composable
private fun PhaseBlockDialog(
    initial: PhaseBlock,
    others: List<PhaseBlock>,
    onSave: (PhaseBlock) -> Unit,
    onDismiss: () -> Unit
) {
    var type by rememberSaveable { mutableStateOf(initial.type) }
    var start by rememberSaveable { mutableStateOf(initial.startMonth) }
    var end by rememberSaveable { mutableStateOf(initial.endMonth) }
    var unit by rememberSaveable { mutableStateOf(initial.unit) }
    var kcalText by rememberSaveable { mutableStateOf(initial.kcalPerDay.toString()) }
    var percentText by rememberSaveable { mutableStateOf(String.format(L10n.locale, "%.2f", initial.percentPerWeek).trimEnd('0').trimEnd(',', '.')) }

    val kcal = kcalText.trim().toIntOrNull()
    val percent = percentText.trim().replace(',', '.').toDoubleOrNull()
    val rateValid = type == PhaseType.MAINTENANCE || when (unit) {
        PhaseRateUnit.KCAL_PER_DAY -> kcal != null && kcal in PhasePreferences.MIN_KCAL..PhasePreferences.MAX_KCAL
        PhaseRateUnit.PERCENT_PER_WEEK -> percent != null && percent in PhasePreferences.MIN_PERCENT..PhasePreferences.MAX_PERCENT
    }

    val block = PhaseBlock(
        type = type,
        startMonth = start,
        endMonth = end,
        unit = unit,
        kcalPerDay = kcal?.takeIf { it in PhasePreferences.MIN_KCAL..PhasePreferences.MAX_KCAL } ?: initial.kcalPerDay,
        percentPerWeek = percent?.takeIf { it in PhasePreferences.MIN_PERCENT..PhasePreferences.MAX_PERCENT } ?: initial.percentPerWeek
    )
    val overlap = PhaseCalendar.overlappingMonths(others + block)
    val error = MaterialTheme.colorScheme.error
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    ForgeAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Phase", "Phase")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhaseType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(phaseName(t)) })
                    }
                }

                MonthStepper(tr("Von", "From"), start) { start = it }
                MonthStepper(tr("Bis", "To"), end) { end = it }
                Text(
                    text = tr("${block.months.size} ${if (block.months.size == 1) "Monat" else "Monate"}", "${block.months.size} ${if (block.months.size == 1) "month" else "months"}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )

                if (type != PhaseType.MAINTENANCE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = unit == PhaseRateUnit.PERCENT_PER_WEEK,
                            onClick = { unit = PhaseRateUnit.PERCENT_PER_WEEK },
                            label = { Text(tr("% pro Woche", "% per week")) }
                        )
                        FilterChip(
                            selected = unit == PhaseRateUnit.KCAL_PER_DAY,
                            onClick = { unit = PhaseRateUnit.KCAL_PER_DAY },
                            label = { Text(tr("kcal pro Tag", "kcal per day")) }
                        )
                    }
                    if (unit == PhaseRateUnit.PERCENT_PER_WEEK) {
                        OutlinedTextField(
                            value = percentText,
                            onValueChange = { percentText = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(4) },
                            label = { Text(tr("% des Gewichts pro Woche", "% of body weight per week")) },
                            singleLine = true,
                            isError = !rateValid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    } else {
                        OutlinedTextField(
                            value = kcalText,
                            onValueChange = { kcalText = it.filter { c -> c.isDigit() }.take(4) },
                            label = {
                                Text(if (type == PhaseType.CUT) tr("Defizit in kcal pro Tag", "Deficit in kcal per day")
                                else tr("Überschuss in kcal pro Tag", "Surplus in kcal per day"))
                            },
                            singleLine = true,
                            isError = !rateValid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    if (type == PhaseType.BULK) {
                        Text(tr("Der Überschuss ist auf 500 kcal pro Tag begrenzt.", "The surplus is capped at 500 kcal per day."), style = MaterialTheme.typography.bodySmall, color = muted)
                    } else {
                        Text(tr("Dein maximales Defizit gilt weiter als Grenze.", "Your maximum deficit still applies as a limit."), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                }

                if (overlap.isNotEmpty()) {
                    Text(
                        text = tr("Schon belegt: ", "Already used: ") + overlap.sorted().joinToString(", ") { monthName(it, short = true) },
                        style = MaterialTheme.typography.bodySmall,
                        color = error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(block) }, enabled = rateValid && overlap.isEmpty()) {
                Text(tr("Speichern", "Save"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Abbrechen", "Cancel")) } }
    )
}

/** Monat mit ‹ › auswählen (läuft im Kreis). */
@Composable
private fun MonthStepper(label: String, month: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(48.dp))
        TextButton(onClick = { onChange((month + 10) % 12 + 1) }) { Text("‹") }
        Text(monthName(month), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        TextButton(onClick = { onChange(month % 12 + 1) }) { Text("›") }
    }
}
