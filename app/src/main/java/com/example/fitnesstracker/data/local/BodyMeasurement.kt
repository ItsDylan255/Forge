package com.example.fitnesstracker.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Körpermaße eines Tages in cm (null = an dem Tag nicht gemessen). Ein Eintrag pro Tag, damit
 * Fotos vom selben Tag dieselben Werte zeigen und sich der Verlauf je Maß direkt ablesen lässt.
 */
@Entity(
    tableName = "body_measurement",
    indices = [Index(value = ["dateEpochDay"], unique = true)]
)
data class BodyMeasurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val waistCm: Double? = null,
    val neckCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
    val hipCm: Double? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface BodyMeasurementDao {

    /** Älteste zuerst. */
    @Query("SELECT * FROM body_measurement ORDER BY dateEpochDay ASC")
    fun observeAll(): Flow<List<BodyMeasurement>>

    @Query("SELECT * FROM body_measurement WHERE dateEpochDay = :day LIMIT 1")
    suspend fun getForDate(day: Long): BodyMeasurement?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(measurement: BodyMeasurement): Long

    @Query("DELETE FROM body_measurement WHERE dateEpochDay = :day")
    suspend fun deleteForDate(day: Long)
}
