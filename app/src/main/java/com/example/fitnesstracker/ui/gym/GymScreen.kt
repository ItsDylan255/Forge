package com.example.fitnesstracker.ui.gym

import com.example.fitnesstracker.ui.components.rememberTodayEpochDay
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.layout.size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitnesstracker.data.local.GymExercise
import com.example.fitnesstracker.data.local.GymPlan
import com.example.fitnesstracker.data.local.GymRoutine
import com.example.fitnesstracker.data.local.GymRoutineExercise
import com.example.fitnesstracker.data.local.GymSession
import com.example.fitnesstracker.domain.gym.GymFormat
import com.example.fitnesstracker.domain.gym.ExerciseKind
import com.example.fitnesstracker.data.local.ActivePlanPreferences
import androidx.compose.ui.platform.LocalContext
import com.example.fitnesstracker.domain.gym.RoutinePlans
import com.example.fitnesstracker.domain.gym.toData
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.photos.PhotoDetailScreen
import com.example.fitnesstracker.ui.photos.PhotoNavigation
import com.example.fitnesstracker.ui.photos.PhotoViewModel
import com.example.fitnesstracker.ui.photos.PhotosTab
import com.example.fitnesstracker.ui.weight.ForgeCard
import java.time.LocalDate

private const val PHOTOS_TAB = 3

/**
 * Einstieg des Gym-Tabs. Die Unterseiten werden über eine einfache Route gesteuert:
 * home, library, archive, editor:<id|0>, newin:<planId>, workout, session:<id>, summary:<id>, exercise:<id>,
 * photo:<id>
 */
@Composable
fun GymScreen(viewModel: GymViewModel, photoViewModel: PhotoViewModel = viewModel()) {
    var route by rememberSaveable { mutableStateOf("home") }
    var homeTab by rememberSaveable { mutableStateOf(0) }

    BackHandler(enabled = route != "home") {
        // Aus dem Verlauf eines Maßes zurück zum Foto, sonst zur Startseite des Tabs
        route = if (route.startsWith("measure:")) "photo:${route.substringAfterLast(":")}" else "home"
    }

    // Startseite oder Erinnerung wollen direkt zu den Fotos
    val photosRequested by PhotoNavigation.requested.collectAsStateWithLifecycle()
    LaunchedEffect(photosRequested) {
        if (photosRequested) {
            route = "home"
            homeTab = PHOTOS_TAB
            PhotoNavigation.consume()
        }
    }

    // Übersicht will direkt ein Training starten (oder das laufende öffnen)
    val startRequest by GymNavigation.startRequest.collectAsStateWithLifecycle()
    LaunchedEffect(startRequest) {
        startRequest?.let { routineId ->
            GymNavigation.consume()
            viewModel.startSession(routineId) { route = "workout" }
        }
    }

    when {
        route.startsWith("photo:") ->
            PhotoDetailScreen(
                viewModel = photoViewModel,
                photoId = route.removePrefix("photo:").toLongOrNull() ?: 0L,
                onBack = { route = "home" },
                onSelect = { id -> route = "photo:$id" },
                onOpenHistory = { key -> route = "measure:$key:${route.removePrefix("photo:")}" }
            )

        // Verlauf eines Körpermaßes oder des Gewichts: measure:<key>:<photoId>
        route.startsWith("measure:") -> {
            val parts = route.removePrefix("measure:").split(":")
            com.example.fitnesstracker.ui.photos.MeasurementHistoryScreen(
                viewModel = photoViewModel,
                metricKey = parts.getOrNull(0).orEmpty(),
                onBack = { route = "photo:${parts.getOrNull(1).orEmpty()}" }
            )
        }

        route == "library" ->
            ExerciseLibraryScreen(viewModel = viewModel, onBack = { route = "home" })

        route == "archive" ->
            RoutineArchiveScreen(viewModel = viewModel, onBack = { route = "home" })

        route.startsWith("newin:") ->
            RoutineEditorScreen(
                viewModel = viewModel,
                routineId = null,
                onDone = { route = "home" },
                initialPlanId = route.removePrefix("newin:").toLongOrNull()
            )

        route.startsWith("editor:") ->
            RoutineEditorScreen(
                viewModel = viewModel,
                routineId = route.removePrefix("editor:").toLongOrNull()?.takeIf { it != 0L },
                onDone = { route = "home" }
            )

        route == "workout" ->
            WorkoutScreen(
                viewModel = viewModel,
                onFinished = { sessionId -> route = "summary:$sessionId" },
                onExit = { route = "home" }
            )

        route.startsWith("summary:") ->
            SessionDetailScreen(
                viewModel = viewModel,
                sessionId = route.removePrefix("summary:").toLongOrNull() ?: 0L,
                isSummary = true,
                onClose = { route = "home" }
            )

        route.startsWith("session:") ->
            SessionDetailScreen(
                viewModel = viewModel,
                sessionId = route.removePrefix("session:").toLongOrNull() ?: 0L,
                isSummary = false,
                onClose = { route = "home" }
            )

        route.startsWith("exercise:") ->
            ExerciseProgressScreen(
                viewModel = viewModel,
                exerciseId = route.removePrefix("exercise:").toLongOrNull() ?: 0L,
                onBack = { route = "home" }
            )

        else ->
            GymHome(
                viewModel = viewModel,
                photoViewModel = photoViewModel,
                homeTab = homeTab,
                onTab = { homeTab = it },
                onNavigate = { route = it }
            )
    }
}

