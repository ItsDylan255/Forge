package com.example.fitnesstracker.ui.steps

import com.example.fitnesstracker.ui.components.ForgeAlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitnesstracker.domain.steps.StepBar
import com.example.fitnesstracker.domain.steps.StepCalculator
import com.example.fitnesstracker.domain.steps.StepChartData
import com.example.fitnesstracker.domain.steps.StepChartRange
import com.example.fitnesstracker.domain.steps.StepDay
import com.example.fitnesstracker.domain.steps.StepFormat
import com.example.fitnesstracker.domain.steps.StepGoalProgress
import com.example.fitnesstracker.domain.steps.StepSummary
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.weight.ForgeCard
import com.example.fitnesstracker.ui.weight.SectionLabel

// ------------------------------------------------------------
// Hinweis-Karte (kein Sensor / Berechtigung fehlt)
// ------------------------------------------------------------

@Composable
internal fun StepsNoticeCard(
    message: String,
    primaryLabel: String? = null,
    onPrimary: () -> Unit = {},
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {}
) {
    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )

            if (primaryLabel != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onPrimary, modifier = Modifier.fillMaxWidth()) {
                    Text(primaryLabel)
                }
            }

            if (secondaryLabel != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth()) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}

// ------------------------------------------------------------
// Heute: große Zahl + Fortschritt
// ------------------------------------------------------------

@Composable
private fun ProgressBar(fraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
internal fun TodayCard(
    progress: StepGoalProgress,
    onEditGoal: () -> Unit
) {
    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    SectionLabel(tr("Heute", "Today"))

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = StepFormat.steps(progress.steps),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 38.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = tr("von ${StepFormat.steps(progress.goal)}", "of ${StepFormat.steps(progress.goal)}"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = tr("Ziel ändern", "Change goal"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onEditGoal)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ProgressBar(progress.barFraction.toFloat())

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = StepFormat.percent(progress.percent),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (progress.reached) tr("Ziel erreicht", "Goal reached")
                    else tr("Noch ${StepFormat.steps(progress.remaining)}", "${StepFormat.steps(progress.remaining)} to go"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ------------------------------------------------------------
// Statistik: Woche / Monat
// ------------------------------------------------------------

@Composable
internal fun SummaryCard(week: StepSummary, month: StepSummary) {
    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(vertical = 12.dp)
                .height(IntrinsicSize.Min)
        ) {
            SummaryCell(
                label = tr("7 Tage", "7 days"),
                value = StepFormat.steps(week.totalSteps.toInt()),
                average = week.averagePerDay
            )
            SummaryDivider()
            SummaryCell(
                label = tr("30 Tage", "30 days"),
                value = StepFormat.steps(month.totalSteps.toInt()),
                average = month.averagePerDay
            )
        }
    }
}

@Composable
private fun RowScope.SummaryCell(label: String, value: String, average: Int?) {
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Ø " + (average?.let { StepFormat.steps(it) } ?: "—") + tr(" pro Tag", " per day"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SummaryDivider() {
    Box(
        modifier = Modifier
            .padding(vertical = 4.dp)
            .fillMaxHeight()
            .width(1.dp)
            .background(MaterialTheme.colorScheme.outline)
    )
}

// ------------------------------------------------------------
// Diagramm
// ------------------------------------------------------------

@Composable
internal fun StepChartSection(
    bars: List<StepBar>,
    goal: Int,
    range: StepChartRange,
    chartHeight: Dp,
    onRangeChange: (StepChartRange) -> Unit,
    onBarClick: (epochDay: Long) -> Unit,
    chartModifier: Modifier = Modifier
) {
    ForgeCard(
        modifier = chartModifier
            .fillMaxWidth()
            .height(chartHeight)
    ) {
        if (StepChartData.hasAnySteps(bars)) {
            StepChart(
                bars = bars,
                goal = goal,
                modifier = Modifier.fillMaxSize(),
                onBarClick = onBarClick
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tr("Noch keine Schrittdaten im gewählten Zeitraum.", "No step data in the selected range yet."),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StepChartRange.values().forEach { option ->
            val isSelected = option == range

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                        else Color.Transparent
                    )
                    .clickable { onRangeChange(option) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ------------------------------------------------------------
// Dialoge
// ------------------------------------------------------------

@Composable
internal fun StepDayDialog(
    day: StepDay,
    goal: Int,
    onDismiss: () -> Unit
) {
    val progress = StepCalculator.goalProgress(day.steps, goal)

    ForgeAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(StepFormat.date(day.dateEpochDay)) },
        text = {
            Column {
                Text(
                    text = StepFormat.steps(day.steps) + tr(" Schritte", " steps"),
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = tr("Tagesziel: ${StepFormat.steps(goal)} (${StepFormat.percent(progress.percent)})", "Daily goal: ${StepFormat.steps(goal)} (${StepFormat.percent(progress.percent)})"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = if (progress.reached) tr("Ziel erreicht", "Goal reached")
                    else tr("Es fehlten ${StepFormat.steps(progress.remaining)} Schritte", "${StepFormat.steps(progress.remaining)} steps short"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Schließen", "Close")) } }
    )
}

@Composable
internal fun StepGoalDialog(
    input: String,
    error: String?,
    onInputChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    ForgeAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Tagesziel", "Daily goal")) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Schritte pro Tag", "Steps per day")) },
                placeholder = { Text("z. B. 10000") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = { TextButton(onClick = onSave) { Text(tr("Speichern", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Abbrechen", "Cancel")) } }
    )
}
