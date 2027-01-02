package io.aravind9643.medtrack.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.aravind9643.medtrack.data.model.MealTiming

@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val strength: String,
    val unit: String,
    val form: String,
    val doseQuantity: Double = 1.0,
    val colorArgb: Long,
    val mealTiming: String,
    val instructions: String = "",
    val timesCsv: String,
    val daysOfWeekCsv: String,
    val remindersEnabled: Boolean = true,
    val trackInventory: Boolean = true,
    val stockCount: Int = 30,
    val refillThreshold: Int = 7,
    val isPaused: Boolean = false,
    val createdAtEpochDay: Long = 0L,
    val isPrn: Boolean = false,
    val maxDailyDoses: Int = 0,
    val minHoursBetweenDoses: Int = 0,
    val expiryDateEpochDay: Long? = null,
    val prescriberNotes: String = ""
)
