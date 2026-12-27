package com.example.fitnesstracker.ui.gym

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitnesstracker.domain.gym.ExerciseKind
import com.example.fitnesstracker.domain.gym.ExerciseSearch
import com.example.fitnesstracker.domain.gym.GymFormat
import com.example.fitnesstracker.domain.gym.MuscleGroups
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.weight.ForgeCard

@Composable
fun ExerciseLibraryScreen(
    viewModel: GymViewModel,
    onBack: () -> Unit
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()

    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }

    var query by rememberSaveable { mutableStateOf("") }
    var ownOnly by rememberSaveable { mutableStateOf(false) }
    var group by rememberSaveable { mutableStateOf<String?>(null) }

    val routineExercises by viewModel.routineExercises.collectAsStateWithLifecycle()
    val noGroup = tr("Ohne Gruppe", "No group")
    val sections = remember(exercises, routineExercises, query, ownOnly, group, noGroup) {
        // „Meine“ = selbst angelegt oder in einer Routine
        val used = routineExercises.map { it.exerciseId }.toSet()
        val order = MuscleGroups.all + noGroup
        exercises
            .filter {
                (!ownOnly || !it.builtIn || it.id in used) &&
                        (group == null || it.muscleGroup == group) &&
                        ExerciseSearch.matches(it.name, query)
            }
            .groupBy { it.muscleGroup ?: noGroup }
            .toSortedMap(compareBy({ name -> order.indexOf(name).let { if (it < 0) Int.MAX_VALUE else it } }, { it }))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 32.dp)
    ) {
        item(key = "header") {
            Column {
                GymHeader(title = tr("Übungen", "Exercises"), onBack = onBack)

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        error = null
                        creating = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("+ Neue Übung", "+ New exercise")) }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Suchen", "Search")) },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectableChip(tr("Meine", "Mine"), ownOnly) { ownOnly = !ownOnly }
                    MuscleGroups.all.forEach { item ->
                        SelectableChip(MuscleGroups.label(item), group == item) {
                            group = if (group == item) null else item
                        }
                    }
                }

                if (sections.isEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    EmptyHint(tr("Nichts gefunden.", "Nothing found."))
                }
            }
        }

        sections.forEach { (section, items) ->
            item(key = "group-$section") { Column { GroupLabel(MuscleGroups.label(section)) } }

            items(items, key = { it.id }) { exercise ->
                ForgeCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    onClick = {
                        error = null
                        editId = exercise.id
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
                            .heightIn(min = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = exercise.name, style = MaterialTheme.typography.bodyMedium)

                            // Normale Übungen brauchen keinen Zusatz, nur Zeit und Assistiert
                            val kind = ExerciseKind.fromCode(exercise.kind)
                            if (kind != ExerciseKind.REPS) {
                                Text(
                                    text = GymFormat.kindLabel(kind),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ExecutionButton(exercise.name, exercise.catalogId)
                    }
                }
            }
        }
    }

    if (creating) {
        ExerciseEditDialog(
            title = tr("Neue Übung", "New exercise"),
            initialName = "",
            initialMuscle = null,
            error = error,
            onSave = { name, muscle, kind ->
                viewModel.saveExercise(null, name, muscle, kind) { saveError, _ ->
                    if (saveError != null) error = saveError
                    else {
                        creating = false
                        error = null
                    }
                }
            },
            onDismiss = {
                creating = false
                error = null
            }
        )
    }

    val editing = exercises.firstOrNull { it.id == editId }
    if (editing != null) {
        ExerciseEditDialog(
            title = tr("Übung bearbeiten", "Edit exercise"),
            initialName = editing.name,
            initialMuscle = editing.muscleGroup,
            initialKind = ExerciseKind.fromCode(editing.kind),
            error = error,
            onSave = { name, muscle, kind ->
                viewModel.saveExercise(editing.id, name, muscle, kind) { saveError, _ ->
                    if (saveError != null) error = saveError
                    else {
                        editId = null
                        error = null
                    }
                }
            },
            onDismiss = {
                editId = null
                error = null
            },
            onDelete = { deleteId = editing.id }
        )
    }

    val toDelete = exercises.firstOrNull { it.id == deleteId }
    if (toDelete != null) {
        ConfirmDialog(
            title = tr("Übung löschen?", "Delete exercise?"),
            message = tr("„${toDelete.name}“ wird auch aus allen Routinen entfernt. ", "“${toDelete.name}” will also be removed from all routines. ") +
                    tr("Bereits geloggte Sätze im Verlauf bleiben erhalten.", "Sets already logged in your history are kept."),
            confirmLabel = tr("Löschen", "Delete"),
            onConfirm = {
                viewModel.deleteExercise(toDelete.id)
                deleteId = null
                editId = null
            },
            onDismiss = { deleteId = null }
        )
    }
}
