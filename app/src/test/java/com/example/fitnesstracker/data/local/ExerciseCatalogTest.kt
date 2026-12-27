package com.example.fitnesstracker.data.local

import com.example.fitnesstracker.domain.gym.Exercise3dTexts
import com.example.fitnesstracker.domain.gym.ExerciseSearch
import com.example.fitnesstracker.domain.gym.GymInputParser
import com.example.fitnesstracker.domain.gym.MuscleGroups
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogTest {
    private val folder = File("../exercise-player/src/main/assets/${ExerciseCatalogSeeder.FOLDER}")
    private val json = File(folder, "catalog.json").readText()
    private val catalog = ExerciseCatalogSeeder.parse(File(folder, "forge-exercises.tsv").readText())

    private fun own(id: Long, name: String, group: String? = null, kind: Int = 0) =
        GymExercise(id = id, name = name, muscleGroup = group, kind = kind, createdAt = 1, updatedAt = 1)

    private fun values(key: String) =
        Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(json).map { it.groupValues[1] }.toSet()

    @Test
    fun everyCatalogExerciseIsUsable() {
        assertEquals(680, catalog.size)
        assertEquals(680, catalog.map { it.name.lowercase() }.toSet().size)
        catalog.forEach {
            assertTrue(it.name, it.muscleGroup in MuscleGroups.all)
            assertTrue(it.name, it.kind in 0..2)
            assertTrue(it.name, it.name.length <= GymInputParser.MAX_NAME_LENGTH)
            assertTrue(it.id, File(folder, "clips/${it.id}-male.bin").exists())
        }
        assertTrue(values("id").containsAll(catalog.map { it.id }))
    }

    @Test
    fun everyMistakeAndMuscleHasAGermanText() {
        assertEquals(emptySet<String>(), values("label") - Exercise3dTexts.mistakes.keys)
        val muscles = Regex("\"name\"\\s*:\\s*\"([^\"]*)\",\\s*\"share\"").findAll(json).map { it.groupValues[1] }.toSet()
        assertEquals(22, muscles.size)
        assertEquals(emptySet<String>(), muscles - Exercise3dTexts.muscles.keys)
    }

    @Test
    fun linksPointToExistingExercises() {
        assertEquals(emptySet<String>(), ExerciseCatalogSeeder.linkedIds - catalog.map { it.id }.toSet())
    }

    @Test
    fun ownExercisesKeepTheirDataAndGetAGroup() {
        val plan = ExerciseCatalogSeeder.plan(
            listOf(
                own(1, "Lat Pulldown"),
                own(2, "Back Squat", group = "Rücken"),
                own(3, "EZ Curl"),
                own(4, "Assisted Dip", kind = 2),
                own(5, "Meine Spezialübung")
            ),
            catalog, now = 9
        )
        val updated = plan.updates.associateBy { it.id }

        assertEquals(setOf(1L, 2L, 3L, 4L), updated.keys)
        assertEquals("Rücken", updated.getValue(1).muscleGroup)
        // Eine selbst gewählte Gruppe bleibt
        assertEquals("Rücken", updated.getValue(2).muscleGroup)
        assertEquals("barbell-squat", updated.getValue(2).catalogId)
        assertEquals("Bizeps", updated.getValue(3).muscleGroup)
        assertEquals(2, updated.getValue(4).kind)
        assertTrue(updated.values.none { it.builtIn })

        // Gleiche Übungen kommen nicht doppelt, ähnliche schon
        val inserted = plan.inserts.map { it.catalogId }
        assertFalse("lat-pulldown" in inserted)
        assertFalse("barbell-squat" in inserted)
        assertTrue("barbell-curl" in inserted)
        assertEquals(678, inserted.size)
        assertTrue(plan.inserts.all { it.builtIn && it.id == 0L })
    }

    @Test
    fun searchIgnoresOrderAndHyphens() {
        assertTrue(ExerciseSearch.matches("Chest-Supported T-Bar Row", "row t bar"))
        assertTrue(ExerciseSearch.matches("Bench Press", ""))
        assertFalse(ExerciseSearch.matches("Bench Press", "bench row"))
    }
}