@Composable
private fun GymHome(
    viewModel: GymViewModel,
    photoViewModel: PhotoViewModel,
    homeTab: Int,
    onTab: (Int) -> Unit,
    onNavigate: (String) -> Unit
) {
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val routineExercises by viewModel.routineExercises.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val sets by viewModel.sets.collectAsStateWithLifecycle()
    val active by viewModel.activeSession.collectAsStateWithLifecycle()

    val todayEpochDay = rememberTodayEpochDay()

    // Verlauf und Fortschritt zählen nur beendete Einheiten
    val finished = sessions.filter { it.endedAt != null }
    val finishedIds = finished.map { it.id }.toSet()
    val sessionData = finished.map { it.toData() }
    val setData = sets.filter { it.sessionId in finishedIds }.map { it.toData() }

    GymPage {
        GymHeader(title = "Gym")

        Spacer(modifier = Modifier.height(16.dp))

        active?.let { running ->
            ActiveSessionBanner(session = running, onResume = { onNavigate("workout") })
            Spacer(modifier = Modifier.height(16.dp))
        }

        GymTabs(
            labels = listOf(tr("Routinen", "Routines"), tr("Verlauf", "History"), tr("Fortschritt", "Progress"), tr("Fotos", "Photos")),
            selected = homeTab,
            onSelect = onTab
        )

        Spacer(modifier = Modifier.height(16.dp))

        when (homeTab) {
            0 -> RoutinesTab(
                viewModel = viewModel,
                routines = routines,
                plans = plans,
                routineItems = routineExercises,
                exercises = exercises,
                sessions = finished,
                today = todayEpochDay,
                hasActive = active != null,
                onStart = { routineId ->
                    viewModel.startSession(routineId) { onNavigate("workout") }
                },
                onNavigate = onNavigate
            )

            1 -> HistoryTab(
                sessions = finished,
                sessionData = sessionData,
                setData = setData,
                today = todayEpochDay,
                onOpen = { onNavigate("session:$it") }
            )

            2 -> ProgressTab(
                bests = com.example.fitnesstracker.domain.gym.GymCalculator
                    .personalBests(sessionData, setData),
                onOpen = { onNavigate("exercise:$it") }
            )

            else -> PhotosTab(
                viewModel = photoViewModel,
                onOpen = { onNavigate("photo:$it") }
            )
        }
    }
}

@Composable
private fun ActiveSessionBanner(session: GymSession, onResume: () -> Unit) {
    ForgeCard(modifier = Modifier.fillMaxWidth(), onClick = onResume) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("WORKOUT LÄUFT", "WORKOUT IN PROGRESS"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = session.routineName,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = tr("Gestartet um ${GymFormat.clock(session.startedAt)}", "Started at ${GymFormat.clock(session.startedAt)}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = onResume) { Text(tr("Fortsetzen", "Resume")) }
        }
    }
}

