package com.example.fitnesstracker.ui.home

import com.example.fitnesstracker.ui.components.rememberTodayEpochDay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitnesstracker.MainActivity
import com.example.fitnesstracker.data.local.ActivePlanPreferences
import com.example.fitnesstracker.data.local.PhotoReminderPreferences
import com.example.fitnesstracker.domain.food.FoodCalculator
import com.example.fitnesstracker.domain.food.FoodFormat
import com.example.fitnesstracker.domain.food.toData
import com.example.fitnesstracker.domain.photos.PhotoDue
import com.example.fitnesstracker.domain.photos.PhotoReminderCalculator
import com.example.fitnesstracker.domain.steps.StepCalculator
import com.example.fitnesstracker.domain.steps.StepFormat
import com.example.fitnesstracker.domain.weight.GoalDirection
import com.example.fitnesstracker.domain.weight.WeightCalculator
import com.example.fitnesstracker.domain.weight.WeightFormat
import com.example.fitnesstracker.domain.weight.WeightGoalCalculator
import com.example.fitnesstracker.domain.weight.WeightMeasurement
import com.example.fitnesstracker.i18n.L10n
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.calories.CalorieViewModel
import com.example.fitnesstracker.ui.components.Eyebrow
import com.example.fitnesstracker.ui.components.ProgressRing
import com.example.fitnesstracker.ui.components.RoundIconButton
import com.example.fitnesstracker.ui.components.Sparkline
import com.example.fitnesstracker.ui.food.FoodViewModel
import com.example.fitnesstracker.ui.gym.GymNavigation
import com.example.fitnesstracker.ui.gym.GymViewModel
import com.example.fitnesstracker.ui.gym.NextTraining
import com.example.fitnesstracker.ui.gym.NextTrainingCalculator
import com.example.fitnesstracker.ui.phases.PhaseCompactCard
import com.example.fitnesstracker.ui.phases.PhaseViewModel
import com.example.fitnesstracker.ui.photos.OverdueBackground
import com.example.fitnesstracker.ui.photos.dueText
import com.example.fitnesstracker.ui.photos.photoDate
import com.example.fitnesstracker.ui.steps.StepsViewModel
import com.example.fitnesstracker.ui.theme.ForgeColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Muted = ForgeColors.SecondaryText

/**
 * Startseite: Phase, Kalorien und Schritte als Ringe, Gewicht mit Verlauf und das nächste Training.
 * Jede Karte öffnet den passenden Tab über [onNavigate] ("gym", "food", "steps", "weight").
 */
