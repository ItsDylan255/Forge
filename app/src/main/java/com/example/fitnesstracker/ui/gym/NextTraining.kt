package com.example.fitnesstracker.ui.gym

import com.example.fitnesstracker.data.local.GymExercise
import com.example.fitnesstracker.data.local.GymPlan
import com.example.fitnesstracker.data.local.GymRoutine
import com.example.fitnesstracker.data.local.GymRoutineExercise
import com.example.fitnesstracker.data.local.GymSession
import com.example.fitnesstracker.domain.gym.ExerciseKind
import com.example.fitnesstracker.domain.gym.GymFormat
import com.example.fitnesstracker.domain.gym.RoutinePlans
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ein Tag des aktiven Plans mit Stand: zuletzt erledigt am … und ob er als nächstes dran ist. */
data class PlanDay(
    val routineId: Long,
    val name: String,
    val exerciseCount: Int,
    val lastDoneEpochDay: Long?,
    val isNext: Boolean
)

/** Nächstes Training im aktiven Plan: der Tag nach dem zuletzt trainierten (im Kreis). */
data class NextTraining(
    val routineId: Long,
    val name: String,
    val planName: String,
    val dayNumber: Int,
    val dayCount: Int,
    /** Übung mit „Sätze × Wdh.“ */
    val exercises: List<Pair<String, String>>,
    val days: List<PlanDay>
)

object NextTrainingCalculator {

    /** Nächster Tag in [orderedIds] nach [lastDoneId]; ohne Training der erste. */
    fun nextId(orderedIds: List<Long>, lastDoneId: Long?): Long? {
        if (orderedIds.isEmpty()) return null
        val index = orderedIds.indexOf(lastDoneId)
        return if (index < 0) orderedIds.first() else orderedIds[(index + 1) % orderedIds.size]
    }

    fun compute(
        activePlanId: Long?,
        routines: List<GymRoutine>,
        plans: List<GymPlan>,
        items: List<GymRoutineExercise>,
        exercises: List<GymExercise>,
        sessions: List<GymSession>
    ): NextTraining? {
        val plan = plans.firstOrNull { it.id == activePlanId && it.archivedAt == null } ?: return null
        val group = RoutinePlans.groups(routines.map { it.toRef() }, plans.map { it.toRef() })
            .firstOrNull { it.plan?.id == plan.id } ?: return null
        val ordered = group.routines
        if (ordered.isEmpty()) return null

        val finished = sessions.filter { it.endedAt != null && it.routineId != null }
        val lastDone = finished.filter { s -> ordered.any { it.id == s.routineId } }.maxByOrNull { it.startedAt }
        val nextId = nextId(ordered.map { it.id }, lastDone?.routineId) ?: return null
        val itemsByRoutine = items.groupBy { it.routineId }
        val exerciseById = exercises.associateBy { it.id }

        val days = ordered.map { r ->
            PlanDay(
                routineId = r.id,
                name = r.name,
                exerciseCount = itemsByRoutine[r.id].orEmpty().size,
                lastDoneEpochDay = finished.filter { it.routineId == r.id }.maxOfOrNull { it.dateEpochDay },
                isNext = r.id == nextId
            )
        }
        val next = ordered.first { it.id == nextId }
        val nextItems = itemsByRoutine[nextId].orEmpty().sortedBy { it.position }
        return NextTraining(
            routineId = nextId,
            name = next.name,
            planName = plan.name,
            dayNumber = ordered.indexOf(next) + 1,
            dayCount = ordered.size,
            exercises = nextItems.map { item ->
                val ex = exerciseById[item.exerciseId]
                val kind = ExerciseKind.fromCode(ex?.kind ?: 0)
                (ex?.name ?: "?") to GymFormat.plan(kind, item.plannedSets, item.repsMin, item.repsMax)
            },
            days = days
        )
    }
}

/** Andere Tabs (z. B. die Übersicht) können ein Training direkt starten lassen. */
object GymNavigation {
    private val _startRequest = MutableStateFlow<Long?>(null)
    val startRequest: StateFlow<Long?> = _startRequest.asStateFlow()

    /** [routineId] starten (bzw. das laufende Training öffnen). */
    fun requestStart(routineId: Long) {
        _startRequest.value = routineId
    }

    fun consume() {
        _startRequest.value = null
    }
}
