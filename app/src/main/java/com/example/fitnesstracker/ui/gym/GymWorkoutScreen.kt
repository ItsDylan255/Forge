package com.example.fitnesstracker.ui.gym

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitnesstracker.data.local.GymRoutineExercise
import com.example.fitnesstracker.data.local.GymSet
import com.example.fitnesstracker.domain.gym.ExerciseKind
import com.example.fitnesstracker.domain.gym.GymCalculator
import com.example.fitnesstracker.domain.gym.GymDefaults
import com.example.fitnesstracker.domain.gym.LastPerformance
import com.example.fitnesstracker.domain.gym.LoggedSet
import com.example.fitnesstracker.domain.gym.PlanItem
import com.example.fitnesstracker.domain.gym.ProgressionHint
import com.example.fitnesstracker.domain.gym.SetSide
import com.example.fitnesstracker.domain.gym.WorkoutFlow
import com.example.fitnesstracker.domain.gym.WorkoutSlot
import com.example.fitnesstracker.domain.gym.WorkoutSetData
import com.example.fitnesstracker.domain.gym.toData
import com.example.fitnesstracker.i18n.L10n
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.service.ExerciseCountdown
import com.example.fitnesstracker.service.RestTimer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.example.fitnesstracker.domain.gym.GymFormat
import com.example.fitnesstracker.domain.gym.GymInputParser
import com.example.fitnesstracker.domain.gym.GymParseResult
import com.example.fitnesstracker.ui.components.ForgeAlertDialog
import com.example.fitnesstracker.ui.weight.ForgeCard
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.example.fitnesstracker.ui.theme.ForgeColors

