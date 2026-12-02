package com.example.fitnesstracker.ui.food

import com.example.fitnesstracker.ui.components.ProgressBar
import com.example.fitnesstracker.ui.components.ProgressRing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitnesstracker.domain.food.FoodCalculator
import com.example.fitnesstracker.domain.food.FoodFormat
import com.example.fitnesstracker.domain.food.FoodLogData
import com.example.fitnesstracker.domain.food.Macros
import com.example.fitnesstracker.domain.calories.CalorieNote
import com.example.fitnesstracker.domain.calories.CalorieTarget
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.calories.calorieNoteText
import com.example.fitnesstracker.ui.gym.EmptyHint
import com.example.fitnesstracker.ui.gym.GroupLabel
import com.example.fitnesstracker.ui.gym.StatBox
import com.example.fitnesstracker.ui.weight.ForgeCard
import com.example.fitnesstracker.ui.weight.SectionLabel

private fun macroText(actual: Double, goalGrams: Int?): String =
    if (goalGrams == null) FoodFormat.macro(actual)
    else "${FoodFormat.macro(actual).removeSuffix(" g")} / $goalGrams g"

/** Menge eines Eintrags: "2 × Scheibe · 60 g" bei Eingabe per Portion, sonst "60 g". */
internal fun amountText(entry: FoodLogData): String =
    entry.servingNote?.let { "$it \u00B7 ${FoodFormat.grams(entry.grams)}" } ?: FoodFormat.grams(entry.grams)

@Composable
private fun GoalBar(fraction: Float) {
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

/**
 * Tagesansicht: Tag wechseln, Summen (Kalorien und Makros) und die Eintraege des Tages.
 * [calorieGoal] ist das Tagesziel in kcal. Solange es null ist (kommt mit dem Kalorienziel),
 * wird kein Fortschrittsbalken gezeigt.
 */
@Composable
internal fun FoodDayTab(
    selectedDay: Long,
    today: Long,
    entries: List<FoodLogData>,
    totals: Macros,
    calorieGoal: Int?,
    calorieTarget: CalorieTarget?,
    hasProfile: Boolean,
    onOpenSettings: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenHistory: () -> Unit,
    onEntryClick: (entryId: Long) -> Unit
) {
    // ---------- Tag wechseln ----------
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onPrevious) { Text("\u2039", fontSize = 24.sp) }
        Text(
            text = FoodFormat.dayLabel(selectedDay, today),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenHistory)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
        TextButton(onClick = onNext, enabled = selectedDay < today) { Text("\u203A", fontSize = 24.sp) }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // ---------- Kalorien: Ring mit „übrig“, daneben gegessen und Ziel ----------
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val fraction = FoodCalculator.goalFraction(totals.kcal, calorieGoal)?.toFloat() ?: 0f
            ProgressRing(fraction = fraction, size = 132.dp, stroke = 10.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (calorieGoal != null) {
                        val left = calorieGoal - totals.kcal
                        Text(
                            text = FoodFormat.kcal(kotlin.math.abs(left)).removeSuffix(" kcal"),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(if (left >= 0) tr("kcal übrig", "kcal left") else tr("kcal drüber", "kcal over"), fontSize = 12.sp, color = muted)
                    } else {
                        Text(FoodFormat.kcal(totals.kcal).removeSuffix(" kcal"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("kcal", fontSize = 12.sp, color = muted)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text(tr("Gegessen", "Eaten"), fontSize = 12.sp, color = muted)
                    Text(FoodFormat.kcal(totals.kcal), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                if (calorieGoal != null) {
                    Column {
                        Text(tr("Ziel", "Goal"), fontSize = 12.sp, color = muted)
                        Text(FoodFormat.kcal(calorieGoal.toDouble()), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Erklärung zum Tagesziel (zum Beispiel „Cut · 500 kcal Defizit“) oder Weg zum Profil
    when {
        calorieTarget != null -> calorieNoteText(calorieTarget)?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = if (calorieTarget.note == CalorieNote.TOO_TIGHT) MaterialTheme.colorScheme.error else muted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        !hasProfile -> Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Noch kein Kalorienziel.", "No calorie goal yet."),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            TextButton(onClick = onOpenSettings) { Text(tr("Profil anlegen", "Create profile")) }
        }

        else -> Text(
            text = tr("Trage dein Gewicht im Gewicht-Tab ein, um dein Tagesziel zu berechnen.", "Log your weight in the Weight tab to calculate your daily target."),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // ---------- Makros als schmale Balken (Ist / Soll) ----------
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MacroBar("Protein", totals.protein, calorieTarget?.macros?.proteinG, Modifier.weight(1f))
        MacroBar(tr("Kohlenhydrate", "Carbs"), totals.carbs, calorieTarget?.macros?.carbsG, Modifier.weight(1f))
        MacroBar(tr("Fett", "Fat"), totals.fat, calorieTarget?.macros?.fatG, Modifier.weight(1f))
    }

    // ---------- Einträge in einer Karte ----------
    if (entries.isEmpty()) return

    GroupLabel(tr("Einträge", "Entries"))

    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            entries.forEachIndexed { index, entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEntryClick(entry.id) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = entry.name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${amountText(entry)} \u00B7 " +
                                    "P ${FoodFormat.macro(entry.macros.protein)} \u00B7 " +
                                    "${tr("K", "C")} ${FoodFormat.macro(entry.macros.carbs)} \u00B7 " +
                                    "F ${FoodFormat.macro(entry.macros.fat)}",
                            fontSize = 12.sp,
                            color = muted
                        )
                    }
                    Text(
                        text = FoodFormat.kcal(entry.macros.kcal).removeSuffix(" kcal"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
                if (index < entries.lastIndex) {
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

/** Makro mit schmalem Balken: Name, Balken, „Ist / Soll g“. */
@Composable
private fun MacroBar(label: String, actual: Double, goalGrams: Int?, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        ProgressBar(
            fraction = if (goalGrams != null && goalGrams > 0) (actual / goalGrams).toFloat() else 0f,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(macroText(actual, goalGrams), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
