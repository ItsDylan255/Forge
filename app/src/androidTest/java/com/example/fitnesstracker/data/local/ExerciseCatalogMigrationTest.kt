package com.example.fitnesstracker.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseCatalogMigrationTest {

    private val dbName = "migration-test-20"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate19To20KeepsOwnExercises() {
        helper.createDatabase(dbName, 19).apply {
            execSQL("INSERT INTO gym_exercise (id, name, muscleGroup, kind, createdAt, updatedAt) VALUES (7, 'Lat Pulldown', NULL, 0, 1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 20, true, *ALL_MIGRATIONS)
        db.query("SELECT name, catalogId, builtIn FROM gym_exercise WHERE id = 7").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Lat Pulldown", c.getString(0))
            assertTrue(c.isNull(1))
            assertEquals(0, c.getInt(2))
        }
    }
}
