package com.example.fitnesstracker.ui.photos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitnesstracker.domain.body.BodyMetric
import com.example.fitnesstracker.domain.body.BodyMetrics
import com.example.fitnesstracker.domain.body.MetricPoint
import com.example.fitnesstracker.domain.weight.WeightFormat
import com.example.fitnesstracker.domain.weight.WeightInputParser
import com.example.fitnesstracker.domain.weight.WeightParseResult
import com.example.fitnesstracker.i18n.L10n
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.components.BigNumberField
import com.example.fitnesstracker.ui.components.ForgeAlertDialog
import com.example.fitnesstracker.ui.components.smoothPath
import com.example.fitnesstracker.ui.gym.EmptyHint
import com.example.fitnesstracker.ui.gym.GroupLabel
import com.example.fitnesstracker.ui.gym.GymHeader
import com.example.fitnesstracker.ui.gym.GymPage
import com.example.fitnesstracker.ui.theme.ForgeColors
import com.example.fitnesstracker.ui.weight.ForgeCard

/** Schlüssel für das Gewicht im Verlauf (die Körpermaße nutzen [BodyMetric.key]). */
internal const val WEIGHT_KEY = "weight"

private fun cmText(value: Double): String = String.format(L10n.locale, "%.1f cm", value)

private fun deltaText(delta: Double, unit: String): String {
    val sign = if (delta > 0) "+" else if (delta < 0) "−" else "±"
    return sign + String.format(L10n.locale, "%.1f", kotlin.math.abs(delta)) + " " + unit
}

/**
 * Werte eines Tages: Gewicht (aus dem Gewichtseintrag des Tages, sonst hier eintragbar) und die
 * sechs Körpermaße. Antippen trägt ein oder ändert, das Diagramm-Symbol öffnet den Verlauf.
 */
@Composable
internal fun BodyStatsCard(viewModel: PhotoViewModel, day: Long, onOpenHistory: (String) -> Unit) {
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val weights by viewModel.weights.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    val today = measurements.firstOrNull { it.dateEpochDay == day }
    val weightToday = weights.firstOrNull { it.dateEpochDay == day }?.weightKg
    // Zum Vergleich: der letzte Wert vor diesem Tag
    fun previousOf(metric: BodyMetric): Double? =
        measurements.filter { it.dateEpochDay < day }.mapNotNull { metric.valueOf(it) }.lastOrNull()
    val previousWeight = weights.filter { it.dateEpochDay < day }.maxByOrNull { it.dateEpochDay }?.weightKg

    var editKey by rememberSaveable { mutableStateOf<String?>(null) }

    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            MetricRow(
                name = tr("Gewicht", "Weight"),
                hint = if (weightToday == null) tr("An diesem Tag noch nicht eingetragen.", "Not logged on this day yet.") else null,
                value = weightToday?.let { WeightFormat.weight(it) },
                delta = if (weightToday != null && previousWeight != null) deltaText(weightToday - previousWeight, "kg") else null,
                hasHistory = weights.size >= 2,
                onEdit = { editKey = WEIGHT_KEY },
                onHistory = { onOpenHistory(WEIGHT_KEY) }
            )
            BodyMetric.entries.forEach { metric ->
                HorizontalDivider(color = ForgeColors.Outline)
                val value = metric.valueOf(today)
                val previous = previousOf(metric)
                MetricRow(
                    name = tr(metric.nameDe, metric.nameEn),
                    hint = tr(metric.hintDe, metric.hintEn),
                    value = value?.let { cmText(it) },
                    delta = if (value != null && previous != null) deltaText(value - previous, "cm") else null,
                    hasHistory = BodyMetrics.history(metric, measurements).isNotEmpty(),
                    onEdit = { editKey = metric.key },
                    onHistory = { onOpenHistory(metric.key) }
                )
            }
            val p = profile
            val fat = p?.let { BodyMetrics.bodyFatPercent(it.sex, it.heightCm, today?.waistCm, today?.neckCm, today?.hipCm) }
            if (fat != null) {
                HorizontalDivider(color = ForgeColors.Outline)
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("Körperfett (geschätzt)", "Body fat (estimate)"), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(tr("Aus Bauch, Hals und Größe (US-Navy-Formel).", "From waist, neck and height (US Navy formula)."), fontSize = 12.sp, color = ForgeColors.SecondaryText)
                    }
                    Text(String.format(L10n.locale, "%.1f %%", fat), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    editKey?.let { key ->
        val metric = BodyMetric.byKey(key)
        val initial = if (metric == null) weightToday else metric.valueOf(today)
        ValueDialog(
            title = metric?.let { tr(it.nameDe, it.nameEn) } ?: tr("Gewicht", "Weight"),
            hint = metric?.let { tr(it.hintDe, it.hintEn) },
            unit = if (metric == null) "kg" else "cm",
            initial = initial,
            canRemove = metric != null && initial != null,
            onSave = { v ->
                if (metric == null) viewModel.saveWeightFor(day, v) else viewModel.saveMeasurement(day, metric, v)
                editKey = null
            },
            onRemove = {
                metric?.let { viewModel.saveMeasurement(day, it, null) }
                editKey = null
            },
            onDismiss = { editKey = null }
        )
    }
}

@Composable
private fun MetricRow(
    name: String,
    hint: String?,
    value: String?,
    delta: String?,
    hasHistory: Boolean,
    onEdit: () -> Unit,
    onHistory: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            hint?.let { Text(it, fontSize = 12.sp, color = ForgeColors.SecondaryText, lineHeight = 16.sp) }
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 12.dp)) {
            if (value != null) {
                Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                delta?.let { Text(it, fontSize = 12.sp, color = ForgeColors.SecondaryText) }
            } else {
                Text(tr("Eintragen", "Add"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.Blue)
            }
        }
        IconButton(onClick = onHistory, enabled = hasHistory) {
            Icon(
                Icons.AutoMirrored.Filled.ShowChart,
                contentDescription = tr("Verlauf von $name", "History of $name"),
                tint = if (hasHistory) ForgeColors.SecondaryText else ForgeColors.Outline
            )
        }
    }
}