@Composable
fun HomeScreen(
    onNavigate: (route: String) -> Unit,
    onOpenSettings: () -> Unit,
    homeViewModel: HomeViewModel = viewModel(),
    calorieViewModel: CalorieViewModel = viewModel(),
    foodViewModel: FoodViewModel = viewModel(),
    stepsViewModel: StepsViewModel = viewModel(),
    phaseViewModel: PhaseViewModel = viewModel(),
    gymViewModel: GymViewModel = viewModel()
) {
    val phaseOverview by phaseViewModel.overview.collectAsStateWithLifecycle()
    val weightEntries by homeViewModel.weightEntries.collectAsStateWithLifecycle()
    val weightGoal by homeViewModel.weightGoal.collectAsStateWithLifecycle()
    val stepEntries by homeViewModel.stepEntries.collectAsStateWithLifecycle()
    val calorieTarget by calorieViewModel.target.collectAsStateWithLifecycle()
    val foodLog by foodViewModel.log.collectAsStateWithLifecycle()
    val stepGoal by stepsViewModel.stepGoal.collectAsStateWithLifecycle()
    val lastPhotoDay by homeViewModel.lastPhotoDay.collectAsStateWithLifecycle()

    val routines by gymViewModel.routines.collectAsStateWithLifecycle()
    val plans by gymViewModel.plans.collectAsStateWithLifecycle()
    val routineItems by gymViewModel.routineExercises.collectAsStateWithLifecycle()
    val exercises by gymViewModel.exercises.collectAsStateWithLifecycle()
    val sessions by gymViewModel.sessions.collectAsStateWithLifecycle()
    val activeSession by gymViewModel.activeSession.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val photoPrefs = remember { PhotoReminderPreferences(context) }
    val activePlanId by ActivePlanPreferences.flow(context).collectAsStateWithLifecycle()

    val today = rememberTodayEpochDay()

    // ---------- Schritte ----------
    val stepsToday = stepEntries.firstOrNull { it.dateEpochDay == today }?.steps ?: 0
    val stepProgress = StepCalculator.goalProgress(stepsToday, stepGoal)

    // ---------- Kalorien ----------
    val kcalGoal = calorieTarget?.targetKcal
    val kcalToday = FoodCalculator.dayTotals(foodLog.map { it.toData() }, today).kcal
    val kcalFraction = if (kcalGoal != null && kcalGoal > 0) (kcalToday / kcalGoal).toFloat() else 0f

    // ---------- Gewicht ----------
    val measurements = weightEntries.map { WeightMeasurement(it.dateEpochDay, it.weightKg, it.id) }
    val stats = WeightCalculator.statistics(measurements, today)
    val latest = weightEntries.lastOrNull()
    val weightDetail = when {
        latest == null -> tr("Noch kein Gewicht eingetragen", "No weight logged yet")
        stats.change7Days != null -> tr("${WeightFormat.delta(stats.change7Days!!.deltaKg)} in 7 Tagen", "${WeightFormat.delta(stats.change7Days!!.deltaKg)} in 7 days")
        weightGoal != null && !phaseOverview.isOn -> {
            val progress = WeightGoalCalculator.progress(weightGoal!!.targetWeightKg, latest.weightKg, weightGoal!!.startWeightKg)
            when (progress.direction) {
                GoalDirection.REACHED -> tr("Ziel erreicht", "Goal reached")
                else -> tr("Noch ${WeightFormat.weight(progress.remainingKg)} bis zum Ziel", "${WeightFormat.weight(progress.remainingKg)} to goal")
            }
        }
        else -> tr("Letzte Messung", "Latest measurement")
    }
    val sparkValues = weightEntries.takeLast(8).map { it.weightKg }

    // ---------- Training ----------
    val next = NextTrainingCalculator.compute(activePlanId, routines, plans, routineItems, exercises, sessions)

    val dateText = LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern(tr("EEEE, d. MMMM", "EEEE, MMMM d"), L10n.locale))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(dateText, fontSize = 13.sp, color = Muted)
                Text(tr("Übersicht", "Overview"), style = MaterialTheme.typography.headlineMedium, color = ForgeColors.Accent)
            }
            RoundIconButton(Icons.Outlined.Settings, tr("Einstellungen", "Settings"), onOpenSettings)
        }

        Spacer(modifier = Modifier.height(2.dp))

        if (phaseOverview.isOn) {
            PhaseCompactCard(overview = phaseOverview, onClick = { onNavigate("weight") })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RingCard(
                title = tr("Kalorien", "Calories"),
                fraction = kcalFraction,
                ringColor = ForgeColors.Blue,
                value = FoodFormat.kcal(kcalToday).removeSuffix(" kcal"),
                detail = if (kcalGoal != null) tr("von ${FoodFormat.kcal(kcalGoal.toDouble())}", "of ${FoodFormat.kcal(kcalGoal.toDouble())}")
                else tr("kein Ziel", "no goal"),
                onClick = { onNavigate("food") },
                modifier = Modifier.weight(1f)
            )
            RingCard(
                title = tr("Schritte", "Steps"),
                fraction = (stepProgress.percent / 100.0).toFloat(),
                ringColor = ForgeColors.Accent,
                value = StepFormat.steps(stepProgress.steps),
                detail = tr("von ${StepFormat.steps(stepProgress.goal)}", "of ${StepFormat.steps(stepProgress.goal)}"),
                onClick = { onNavigate("steps") },
                modifier = Modifier.weight(1f)
            )
        }

        HomeCard(onClick = { onNavigate("weight") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Gewicht", "Weight"), fontSize = 13.sp, color = Muted)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = latest?.let { String.format(L10n.locale, "%.1f", it.weightKg) } ?: "--",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForgeColors.Accent
                        )
                        Text("kg", fontSize = 14.sp, color = Muted, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Text(weightDetail, fontSize = 12.sp, color = Muted)
                }
                if (sparkValues.size >= 2) {
                    Sparkline(values = sparkValues, modifier = Modifier.width(120.dp).height(48.dp))
                }
            }
        }

        val running = activeSession
        if (running != null) {
            NextTrainingCard(
                label = tr("Training läuft", "Workout running"),
                title = running.routineName,
                detail = tr("Tippe, um weiterzumachen", "Tap to continue"),
                buttonText = tr("Weiter", "Resume"),
                onStart = { running.routineId?.let { GymNavigation.requestStart(it) }; onNavigate("gym") }
            )
        } else if (next != null) {
            NextTrainingCard(
                label = tr("Nächstes Training", "Next workout"),
                title = next.name,
                detail = tr("${next.exercises.size} Übungen · ", "${next.exercises.size} exercises · ") +
                    next.exercises.take(2).joinToString(", ") { it.first } + if (next.exercises.size > 2) " …" else "",
                buttonText = "Start",
                onStart = {
                    GymNavigation.requestStart(next.routineId)
                    onNavigate("gym")
                }
            )
        }

        // Nur sichtbar, wenn in den Einstellungen ein Rhythmus für Fortschrittsfotos gewählt ist
        PhotoReminderCalculator.status(photoPrefs.getSchedule(), lastPhotoDay, photoPrefs.getAnchorDay(), today)
            ?.let { due -> PhotoDueCard(due = due, onClick = { onNavigate(MainActivity.ROUTE_PHOTOS) }) }
    }
}

