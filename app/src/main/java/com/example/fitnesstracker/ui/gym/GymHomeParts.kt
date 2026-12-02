package com.example.fitnesstracker.ui.gym

import com.example.fitnesstracker.ui.components.ForgeAlertDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitnesstracker.domain.weight.WeightFormat
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.components.Eyebrow
import com.example.fitnesstracker.ui.theme.ForgeColors

/** Kleiner umrandeter Pill-Knopf für Nebenaktionen. */
@Composable
internal fun PillAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = ForgeColors.Background,
        border = BorderStroke(1.dp, ForgeColors.Outline),
        modifier = Modifier.height(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) ForgeColors.Accent else ForgeColors.SecondaryText
            )
        }
    }
}

/** Große Karte „Als Nächstes“ mit den ersten Übungen und dem Start-Knopf. */
@Composable
internal fun NextTrainingHero(next: NextTraining, canStart: Boolean, onStart: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ForgeColors.Card,
        border = BorderStroke(1.dp, ForgeColors.Outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(tr("Als Nächstes", "Up next"), Modifier.weight(1f))
                Text(tr("Tag ${next.dayNumber} von ${next.dayCount}", "Day ${next.dayNumber} of ${next.dayCount}"), fontSize = 12.sp, color = ForgeColors.SecondaryText)
            }
            Text(next.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ForgeColors.Accent)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                next.exercises.take(3).forEach { (name, plan) ->
                    Row {
                        Text(name, fontSize = 14.sp, color = ForgeColors.Accent, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(plan, fontSize = 14.sp, color = ForgeColors.SecondaryText)
                    }
                }
                if (next.exercises.size > 3) {
                    Text(tr("+ ${next.exercises.size - 3} weitere", "+ ${next.exercises.size - 3} more"), fontSize = 13.sp, color = ForgeColors.SecondaryText)
                }
            }
            Surface(
                onClick = onStart,
                enabled = canStart,
                shape = RoundedCornerShape(25.dp),
                color = if (canStart) ForgeColors.Accent else ForgeColors.CardElevated,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = if (canStart) ForgeColors.Background else ForgeColors.SecondaryText, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        if (canStart) tr("Training starten", "Start workout") else tr("Training läuft bereits", "Workout already running"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (canStart) ForgeColors.Background else ForgeColors.SecondaryText
                    )
                }
            }
        }
    }
}

/** Tage des aktiven Plans als Liste: erledigt (Haken + Datum), als nächstes (hervorgehoben), offen. */
@Composable
internal fun PlanDayList(days: List<PlanDay>, onOpen: (Long) -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ForgeColors.Card,
        border = BorderStroke(1.dp, ForgeColors.Outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            days.forEachIndexed { index, day ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (day.isNext) ForgeColors.CardElevated else ForgeColors.Card)
                        .clickable { onOpen(day.routineId) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        day.isNext -> Box(Modifier.size(24.dp).border(2.dp, ForgeColors.Blue, CircleShape))
                        day.lastDoneEpochDay != null -> Box(
                            Modifier.size(24.dp).clip(CircleShape).background(ForgeColors.Success.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Check, contentDescription = null, tint = ForgeColors.Success, modifier = Modifier.size(15.dp)) }
                        else -> Box(Modifier.size(24.dp).border(2.dp, ForgeColors.OutlineStrong, CircleShape))
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(day.name, fontSize = 15.sp, fontWeight = if (day.isNext) FontWeight.SemiBold else FontWeight.Medium, color = ForgeColors.Accent)
                        Text(
                            text = when {
                                day.isNext -> tr("als nächstes", "up next")
                                day.lastDoneEpochDay != null -> tr("zuletzt ${WeightFormat.date(day.lastDoneEpochDay)}", "last ${WeightFormat.date(day.lastDoneEpochDay)}")
                                else -> tr("${day.exerciseCount} Übungen", "${day.exerciseCount} exercises")
                            },
                            fontSize = 12.sp,
                            color = if (day.isNext) ForgeColors.Blue else ForgeColors.SecondaryText
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ForgeColors.OutlineStrong)
                }
                if (index < days.lastIndex) HorizontalDivider(color = ForgeColors.Outline)
            }
        }
    }
}

/** Ein Tag im Detail: Übungen ansehen, starten, bearbeiten, verschieben oder archivieren. */
@Composable
internal fun DayDialog(
    name: String,
    exercises: List<Pair<String, String>>,
    canStart: Boolean,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onArchive: () -> Unit,
    onDismiss: () -> Unit
) {
    ForgeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgeColors.Card,
        title = { Text(name, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (exercises.isEmpty()) Text(tr("Keine Übungen", "No exercises"), color = ForgeColors.SecondaryText)
                exercises.forEach { (exercise, plan) ->
                    Row {
                        Text(exercise, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(plan, fontSize = 14.sp, color = ForgeColors.SecondaryText)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onMoveUp != null) TextButton(onClick = onMoveUp) { Text(tr("Nach oben", "Move up"), fontSize = 13.sp) }
                    if (onMoveDown != null) TextButton(onClick = onMoveDown) { Text(tr("Nach unten", "Move down"), fontSize = 13.sp) }
                    TextButton(onClick = onArchive) { Text(tr("Archivieren", "Archive"), fontSize = 13.sp, color = ForgeColors.SecondaryText) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onStart, enabled = canStart) { Text(tr("Starten", "Start"), fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onEdit) { Text(tr("Bearbeiten", "Edit")) }
        }
    )
}