@Composable
private fun RoutinesTab(
    viewModel: GymViewModel,
    routines: List<GymRoutine>,
    plans: List<GymPlan>,
    routineItems: List<GymRoutineExercise>,
    exercises: List<GymExercise>,
    sessions: List<GymSession>,
    today: Long,
    hasActive: Boolean,
    onStart: (Long?) -> Unit,
    onNavigate: (String) -> Unit
) {
    val nameById = exercises.associate { it.id to it.name }
    val itemsByRoutine = routineItems.groupBy { it.routineId }
    val routineRefs = routines.map { it.toRef() }
    val planRefs = plans.map { it.toRef() }
    val groups = RoutinePlans.groups(routineRefs, planRefs)
    val archive = RoutinePlans.archive(routineRefs, planRefs)

    var newPlan by remember { mutableStateOf(false) }
    var renamePlan by remember { mutableStateOf<GymPlan?>(null) }
    var deletePlan by remember { mutableStateOf<GymPlan?>(null) }
    var duplicatePlan by remember { mutableStateOf<GymPlan?>(null) }
    var duplicateError by remember { mutableStateOf<String?>(null) }
    var planError by remember { mutableStateOf<String?>(null) }

    var showNewMenu by remember { mutableStateOf(false) }
    var dayDialogId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Kompakte Aktionen statt drei großer Buttons
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PillAction(tr("Freies Workout", "Free workout"), enabled = !hasActive) { onStart(null) }
        PillAction(tr("Übungen", "Exercises")) { onNavigate("library") }
        Box {
            PillAction(tr("+ Neu", "+ New")) { showNewMenu = true }
            androidx.compose.material3.DropdownMenu(expanded = showNewMenu, onDismissRequest = { showNewMenu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(tr("Neue Routine", "New routine")) },
                    onClick = { showNewMenu = false; onNavigate("editor:0") }
                )
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(tr("Neuer Trainingsplan", "New training plan")) },
                    onClick = { showNewMenu = false; newPlan = true }
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    if (groups.isEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        EmptyHint(tr("Noch keine Routine. Lege zuerst unter „Übungen“ deine Übungen an und erstelle danach deine erste Routine, zum Beispiel „Push Day“.", "No routines yet. First create your exercises under “Exercises”, then build your first routine, for example “Push Day”."))
    }

    val context = LocalContext.current
    val activePlanId by ActivePlanPreferences.flow(context).collectAsStateWithLifecycle()
    // Aktiver Plan steht offen oben, alle anderen Pläne zugeklappt darunter. Ohne aktiven Plan ist alles offen.
    val activeGroup = groups.firstOrNull { it.plan != null && it.plan.id == activePlanId }
    val ordered = if (activeGroup == null) groups else listOf(activeGroup) + groups.filter { it !== activeGroup }
    var expandedIds by rememberSaveable { mutableStateOf(listOf<Long>()) }
    var otherLabelShown = false

    fun planMenu(plan: GymPlan, isActive: Boolean) = listOf(
        if (isActive) MenuAction(tr("Nicht mehr aktiv", "No longer active")) { ActivePlanPreferences.set(context, null) }
        else MenuAction(tr("Als aktiven Plan festlegen", "Set as active plan")) { ActivePlanPreferences.set(context, plan.id) },
        MenuAction(tr("Routine hinzufügen", "Add routine")) { onNavigate("newin:${plan.id}") },
        MenuAction(tr("Umbenennen", "Rename")) { renamePlan = plan },
        MenuAction(tr("Duplizieren", "Duplicate")) { duplicatePlan = plan },
        MenuAction(tr("Plan archivieren", "Archive plan")) { viewModel.setPlanArchived(plan.id, archived = true) },
        MenuAction(tr("Plan löschen", "Delete plan"), destructive = true) { deletePlan = plan }
    )

    ordered.forEach { group ->
        val plan = group.plan?.let { ref -> plans.firstOrNull { it.id == ref.id } }
        val isActive = group === activeGroup

        if (activeGroup != null && !isActive && plan != null) {
            if (!otherLabelShown) {
                GroupLabel(tr("Weitere Pläne", "Other plans"))
                otherLabelShown = true
            }
            val expanded = plan.id in expandedIds
            CollapsedPlanCard(
                name = plan.name,
                routines = group.routines.map { routine ->
                    val items = itemsByRoutine[routine.id].orEmpty().sortedBy { it.position }
                    routine.name to items.map { item ->
                        val exercise = exercises.firstOrNull { it.id == item.exerciseId }
                        val kind = ExerciseKind.fromCode(exercise?.kind ?: 0)
                        (exercise?.name ?: tr("Übung", "Exercise")) to GymFormat.plan(kind, item.plannedSets, item.repsMin, item.repsMax)
                    }
                },
                expanded = expanded,
                onToggle = { expandedIds = if (expanded) expandedIds - plan.id else expandedIds + plan.id },
                menu = planMenu(plan, isActive = false)
            )
            Spacer(modifier = Modifier.height(8.dp))
            return@forEach
        }

        val next = if (isActive) NextTrainingCalculator.compute(activePlanId, routines, plans, routineItems, exercises, sessions) else null
        if (isActive && plan != null && next != null) {
            NextTrainingHero(next = next, canStart = !hasActive, onStart = { onStart(next.routineId) })
            Spacer(modifier = Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(plan.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.width(8.dp))
                com.example.fitnesstracker.ui.components.Badge(tr("Aktiv", "Active"))
                Spacer(modifier = Modifier.weight(1f))
                OverflowMenu(planMenu(plan, isActive = true))
            }
            Spacer(modifier = Modifier.height(4.dp))
            PlanDayList(days = next.days, onOpen = { dayDialogId = it })
            return@forEach
        }

        Row(verticalAlignment = Alignment.Bottom) {
            Box(modifier = Modifier.weight(1f)) {
                GroupLabel(
                    when {
                        plan == null -> if (groups.size == 1) tr("Routinen", "Routines") else tr("Ohne Plan", "No plan")
                        isActive -> tr("${plan.name} · aktiv", "${plan.name} · active")
                        else -> plan.name
                    }
                )
            }
            if (plan != null) {
                OverflowMenu(planMenu(plan, isActive))
            }
        }

        if (group.routines.isEmpty()) {
            EmptyHint(tr("Noch keine Routine in diesem Plan. Füge über ⋮ eine hinzu.", "No routines in this plan yet. Add one via ⋮."))
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            group.routines.forEachIndexed { index, routine ->
                val items = itemsByRoutine[routine.id].orEmpty().sortedBy { it.position }
                RoutineCard(
                    name = routine.name,
                    items = items,
                    exerciseNames = items.mapNotNull { nameById[it.exerciseId] },
                    canStart = !hasActive && items.isNotEmpty(),
                    onStart = { onStart(routine.id) },
                    onEdit = { onNavigate("editor:${routine.id}") },
                    menu = listOfNotNull(
                        if (plan != null && index > 0)
                            MenuAction(tr("Nach oben", "Move up")) { viewModel.moveRoutineInPlan(routine.id, up = true) }
                        else null,
                        if (plan != null && index < group.routines.lastIndex)
                            MenuAction(tr("Nach unten", "Move down")) { viewModel.moveRoutineInPlan(routine.id, up = false) }
                        else null,
                        MenuAction(tr("Archivieren", "Archive")) { viewModel.setRoutineArchived(routine.id, archived = true) }
                    )
                )
            }
        }
    }

    dayDialogId?.let { id ->
        val routine = routines.firstOrNull { it.id == id }
        if (routine == null) {
            dayDialogId = null
        } else {
            val items = itemsByRoutine[id].orEmpty().sortedBy { it.position }
            val inPlan = groups.firstOrNull { g -> g.routines.any { it.id == id } }?.routines.orEmpty()
            val index = inPlan.indexOfFirst { it.id == id }
            DayDialog(
                name = routine.name,
                exercises = items.map { item ->
                    val exercise = exercises.firstOrNull { it.id == item.exerciseId }
                    val kind = ExerciseKind.fromCode(exercise?.kind ?: 0)
                    (exercise?.name ?: tr("Übung", "Exercise")) to GymFormat.plan(kind, item.plannedSets, item.repsMin, item.repsMax)
                },
                canStart = !hasActive && items.isNotEmpty(),
                onStart = { dayDialogId = null; onStart(id) },
                onEdit = { dayDialogId = null; onNavigate("editor:$id") },
                onMoveUp = if (index > 0) ({ viewModel.moveRoutineInPlan(id, up = true) }) else null,
                onMoveDown = if (index in 0 until inPlan.lastIndex) ({ viewModel.moveRoutineInPlan(id, up = false) }) else null,
                onArchive = { dayDialogId = null; viewModel.setRoutineArchived(id, archived = true) },
                onDismiss = { dayDialogId = null }
            )
        }
    }

    if (!archive.isEmpty) {
        Spacer(modifier = Modifier.height(16.dp))
        TextButton(onClick = { onNavigate("archive") }, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Archiv (${archive.count}) ›", "Archive (${archive.count}) ›"))
        }
    }

    if (newPlan || renamePlan != null) {
        val editing = renamePlan
        PlanNameDialog(
            title = if (editing == null) tr("Neuer Trainingsplan", "New training plan") else tr("Plan umbenennen", "Rename plan"),
            initialName = editing?.name.orEmpty(),
            error = planError,
            onSave = { name ->
                viewModel.savePlan(editing?.id, name) { message, _ ->
                    planError = message
                    if (message == null) {
                        newPlan = false
                        renamePlan = null
                    }
                }
            },
            onDismiss = {
                newPlan = false
                renamePlan = null
                planError = null
            }
        )
    }

    duplicatePlan?.let { plan ->
        DuplicatePlanDialog(
            planName = plan.name,
            error = duplicateError,
            onSave = { name, deload ->
                viewModel.duplicatePlan(plan.id, name, deload) { message ->
                    duplicateError = message
                    if (message == null) duplicatePlan = null
                }
            },
            onDismiss = {
                duplicatePlan = null
                duplicateError = null
            }
        )
    }

    deletePlan?.let { plan ->
        ConfirmDialog(
            title = tr("Plan löschen?", "Delete plan?"),
            message = tr("Nur der Plan „${plan.name}“ wird gelöscht. Seine Routinen bleiben erhalten und sind danach ohne Plan.", "Only the plan “${plan.name}” is deleted. Its routines are kept and will have no plan."),
            confirmLabel = tr("Löschen", "Delete"),
            onConfirm = {
                viewModel.deletePlan(plan.id)
                deletePlan = null
            },
            onDismiss = { deletePlan = null }
        )
    }
}

