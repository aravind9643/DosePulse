package io.aravind9643.medtrack.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["medicationId", "dateEpochDay", "timeSlot"], unique = true),
        Index(value = ["dateEpochDay"])
    ]
)
data class DoseLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val medicationId: Long,
    val dateEpochDay: Long,
    val timeSlot: String,
    val status: String,
    val loggedAtEpochMillis: Long,
    val note: String = ""
)