@Composable
private fun HomeCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = ForgeColors.Card,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) { content() }
    }
}

@Composable
private fun RingCard(
    title: String,
    fraction: Float,
    ringColor: androidx.compose.ui.graphics.Color,
    value: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    HomeCard(modifier = modifier, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, fontSize = 13.sp, color = Muted)
            ProgressRing(fraction = fraction, color = ringColor) {
                Text("${(fraction * 100).toInt().coerceAtLeast(0)} %", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.Accent)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ForgeColors.Accent, maxLines = 1)
                Text(detail, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun NextTrainingCard(label: String, title: String, detail: String, buttonText: String, onStart: () -> Unit) {
    HomeCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, fontSize = 13.sp, color = Muted)
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.Accent)
                Text(detail, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                onClick = onStart,
                shape = RoundedCornerShape(22.dp),
                color = ForgeColors.Accent,
                modifier = Modifier.height(44.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ForgeColors.Background, modifier = Modifier.size(18.dp))
                    Text(buttonText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.Background)
                }
            }
        }
    }
}

/** Nächstes Fortschrittsfoto; leicht rot, sobald der Termin verstrichen ist. */
@Composable
private fun PhotoDueCard(due: PhotoDue, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, if (due.isOverdue) ForgeColors.Danger.copy(alpha = 0.6f) else ForgeColors.Outline, shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (due.isOverdue) OverdueBackground else ForgeColors.Card
    ) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = null,
                tint = if (due.isOverdue) ForgeColors.Danger else Muted
            )
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    text = dueText(due),
                    color = if (due.isOverdue) ForgeColors.Danger else ForgeColors.Accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        due.isOverdue -> tr("Fällig seit ${photoDate(due.dueEpochDay)} · Tippe, um es jetzt zu machen.",
                            "Due since ${photoDate(due.dueEpochDay)} · Tap to take it now.")
                        due.isToday -> tr("Tippe, um es jetzt zu machen.", "Tap to take it now.")
                        else -> tr("Im Gym-Tab unter „Fotos“.", "In the Gym tab under “Photos”.")
                    },
                    color = Muted,
                    fontSize = 12.sp
                )
            }
        }
    }
}