/**
 * Nicht aktiver Plan: nur Name und Anzahl der Tage. Antippen klappt die Tage mit ihren Übungen auf
 * (nur zum Ansehen, ohne Starten). [routines] = Tagesname mit (Übung, Sätze × Wdh.).
 */
@Composable
private fun CollapsedPlanCard(
    name: String,
    routines: List<Pair<String, List<Pair<String, String>>>>,
    expanded: Boolean,
    onToggle: () -> Unit,
    menu: List<MenuAction>
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ForgeCard(modifier = Modifier.fillMaxWidth(), onClick = onToggle) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(text = name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = tr("${routines.size} ${if (routines.size == 1) "Tag" else "Tage"}", "${routines.size} ${if (routines.size == 1) "day" else "days"}"),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
                androidx.compose.material3.Icon(
                    imageVector = if (expanded) androidx.compose.material.icons.Icons.Filled.KeyboardArrowUp
                    else androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) tr("Zuklappen", "Collapse") else tr("Aufklappen", "Expand"),
                    tint = muted,
                    modifier = Modifier.size(28.dp)
                )
                OverflowMenu(menu)
            }
            if (expanded) {
                routines.forEach { (day, items) ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = day, style = MaterialTheme.typography.titleSmall)
                    if (items.isEmpty()) {
                        Text(tr("Keine Übungen", "No exercises"), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    items.forEach { (exercise, plan) ->
                        Row(modifier = Modifier.fillMaxWidth().padding(end = 12.dp, top = 2.dp)) {
                            Text(exercise, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(plan, style = MaterialTheme.typography.bodySmall, color = muted)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun RoutineCard(
    name: String,
    items: List<GymRoutineExercise>,
    exerciseNames: List<String>,
    canStart: Boolean,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    menu: List<MenuAction>
) {
    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = name, style = MaterialTheme.typography.titleMedium)

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (items.isEmpty()) tr("Keine Übungen", "No exercises")
                else tr("${items.size} Übungen · ", "${items.size} exercises · ") +
                        exerciseNames.take(3).joinToString(", ") +
                        if (exerciseNames.size > 3) " …" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onStart,
                    enabled = canStart,
                    modifier = Modifier.weight(1f)
                ) { Text(tr("Starten", "Start")) }

                TextButton(onClick = onEdit) { Text(tr("Bearbeiten", "Edit")) }

                OverflowMenu(menu)
            }
        }
    }
}
