package com.example.fitnesstracker.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Eine Übung aus dem mitgelieferten 3D-Katalog. [id] ist zugleich der Name der Bewegungsdatei. */
data class CatalogExercise(val id: String, val name: String, val muscleGroup: String, val kind: Int)

/** Was beim ersten Start mit dem Katalog zu ändern ist. */
data class CatalogPlan(val updates: List<GymExercise>, val inserts: List<GymExercise>)

/**
 * Trägt die Übungen des 3D-Katalogs einmalig in die Bibliothek ein. Eigene Übungen bleiben erhalten:
 * Sie bekommen ihre 3D-Ansicht und, falls sie keine Gruppe haben, eine passende Muskelgruppe.
 */
object ExerciseCatalogSeeder {
    const val FOLDER = "exercises3d"

    /**
     * Eigene Übungen, die anders heißen als im Katalog.
     * [same] = dieselbe Übung, der Katalog-Eintrag wäre doppelt. Sonst zeigt die 3D-Ansicht nur eine sehr ähnliche.
     */
    private class Link(val id: String, val same: Boolean = true)

    private val links = mapOf(
        "assisted dip" to Link("parallel-bar-dips", same = false),
        "back squat" to Link("barbell-squat"),
        "bench press" to Link("barbell-bench-press"),
        "bicycle crunch" to Link("bicycle-crunches"),
        "cable crunch" to Link("kneeling-cable-crunch"),
        "cable lateral raise" to Link("cable-low-single-arm-lateral-raise"),
        "cable seated row" to Link("machine-seated-cable-row"),
        "db walking lunge" to Link("dumbbell-walking-lunges"),
        "deadlift" to Link("barbell-deadlift"),
        "dumbbell incline press" to Link("dumbbell-incline-bench-press"),
        "dumbbell row" to Link("dumbbell-single-arm-row"),
        "dumbbell seated shoulder press" to Link("dumbbell-seated-overhead-press"),
        "ez curl" to Link("barbell-curl", same = false),
        "goblet squat" to Link("dumbbell-goblet-squat"),
        "hammer curl" to Link("dumbbell-hammer-curl"),
        "hip abduction" to Link("machine-hip-abduction"),
        "leg extension" to Link("machine-leg-extension"),
        "leg press" to Link("machine-leg-press"),
        "military press" to Link("barbell-overhead-press"),
        "neutral-grip pulldown" to Link("neutral-grip-lat-pulldown"),
        "planks" to Link("front-plank-on-elbows"),
        "reverse grip lat pulldown" to Link("narrow-pulldown", same = false),
        "romanian deadlift" to Link("barbell-romanian-deadlift"),
        "single-arm cable curl" to Link("bayesian-curl", same = false),
        "single-arm pulldown" to Link("single-arm-lat-pulldown"),
        "single-arm rope tricep extension" to Link("cable-single-arm-rope-pushdown"),
        "single-leg leg extension" to Link("machine-leg-extension", same = false),
        "single-leg lying leg curl" to Link("lying-leg-curl", same = false),
        "standing calf raise" to Link("standing-calf-raise-machine"),
        "t-bar row" to Link("landmine-t-bar-rows")
    )

    internal val linkedIds: Set<String> get() = links.values.map { it.id }.toSet()

    fun parse(table: String): List<CatalogExercise> = table.lineSequence()
        .filter { it.isNotBlank() }
        .map { line ->
            val (id, name, group, kind) = line.trimEnd('\r').split('\t')
            CatalogExercise(id, name, group, kind.toInt())
        }
        .toList()

    fun plan(existing: List<GymExercise>, catalog: List<CatalogExercise>, now: Long): CatalogPlan {
        val byId = catalog.associateBy { it.id }
        val byName = catalog.associateBy { it.name.lowercase() }
        val covered = mutableSetOf<String>()

        val updates = existing.mapNotNull { exercise ->
            val key = exercise.name.trim().lowercase()
            val link = links[key]
            val entry = byName[key] ?: link?.let { byId[it.id] } ?: return@mapNotNull null
            if (byName[key] != null || link?.same == true) covered += entry.id
            exercise.copy(
                catalogId = entry.id,
                muscleGroup = exercise.muscleGroup ?: entry.muscleGroup,
                updatedAt = now
            )
        }
        val inserts = catalog.filter { it.id !in covered }.map {
            GymExercise(
                name = it.name, muscleGroup = it.muscleGroup, kind = it.kind,
                catalogId = it.id, builtIn = true, createdAt = now, updatedAt = now
            )
        }
        return CatalogPlan(updates, inserts)
    }

    /** Läuft bei jedem App-Start, ändert aber nur etwas, solange der Katalog noch fehlt (auch nach einem alten Backup). */
    suspend fun seed(context: Context) = withContext(Dispatchers.IO) {
        val dao = DatabaseProvider.getDatabase(context).gymDao()
        if (dao.countCatalogExercises() > 0) return@withContext
        val table = context.assets.open("$FOLDER/forge-exercises.tsv").use { it.readBytes().decodeToString() }
        dao.addCatalog(parse(table), System.currentTimeMillis())
    }
}