@Composable
fun WorkoutScreen(
    viewModel: GymViewModel,
    onFinished: (sessionId: Long) -> Unit,
    onExit: () -> Unit
) {
    val session by viewModel.activeSession.collectAsStateWithLifecycle()
    val sessionsLoaded by viewModel.sessionsLoaded.collectAsStateWithLifecycle()
    val dataLoaded by viewModel.workoutDataLoaded.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val routineExercises by viewModel.routineExercises.collectAsStateWithLifecycle()
    val allSets by viewModel.sets.collectAsStateWithLifecycle()
    val allSessions by viewModel.sessions.collectAsStateWithLifecycle()
    val restTimer by viewModel.restTimer.collectAsStateWithLifecycle()


    // Benachrichtigung mit Restzeit: ab Android 13 muss sie erlaubt werden (Abfrage nur wenn nötig)
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var finishing by remember { mutableStateOf(false) }
    var extraIdsCsv by rememberSaveable { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }
    var showFinish by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf(-1L) }
    val stateHolder = rememberSaveableStateHolder()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    // Laufende Uhr (Trainingsdauer und Pausen-Countdown)
    LaunchedEffect(Unit) {
        while (true) {
            delay(250)
            now = System.currentTimeMillis()
        }
    }

    // Die Pause beendet sich nach Ablauf selbst. Wird sie vorher übersprungen oder durch einen
    // neuen Satz ersetzt, ändert sich der Schlüssel und diese Wartezeit wird abgebrochen.
    LaunchedEffect(restTimer?.endsAtMillis) {
        val timer = restTimer ?: return@LaunchedEffect

        val wait = timer.endsAtMillis - System.currentTimeMillis()
        if (wait > 0) delay(wait)

        // Das Signal (Ton und Vibration) kommt vom Dienst, damit es auch bei gesperrtem Bildschirm
        // und nur einmal ertönt
        viewModel.skipRest()
    }

    val current = session
    if (current == null) {
        // Die Datenbank hat geantwortet und es läuft nichts: zurück zur Startseite
        if (sessionsLoaded && !finishing) {
            LaunchedEffect(Unit) { onExit() }
        }
        return
    }
    if (!dataLoaded) return

    val sessionSets = allSets.filter { it.sessionId == current.id }.sortedBy { it.id }
    val plan = routineExercises
        .filter { it.routineId == current.routineId }
        .sortedBy { it.position }

    val extraIds = extraIdsCsv.split(",").mapNotNull { it.toLongOrNull() }
    val nameById = exercises.associate { it.id to it.name }
    val kindById = exercises.associate { it.id to ExerciseKind.fromCode(it.kind) }

    // Seiten: Gruppen der Routine (ein Superset = eine Seite), danach Übungen ohne Plan einzeln
    val planItems = plan.map {
        PlanItem(it.exerciseId, it.plannedSets, it.restSeconds, it.unilateral, it.supersetWithNext)
    }
    val planIds = planItems.map { it.exerciseId }.toSet()
    val pages: List<List<Long>> =
        WorkoutFlow.groups(planItems).map { group -> group.map { it.exerciseId } } +
            (sessionSets.map { it.exerciseId } + extraIds)
                .distinct()
                .filter { it !in planIds }
                .map { listOf(it) }
    val allPageIds = pages.flatten().toSet()

    Box(modifier = Modifier.fillMaxSize()) {
        GymPage {
            GymHeader(
                title = current.routineName,
                onBack = onExit,
                trailing = {
                    Text(
                        text = GymFormat.timer(now - current.startedAt),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (pages.isEmpty()) {
                EmptyHint(tr("Füge eine Übung hinzu, um Sätze zu loggen.", "Add an exercise to log sets."))
            }

            // Eine Seite pro Übung oder Superset. Eingetragene Sätze liegen in der Datenbank
            // und bleiben beim Wechsel erhalten.
            val pageIndex = pages.indexOfFirst { selectedId in it }.let { if (it < 0) 0 else it }
            val page = pages.getOrNull(pageIndex)

            if (page != null) {
                // Fortschritt: ein Balken pro Übung (erledigt grün, aktuell blau); Antippen springt hin
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pages.forEachIndexed { index, ids ->
                        val pageSlots = WorkoutFlow.slots(planItems.filter { it.exerciseId in ids })
                        val pageDone = pageSlots.isNotEmpty() && WorkoutFlow.nextSlot(
                            pageSlots,
                            sessionSets.filter { it.exerciseId in ids }.map { LoggedSet(it.exerciseId, SetSide.fromCode(it.side)) }
                        ) == null
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                                .clickable { selectedId = ids.first() },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when {
                                            index == pageIndex -> ForgeColors.Blue
                                            pageDone -> ForgeColors.Success
                                            else -> ForgeColors.Outline
                                        }
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { selectedId = pages[pageIndex - 1].first() }, enabled = pageIndex > 0) {
                        Text("\u2039", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        text = tr("ÜBUNG ${pageIndex + 1} VON ${pages.size}", "EXERCISE ${pageIndex + 1} OF ${pages.size}"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { selectedId = pages[pageIndex + 1].first() }, enabled = pageIndex < pages.size - 1) {
                        Text("\u203A", style = MaterialTheme.typography.titleLarge)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Ablauf der Seite: Runde für Runde, einseitige Übungen erst rechts, dann links
                val groupItems = planItems.filter { it.exerciseId in page }
                val slots = WorkoutFlow.slots(groupItems)
                val activeSlot = WorkoutFlow.nextSlot(
                    slots,
                    sessionSets
                        .filter { it.exerciseId in page }
                        .map { LoggedSet(it.exerciseId, SetSide.fromCode(it.side)) }
                )

                if (page.size > 1) {
                    Text(
                        text = "Superset",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                }

                page.forEachIndexed { position, exerciseId ->
                    if (position > 0) Spacer(modifier = Modifier.height(12.dp))

                    // Eigener Zustand pro Übung, damit angefangene Eingaben beim Wechseln bleiben
                    stateHolder.SaveableStateProvider(exerciseId) {
                        val setsOfExercise = sessionSets.filter { it.exerciseId == exerciseId }
                        val name = nameById[exerciseId]
                            ?: setsOfExercise.lastOrNull()?.exerciseName
                            ?: tr("Übung", "Exercise")
                        val planned = plan.firstOrNull { it.exerciseId == exerciseId }
                        val kind = kindById[exerciseId] ?: ExerciseKind.REPS

                        val sessionData = allSessions.map { it.toData() }
                        val setData = allSets.map { it.toData() }
                        val recent = GymCalculator.recentPerformances(
                            exerciseId, current.id, sessionData, setData,
                            routineId = current.routineId,
                            targets = routineExercises
                                .filter { it.exerciseId == exerciseId }
                                .associate { it.routineId to it.repsMin..it.repsMax }
                        )
                        val last = recent.firstOrNull()
                        // Startwerte: aus diesem Training, sonst aus dem letzten mit demselben Ziel
                        val lastSet = setsOfExercise.lastOrNull()?.toData() ?: last?.sets?.lastOrNull()
                        val hint = if (planned != null && last != null) {
                            // Einseitige Übungen haben pro Satz zwei Einträge (rechts und links)
                            val setsPerRound = if (planned.unilateral) 2 else 1
                            GymCalculator.progressionHint(
                                planned.plannedSets * setsPerRound, planned.repsMin, planned.repsMax, last.sets
                            )
                        } else {
                            ProgressionHint.NONE
                        }

                        ExerciseBlock(
                            exerciseId = exerciseId,
                            name = name,
                            catalogId = exercises.firstOrNull { it.id == exerciseId }?.catalogId,
                            planned = planned,
                            kind = kind,
                            sets = setsOfExercise,
                            slots = slots.filter { it.exerciseId == exerciseId },
                            activeSlot = activeSlot,
                            lastSet = lastSet,
                            recent = recent,
                            hint = hint,
                            restActive = restTimer != null,
                            onAddSet = { weightKg, reps, side, restSeconds ->
                                viewModel.addSet(current.id, exerciseId, name, weightKg, reps, side)
                                // Pause nur am Ende einer Runde (0 = direkt weiter, z. B. im Superset)
                                viewModel.startRest(name, restSeconds)
                            },
                            onDeleteSet = { viewModel.deleteSet(it) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("+ Übung hinzufügen", "+ Add exercise"))
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(onClick = { showFinish = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Workout beenden", "Finish workout"))
            }

            Spacer(modifier = Modifier.height(4.dp))

            TextButton(onClick = { showDiscard = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Workout verwerfen", "Discard workout"), color = MaterialTheme.colorScheme.error)
            }

            // Platz, damit die Pausen-Leiste unten nichts verdeckt
            if (restTimer != null) {
                Spacer(modifier = Modifier.height(96.dp))
            }
        }

        restTimer?.let { timer ->
            RestTimerBar(
                timer = timer,
                now = now,
                onSkip = { viewModel.skipRest() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }

    if (showPicker) {
        ExercisePickerDialog(
            viewModel = viewModel,
            exercises = exercises,
            excludeIds = allPageIds,
            onPick = { id, _, _ ->
                selectedId = id
                extraIdsCsv = if (extraIdsCsv.isEmpty()) "$id" else "$extraIdsCsv,$id"
                showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }

    if (showFinish) {
        if (sessionSets.isEmpty()) {
            ConfirmDialog(
                title = tr("Noch keine Sätze", "No sets yet"),
                message = tr("Ohne geloggte Sätze lässt sich das Workout nicht speichern. Verwerfen?", "A workout without logged sets can't be saved. Discard it?"),
                confirmLabel = tr("Verwerfen", "Discard"),
                onConfirm = {
                    showFinish = false
                    finishing = true
                    viewModel.discardSession(current.id) { onExit() }
                },
                onDismiss = { showFinish = false }
            )
        } else {
            ConfirmDialog(
                title = tr("Workout beenden?", "Finish workout?"),
                message = tr("Die Dauer wird gespeichert und du siehst die Zusammenfassung.", "The duration is saved and you'll see the summary."),
                confirmLabel = tr("Beenden", "Finish"),
                destructive = false,
                onConfirm = {
                    showFinish = false
                    finishing = true
                    viewModel.finishSession(current.id) { onFinished(current.id) }
                },
                onDismiss = { showFinish = false }
            )
        }
    }

    if (showDiscard) {
        ConfirmDialog(
            title = tr("Workout verwerfen?", "Discard workout?"),
            message = tr("Alle Sätze dieses Workouts werden gelöscht.", "All sets of this workout will be deleted."),
            confirmLabel = tr("Verwerfen", "Discard"),
            onConfirm = {
                showDiscard = false
                finishing = true
                viewModel.discardSession(current.id) { onExit() }
            },
            onDismiss = { showDiscard = false }
        )
    }
}

/**
 * Feste Leiste am unteren Rand, solange eine Pause läuft: Restzeit groß, ein Balken
 * und ein Knopf zum sofortigen Beenden. Die Leiste verschwindet von selbst, wenn die Zeit um ist.
 */
@Composable
private fun RestTimerBar(
    timer: RestTimer,
    now: Long,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remaining = (timer.endsAtMillis - now).coerceAtLeast(0L)
    // Aufrunden, damit z. B. 1:30 als erstes angezeigt wird und nicht schon 1:29
    val shownMillis = (remaining + 999L) / 1000L * 1000L
    val fraction = if (timer.totalMillis > 0L) remaining.toFloat() / timer.totalMillis else 0f

    Surface(
        modifier = modifier.fillMaxWidth().height(60.dp),
        shape = RoundedCornerShape(30.dp),
        color = ForgeColors.Card,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Box {
            // Restzeit als Füllung von links
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .background(Color(0xFF1B2740))
            )
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Pause · ${timer.exerciseName}", "Rest · ${timer.exerciseName}"),
                        fontSize = 12.sp,
                        color = ForgeColors.SecondaryText,
                        maxLines = 1
                    )
                    Text(text = GymFormat.timer(shownMillis), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ForgeColors.Accent)
                }
                Surface(onClick = onSkip, shape = RoundedCornerShape(22.dp), color = ForgeColors.Outline, modifier = Modifier.height(44.dp)) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(tr("Weiter", "Skip"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.Accent)
                    }
                }
            }
        }
    }
}

private fun dateText(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern(tr("dd.MM.yyyy", "dd/MM/yyyy"), L10n.locale))

private fun sideLabel(side: SetSide): String = when (side) {
    SetSide.BOTH -> ""
    SetSide.RIGHT -> tr(" \u00B7 Rechts", " · Right")
    SetSide.LEFT -> tr(" \u00B7 Links", " · Left")
}

/** Die letzten Trainings mit dieser Übung, neuestes zuerst: pro Training Datum und alle Sätze. */
@Composable
private fun RecentPerformancesDialog(
    name: String,
    rangeText: String?,
    recent: List<LastPerformance>,
    onDismiss: () -> Unit
) {
    ForgeAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = tr("Letzte Trainings", "Recent workouts") + (rangeText?.let { " \u00B7 $it" } ?: ""),
                    style = MaterialTheme.typography.labelMedium
                )
                recent.forEach { performance ->
                    Column {
                        Text(text = dateText(performance.dateEpochDay), style = MaterialTheme.typography.labelMedium)
                        // Einseitige Übungen: eine Zeile pro Seite
                        performance.sets.groupBy { it.side }.forEach { (side, sets) ->
                            val prefix = when (side) {
                                SetSide.BOTH -> ""
                                SetSide.RIGHT -> tr("Rechts: ", "Right: ")
                                SetSide.LEFT -> tr("Links: ", "Left: ")
                            }
                            Text(
                                text = prefix + sets.joinToString(" \u00B7 ") { GymFormat.setText(it.kind, it.weightKg, it.reps) },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ForgeColors.Accent
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Schließen", "Close")) } }
    )
}

/** Eine Zeile der Satzliste. [done] = schon geloggt, [active] = hier wird gerade eingetragen. */
private data class SetRow(
    val label: String,
    val side: SetSide,
    val restSeconds: Int,
    val done: GymSet?,
    val active: Boolean
)

/**
 * Eine Übung mit allen Sätzen laut Ablauf. Nur der nächste offene Satz der ganzen Seite
 * ([activeSlot]) hat Eingabefelder, die übrigen sind gesperrt. Solange eine Pause läuft
 * ([restActive]), ist auch der offene Satz gesperrt.
 */
@Composable
private fun ExerciseBlock(
    exerciseId: Long,
    name: String,
    catalogId: String?,
    planned: GymRoutineExercise?,
    kind: ExerciseKind,
    sets: List<GymSet>,
    slots: List<WorkoutSlot>,
    activeSlot: WorkoutSlot?,
    lastSet: WorkoutSetData?,
    recent: List<LastPerformance>,
    hint: ProgressionHint,
    restActive: Boolean,
    onAddSet: (weightKg: Double, reps: Int, side: SetSide, restSeconds: Int) -> Unit,
    onDeleteSet: (Long) -> Unit
) {
    val last = recent.firstOrNull()
    var showRecent by remember { mutableStateOf(false) }
    var weightInput by rememberSaveable(exerciseId) {
        // Zusatzgewicht und Unterstützung sind optional: 0 bleibt leer
        mutableStateOf(
            lastSet?.takeIf { kind == ExerciseKind.REPS || it.weightKg != 0.0 }
                ?.let { GymFormat.number(it.weightKg) } ?: ""
        )
    }
    var repsInput by rememberSaveable(exerciseId) {
        mutableStateOf(lastSet?.reps?.toString() ?: planned?.repsMin?.toString() ?: "")
    }
    var error by rememberSaveable(exerciseId) { mutableStateOf<String?>(null) }
    var deleteSetId by remember { mutableStateOf<Long?>(null) }

    // Offener Satz (Nummer und Seite): Werte kommen aus demselben Satz des letzten Trainings
    val openSet: Pair<Int, SetSide>? = if (planned != null) {
        activeSlot?.takeIf { it.exerciseId == exerciseId }?.let { it.setNumber to it.side }
    } else {
        (sets.size + 1) to SetSide.BOTH
    }
    var prefilledFor by rememberSaveable(exerciseId) { mutableStateOf<String?>(null) }
    // Was zuletzt vorausgefüllt wurde. Weicht der gespeicherte Satz davon ab, gilt der neue Wert
    // auch für die folgenden Sätze (pro Seite und getrennt für Gewicht und Wiederholungen).
    var prefillWeight by rememberSaveable(exerciseId) { mutableStateOf<String?>(null) }
    var prefillReps by rememberSaveable(exerciseId) { mutableStateOf<String?>(null) }
    var weightOverrides by rememberSaveable(exerciseId) { mutableStateOf(mapOf<Int, String>()) }
    var repsOverrides by rememberSaveable(exerciseId) { mutableStateOf(mapOf<Int, String>()) }
    LaunchedEffect(openSet) {
        val (number, side) = openSet ?: return@LaunchedEffect
        val key = "$number-${side.code}"
        if (prefilledFor == key) return@LaunchedEffect
        prefilledFor = key
        val previous = last?.sets?.filter { it.side == side }?.getOrNull(number - 1)
        val weight = weightOverrides[side.code]
            ?: previous?.let { if (kind == ExerciseKind.REPS || it.weightKg != 0.0) GymFormat.number(it.weightKg) else "" }
        val reps = repsOverrides[side.code] ?: previous?.reps?.toString()
        if (weight != null) weightInput = weight
        if (reps != null) repsInput = reps
        prefillWeight = weight
        prefillReps = reps
        error = null
    }

    // Stoppuhr für Zeitübungen: 0 = aus, sonst Startzeit in Millisekunden
    var stopwatchStart by rememberSaveable(exerciseId) { mutableStateOf(0L) }
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    // Countdown für Zeitübungen: läuft unabhängig von diesem Bildschirm weiter
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val exerciseTimer by ExerciseCountdown.timer.collectAsStateWithLifecycle()
    val countdown = exerciseTimer?.takeIf { it.exerciseId == exerciseId }
    LaunchedEffect(stopwatchStart, countdown) {
        while (stopwatchStart != 0L || countdown != null) {
            tick = System.currentTimeMillis()
            delay(250)
        }
    }

    /** Vorzeitig beendet: die gehaltenen Sekunden landen im Eingabefeld. */
    fun stopCountdown() {
        val running = ExerciseCountdown.timer.value?.takeIf { it.exerciseId == exerciseId } ?: return
        repsInput = running.heldSeconds(System.currentTimeMillis()).toString()
        error = null
        ExerciseCountdown.stop()
    }

    fun addSet(side: SetSide, restSeconds: Int) {
        stopCountdown()
        val weightResult = if (kind == ExerciseKind.REPS) {
            GymInputParser.parseWeight(weightInput)
        } else {
            GymInputParser.parseOptionalWeight(weightInput)
        }
        val weight = when (weightResult) {
            is GymParseResult.Valid -> weightResult.value
            is GymParseResult.Invalid -> {
                error = weightResult.message
                return
            }
        }

        val repsResult = if (kind == ExerciseKind.TIME) {
            GymInputParser.parseSeconds(repsInput)
        } else {
            GymInputParser.parseReps(repsInput)
        }
        val reps = when (repsResult) {
            is GymParseResult.Valid -> repsResult.value
            is GymParseResult.Invalid -> {
                error = repsResult.message
                return
            }
        }

        error = null
        stopwatchStart = 0L

        // Neuer Wert eingetragen? Dann übernehmen ihn die folgenden Sätze dieser Seite.
        val weightText = if (kind == ExerciseKind.REPS || weight != 0.0) GymFormat.number(weight) else ""
        val repsText = reps.toString()
        if (weightText != prefillWeight) weightOverrides = weightOverrides + (side.code to weightText)
        if (repsText != prefillReps) repsOverrides = repsOverrides + (side.code to repsText)

        onAddSet(weight, reps, side, restSeconds)
    }

    val rangeText = planned?.let {
        if (kind == ExerciseKind.TIME) GymFormat.repsRange(kind, it.repsMin, it.repsMax)
        else if (it.repsMin == it.repsMax) tr("${it.repsMin} Wdh.", "${it.repsMin} reps")
        else tr("${it.repsMin}\u2013${it.repsMax} Wdh.", "${it.repsMin}–${it.repsMax} reps")
    }
    val weightLabel = when (kind) {
        ExerciseKind.REPS -> "kg"
        ExerciseKind.ASSISTED -> tr("Unterstützung", "Assistance")
        ExerciseKind.TIME -> tr("Zusatz (kg)", "Added (kg)")
    }

    // Geplante Übung: Zeilen aus dem Ablauf. Freie Übung: geloggte Sätze plus immer ein offener Satz.
    val rows: List<SetRow> = if (planned != null) {
        slots.map { slot ->
            val done = sets
                .filter { it.side == slot.side.code }
                .sortedBy { it.id }
                .getOrNull(slot.setNumber - 1)
            SetRow(
                label = tr("Satz ${slot.setNumber}${sideLabel(slot.side)}", "Set ${slot.setNumber}${sideLabel(slot.side)}"),
                side = slot.side,
                restSeconds = slot.restAfterSeconds,
                done = done,
                active = done == null && slot == activeSlot
            )
        }
    } else {
        sets.mapIndexed { i, s ->
            SetRow(tr("Satz ${i + 1}", "Set ${i + 1}"), SetSide.BOTH, GymDefaults.REST_SECONDS, s, false)
        } + SetRow(tr("Satz ${sets.size + 1}", "Set ${sets.size + 1}"), SetSide.BOTH, GymDefaults.REST_SECONDS, null, true)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                ExecutionButton(name, catalogId)
            }

            if (planned != null) {
                Text(
                    text = "${GymFormat.plan(kind, planned.plannedSets, planned.repsMin, planned.repsMax)}" +
                            (if (planned.unilateral) tr(" \u00B7 einseitig", " · unilateral") else "") +
                            tr(" \u00B7 Pause ${GymFormat.restLabel(planned.restSeconds)}", " · rest ${GymFormat.restLabel(planned.restSeconds)}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ---------- Letztes Training (Antippen öffnet die Liste der letzten Trainings) ----------
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = last != null) { showRecent = true }
                    .padding(12.dp)
            ) {
                if (last != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Letztes Training \u00B7 ${dateText(last.dateEpochDay)}", "Last workout · ${dateText(last.dateEpochDay)}"),
                            style = MaterialTheme.typography.labelMedium,
                            color = muted,
                            modifier = Modifier.weight(1f)
                        )
                        // Progression als Symbol: hoch = steigern, waagerecht = halten, runter = leichter
                        if (planned != null) ProgressionIcon(hint)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val counters = mutableMapOf<SetSide, Int>()
                    last.sets.forEach { s ->
                        val number = (counters[s.side] ?: 0) + 1
                        counters[s.side] = number
                        Text(
                            text = tr("Satz $number${sideLabel(s.side)}: ${GymFormat.setText(s.kind, s.weightKg, s.reps)}", "Set $number${sideLabel(s.side)}: ${GymFormat.setText(s.kind, s.weightKg, s.reps)}"),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Text(
                        text = if (rangeText != null) {
                            tr("Noch kein Training mit $rangeText bei dieser \u00DCbung.", "No workout with this exercise at $rangeText yet.")
                        } else {
                            tr("Noch kein Training mit dieser \u00DCbung.", "No workout with this exercise yet.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (showRecent) {
                RecentPerformancesDialog(name, rangeText, recent, onDismiss = { showRecent = false })
            }

            // ---------- Sätze ----------
            deleteSetId?.let { id ->
                ConfirmDialog(
                    title = tr("Satz löschen?", "Delete set?"),
                    message = tr("Der Satz wird aus diesem Training entfernt.", "The set is removed from this workout."),
                    confirmLabel = tr("Löschen", "Delete"),
                    onConfirm = { onDeleteSet(id); deleteSetId = null },
                    onDismiss = { deleteSetId = null }
                )
            }
            rows.forEach { row ->
                val done = row.done

                when {
                    done != null -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = row.label, style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.weight(1f))
                        Text(
                            text = GymFormat.setText(kind, done.weightKg, done.reps),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        // Haken = erledigt; Antippen fragt, ob der Satz gel\u00f6scht werden soll
                        Box(
                            modifier = Modifier
                                .padding(vertical = 4.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(ForgeColors.Success)
                                .clickable { deleteSetId = done.id },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = tr("Satz l\u00f6schen", "Delete set"), tint = ForgeColors.Background, modifier = Modifier.size(18.dp))
                        }
                    }

                    row.active -> Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = row.label, style = MaterialTheme.typography.titleMedium)
                            if (rangeText != null) {
                                Text(text = rangeText, style = MaterialTheme.typography.bodySmall, color = muted)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ValueStepper(
                                label = weightLabel,
                                value = weightInput,
                                onValueChange = { weightInput = it; error = null },
                                onStep = { up -> weightInput = stepWeight(weightInput, up); error = null },
                                decimal = true,
                                enabled = !restActive,
                                modifier = Modifier.weight(1f)
                            )
                            ValueStepper(
                                label = if (kind == ExerciseKind.TIME) tr("Sekunden", "Seconds") else tr("Wiederholungen", "Reps"),
                                value = repsInput,
                                onValueChange = { repsInput = it; error = null },
                                onStep = { up -> repsInput = stepCount(repsInput, up, if (kind == ExerciseKind.TIME) 5 else 1); error = null },
                                decimal = false,
                                enabled = !restActive && countdown == null,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (kind == ExerciseKind.TIME) {
                            Spacer(modifier = Modifier.height(8.dp))

                            val running = countdown
                            if (running != null) {
                                val remaining = running.remainingMillis(tick)
                                CountdownPanel(
                                    // Aufrunden, damit zuerst z. B. 02:00 zu sehen ist
                                    time = GymFormat.timer((remaining + 999L) / 1000L * 1000L),
                                    fraction = remaining.toFloat() / running.totalMillis,
                                    onStop = { stopCountdown() }
                                )
                            } else if (stopwatchStart != 0L) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            // Stopp: die gehaltenen Sekunden landen im Eingabefeld
                                            val seconds = ((System.currentTimeMillis() - stopwatchStart) / 1000L)
                                                .toInt()
                                                .coerceIn(1, GymInputParser.MAX_SECONDS)
                                            repsInput = seconds.toString()
                                            stopwatchStart = 0L
                                            error = null
                                        },
                                        enabled = !restActive,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(tr("Stoppen", "Stop"))
                                    }
                                    Text(
                                        text = GymFormat.timer(tick - stopwatchStart),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            } else {
                                // Countdown zählt die eingetragenen Sekunden herunter, die Stoppuhr zählt hoch
                                val seconds = (GymInputParser.parseSeconds(repsInput) as? GymParseResult.Valid)?.value
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            when (val result = GymInputParser.parseSeconds(repsInput)) {
                                                is GymParseResult.Valid -> {
                                                    error = null
                                                    // Tastatur schließen, sonst verdeckt sie den Countdown
                                                    focusManager.clearFocus()
                                                    keyboard?.hide()
                                                    tick = System.currentTimeMillis()
                                                    ExerciseCountdown.start(context, exerciseId, result.value)
                                                }
                                                is GymParseResult.Invalid -> error = result.message
                                            }
                                        },
                                        enabled = !restActive,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            "Countdown" + (seconds?.let { " " + GymFormat.timer(it * 1000L) } ?: ""),
                                            maxLines = 1
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            stopwatchStart = System.currentTimeMillis()
                                            tick = stopwatchStart
                                        },
                                        enabled = !restActive
                                    ) {
                                        Text(tr("Stoppuhr", "Stopwatch"))
                                    }
                                }
                            }
                        }

                        error?.let { message ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { addSet(row.side, row.restSeconds) },
                            enabled = !restActive,
                            modifier = Modifier.fillMaxWidth().height(56.dp)
                        ) {
                            if (!restActive) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                if (restActive) tr("Pause läuft …", "Resting …") else tr("${row.label} abhaken", "Complete ${row.label.lowercase()}"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    else -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = row.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = muted.copy(alpha = 0.6f)
                        )
                        if (rangeText != null) {
                            Text(
                                text = rangeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = muted.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }

            if (planned != null && rows.isNotEmpty() && rows.all { it.done != null }) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tr("Alle S\u00E4tze erledigt.", "All sets done."),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
        }
    }
}

/** Laufender Countdown einer Zeitübung: Restzeit groß, Balken und Stopp. */
@Composable
private fun CountdownPanel(time: String, fraction: Float, onStop: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = time,
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            color = ForgeColors.Accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ForgeColors.Outline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .background(ForgeColors.Blue)
            )
        }
        OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Stoppen", "Stop"))
        }
    }
}

/** Symbol zur Progression: Gewicht erhöhen, gleich lassen oder senken. */
@Composable
private fun ProgressionIcon(hint: ProgressionHint) {
    val (icon, color, description) = when (hint) {
        ProgressionHint.INCREASE -> Triple(
            Icons.AutoMirrored.Filled.TrendingUp,
            MaterialTheme.colorScheme.primary,
            tr("Gewicht erhöhen", "Increase weight")
        )
        ProgressionHint.REDUCE -> Triple(
            Icons.AutoMirrored.Filled.TrendingDown,
            MaterialTheme.colorScheme.error,
            tr("Gewicht senken", "Lower weight")
        )
        ProgressionHint.NONE -> Triple(
            Icons.AutoMirrored.Filled.TrendingFlat,
            MaterialTheme.colorScheme.onSurfaceVariant,
            tr("Gewicht gleich lassen", "Keep weight")
        )
    }
    Icon(imageVector = icon, contentDescription = description, tint = color, modifier = Modifier.size(20.dp))
}

/** Wert mit großen −/+-Knöpfen; die Zahl in der Mitte bleibt per Tastatur editierbar. */
@Composable
private fun ValueStepper(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onStep: (up: Boolean) -> Unit,
    decimal: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = ForgeColors.Card,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, fontSize = 12.sp, color = ForgeColors.SecondaryText, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("\u2212", tr("Weniger", "Less"), enabled) { onStep(false) }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = ForgeColors.Accent,
                        // Schrift schrumpft mit der Länge, damit z. B. „102,5“ zwischen die Knöpfe passt
                        fontSize = when {
                            value.length <= 2 -> 24.sp
                            value.length == 3 -> 22.sp
                            value.length == 4 -> 19.sp
                            else -> 16.sp
                        },
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(ForgeColors.Blue),
                    keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                StepButton("+", tr("Mehr", "More"), enabled) { onStep(true) }
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = ForgeColors.CardElevated,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                symbol,
                fontSize = 22.sp,
                color = if (enabled) ForgeColors.Accent else ForgeColors.SecondaryText,
                modifier = Modifier.semantics { contentDescription = description }
            )
        }
    }
}

/** Gewicht um 2,5 kg erhöhen oder senken (nie unter 0). */
internal fun stepWeight(input: String, up: Boolean): String {
    val current = input.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    val next = (current + if (up) 2.5 else -2.5).coerceAtLeast(0.0)
    return GymFormat.number(next)
}

/** Ganzzahl um [step] erhöhen oder senken (nie unter 0). */
internal fun stepCount(input: String, up: Boolean, step: Int): String {
    val current = input.trim().toIntOrNull() ?: 0
    return (current + if (up) step else -step).coerceAtLeast(0).toString()
}