/** Wert eintragen oder ändern: große Zahl, Einheit, optional entfernen. */
@Composable
private fun ValueDialog(
    title: String,
    hint: String?,
    unit: String,
    initial: Double?,
    canRemove: Boolean,
    onSave: (Double) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var input by rememberSaveable { mutableStateOf(initial?.let { String.format(L10n.locale, "%.1f", it) } ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    fun save() {
        if (unit == "kg") {
            when (val r = WeightInputParser.parse(input)) {
                is WeightParseResult.Invalid -> error = r.error.message
                is WeightParseResult.Valid -> onSave(r.weightKg)
            }
        } else {
            val v = input.trim().replace(',', '.').toDoubleOrNull()
            if (v == null || !BodyMetrics.isValidCm(v)) error = tr("Bitte einen Wert zwischen 10 und 250 cm eingeben.", "Please enter a value between 10 and 250 cm.")
            else onSave(v)
        }
    }

    ForgeAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                hint?.let { Text(it) }
                BigNumberField(value = input, onValueChange = { input = it; error = null }, unit = unit, isError = error != null)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                if (canRemove) {
                    TextButton(onClick = onRemove) { Text(tr("Wert löschen", "Remove value"), color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { save() }) { Text(tr("Speichern", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Abbrechen", "Cancel")) } }
    )
}

/** Verlauf eines Werts: aktueller Wert, Diagramm und alle Messungen mit Änderung. */
@Composable
internal fun MeasurementHistoryScreen(viewModel: PhotoViewModel, metricKey: String, onBack: () -> Unit) {
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val weights by viewModel.weights.collectAsStateWithLifecycle()

    val metric = BodyMetric.byKey(metricKey)
    val unit = if (metric == null) "kg" else "cm"
    val title = metric?.let { tr(it.nameDe, it.nameEn) } ?: tr("Gewicht", "Weight")
    val points: List<MetricPoint> = if (metric == null) {
        weights.sortedBy { it.dateEpochDay }.map { MetricPoint(it.dateEpochDay, it.weightKg) }
    } else {
        BodyMetrics.history(metric, measurements)
    }

    GymPage {
        GymHeader(title = title, onBack = onBack)
        Spacer(Modifier.height(16.dp))

        if (points.isEmpty()) {
            EmptyHint(tr("Noch keine Werte.", "No values yet."))
            return@GymPage
        }

        val last = points.last()
        val first = points.first()
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(String.format(L10n.locale, "%.1f", last.value), style = MaterialTheme.typography.headlineLarge)
            Text(unit, fontSize = 18.sp, color = ForgeColors.SecondaryText, modifier = Modifier.padding(bottom = 6.dp))
        }
        Text(
            text = photoDate(last.dateEpochDay) +
                if (points.size >= 2) tr(" · seit Beginn ", " · since start ") + deltaText(last.value - first.value, unit) else "",
            fontSize = 13.sp,
            color = ForgeColors.SecondaryText
        )

        if (points.size >= 2) {
            Spacer(Modifier.height(16.dp))
            ForgeCard(modifier = Modifier.fillMaxWidth()) {
                MetricChart(points, Modifier.fillMaxWidth().height(200.dp).padding(16.dp))
            }
        }

        GroupLabel(tr("Messungen", "Measurements"))
        ForgeCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                val newestFirst = points.reversed()
                newestFirst.forEachIndexed { index, point ->
                    val older = newestFirst.getOrNull(index + 1)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(photoDate(point.dateEpochDay), fontSize = 14.sp, modifier = Modifier.weight(1f))
                        older?.let {
                            Text(deltaText(point.value - it.value, unit), fontSize = 13.sp, color = ForgeColors.SecondaryText, modifier = Modifier.padding(end = 14.dp))
                        }
                        Text(String.format(L10n.locale, "%.1f %s", point.value, unit), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (index < newestFirst.lastIndex) HorizontalDivider(color = ForgeColors.Outline)
                }
            }
        }
    }
}

/** Einfaches Liniendiagramm: weiche Linie, x zeitlich korrekt, kleinster und größter Wert beschriftet. */
@Composable
private fun MetricChart(points: List<MetricPoint>, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        val min = points.minOf { it.value }
        val max = points.maxOf { it.value }
        Text(String.format(L10n.locale, "%.1f", max), fontSize = 11.sp, color = ForgeColors.SecondaryText)
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 4.dp)) {
            val firstDay = points.first().dateEpochDay
            val span = (points.last().dateEpochDay - firstDay).coerceAtLeast(1L).toFloat()
            val range = (max - min).takeIf { it > 1e-9 } ?: 1.0
            val offsets = points.map {
                Offset(
                    size.width * ((it.dateEpochDay - firstDay) / span),
                    (size.height * ((max - it.value) / range)).toFloat()
                )
            }
            drawPath(smoothPath(offsets), ForgeColors.Blue, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            offsets.forEach { drawCircle(ForgeColors.Blue, 3.5.dp.toPx(), it) }
        }
        Row {
            Text(String.format(L10n.locale, "%.1f", min), fontSize = 11.sp, color = ForgeColors.SecondaryText, modifier = Modifier.weight(1f))
            Text("${photoDate(points.first().dateEpochDay)} – ${photoDate(points.last().dateEpochDay)}", fontSize = 11.sp, color = ForgeColors.SecondaryText)
        }
    }
}
