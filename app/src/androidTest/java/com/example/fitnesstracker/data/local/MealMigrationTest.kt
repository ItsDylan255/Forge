package com.example.fitnesstracker.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MealMigrationTest {

    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate18To19LinksIngredientsByNameAndSyncsValues() {
        helper.createDatabase(dbName, 18).apply {
            execSQL("INSERT INTO food_item (id, name, caloriesPer100g, proteinPer100g, carbsPer100g, fatPer100g, createdAt, updatedAt) VALUES (7, 'Haferflocken', 380, 14, 58, 7, 0, 0)")
            execSQL("INSERT INTO meal (id, name, servings, createdAt, updatedAt) VALUES (1, 'Porridge', 1, 0, 0)")
            // Alte Werte (Lebensmittel wurde nach dem Anlegen der Mahlzeit geändert), Name anders geschrieben
            execSQL("INSERT INTO meal_ingredient (mealId, position, name, grams, caloriesPer100g, proteinPer100g, carbsPer100g, fatPer100g) VALUES (1, 0, 'haferflocken', 60, 370, 13.5, 59, 7)")
            // Zutat ohne passendes Lebensmittel bleibt unverändert
            execSQL("INSERT INTO meal_ingredient (mealId, position, name, grams, caloriesPer100g, proteinPer100g, carbsPer100g, fatPer100g) VALUES (1, 1, 'Milch', 200, 64, 3.4, 4.8, 3.6)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 19, true, *ALL_MIGRATIONS)
        db.query("SELECT name, caloriesPer100g, foodItemId FROM meal_ingredient ORDER BY position").use { c ->
            c.moveToFirst()
            assertEquals("Haferflocken", c.getString(0))
            assertEquals(380.0, c.getDouble(1), 0.001)
            assertEquals(7L, c.getLong(2))
            c.moveToNext()
            assertEquals("Milch", c.getString(0))
            assertEquals(64.0, c.getDouble(1), 0.001)
            assert(c.isNull(2))
        }
    }

    @Test
    fun editingFoodUpdatesMealsAndDeletingDetaches() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val foods = db.foodDao()
            val meals = db.mealDao()
            val id = foods.insertFood(FoodItem(name = "Reis", caloriesPer100g = 350.0, proteinPer100g = 7.0, carbsPer100g = 77.0, fatPer100g = 1.0, createdAt = 0, updatedAt = 0))
            meals.saveMeal(
                Meal(name = "Bowl", createdAt = 0, updatedAt = 0),
                listOf(MealIngredient(mealId = 0, position = 0, name = "Reis", grams = 100.0, caloriesPer100g = 350.0, proteinPer100g = 7.0, carbsPer100g = 77.0, fatPer100g = 1.0, foodItemId = id))
            )

            foods.updateFoodAndMeals(foods.getFood(id)!!.copy(name = "Basmati", caloriesPer100g = 360.0))
            val updated = meals.observeIngredients().first().single()
            assertEquals("Basmati", updated.name)
            assertEquals(360.0, updated.caloriesPer100g, 0.001)

            foods.deleteFood(id)
            val detached = meals.observeIngredients().first().single()
            assertEquals("Basmati", detached.name)
            assertNull(detached.foodItemId)
        } finally {
            db.close()
        }
    }
}
