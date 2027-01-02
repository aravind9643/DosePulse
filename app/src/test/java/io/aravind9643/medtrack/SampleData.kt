package io.aravind9643.medtrack

import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.prefs.UserPreferences
import io.aravind9643.medtrack.data.repository.AdherenceCalculator
import io.aravind9643.medtrack.viewmodel.MedTrackUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** A realistic household of medicines on a fixed Thursday afternoon. */
object SampleData {
    val now: LocalDateTime = LocalDateTime.of(2026, 12, 31, 13, 45)
    val today: LocalDate = now.toLocalDate()
    private val added = today.minusDays(75).toEpochDay()
    private const val DAILY = "1,2,3,4,5,6,7"

    val meds = listOf(
        MedicationEntity(1, "Metformin", "500", "mg", "TABLET", 1.0, 0xFF2F6FED, "WITH_MEAL", "", "08:00,13:00,20:00", DAILY, stockCount = 64, createdAtEpochDay = added),
        MedicationEntity(2, "Vitamin D3", "1000", "IU", "CAPSULE", 1.0, 0xFFF2B705, "WITH_MEAL", "", "08:00", DAILY, stockCount = 41, createdAtEpochDay = added, expiryDateEpochDay = today.plusDays(200).toEpochDay()),
        MedicationEntity(3, "Omega-3", "", "mg", "CAPSULE", 2.0, 0xFFE8590C, "AFTER_MEAL", "Take with a full glass of water", "13:00", DAILY, stockCount = 6, createdAtEpochDay = added, prescriberNotes = "Main Street Pharmacy"),
        MedicationEntity(4, "Atorvastatin", "20", "mg", "TABLET", 1.0, 0xFFD6336C, "ANYTIME", "", "21:30", DAILY, stockCount = 22, createdAtEpochDay = added),
        MedicationEntity(5, "Salbutamol", "100", "mcg", "INHALER", 2.0, 0xFF0C8599, "ANYTIME", "", "", "", trackInventory = false, createdAtEpochDay = added, isPrn = true, maxDailyDoses = 4, minHoursBetweenDoses = 4),
        MedicationEntity(6, "Amoxicillin", "250", "mg", "LIQUID", 5.0, 0xFF7A4FD0, "ANYTIME", "", "09:00", DAILY, trackInventory = false, isPaused = true, createdAtEpochDay = added)
    )

    private fun log(id: Long, med: Long, date: LocalDate, slot: String, status: String, hour: Int, minute: Int, note: String = "") = DoseLogEntity(
        id, med, date.toEpochDay(), slot, status,
        date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), note
    )

    val logs: List<DoseLogEntity> = buildList {
        var id = 1L
        for (back in 1L..75L) {
            val date = today.minusDays(back)
            AdherenceCalculator.buildScheduleForDate(date, meds, emptyList()).forEach { dose ->
                val h = dose.scheduledTime.hour
                val missed = (back % 9 == 4L && h >= 20) || back == 17L || (back % 13 == 6L && h == 13)
                if (!missed) {
                    val skipped = back % 21 == 5L && dose.medication.id == 3L
                    add(log(id++, dose.medication.id, date, dose.timeSlot, if (skipped) "SKIPPED" else "TAKEN", h, dose.scheduledTime.minute + 6, if (back == 1L && h == 21) "Slight headache" else ""))
                }
            }
        }
        add(log(id++, 1, today, "08:00", "TAKEN", 8, 4))
        add(log(id++, 2, today, "08:00", "TAKEN", 8, 4))
        add(log(id, 5, today, "PRN 11:20:00", "TAKEN", 11, 20))
    }

    fun state(
        medications: List<MedicationEntity> = meds,
        doseLogs: List<DoseLogEntity> = logs,
        date: LocalDate = today,
        at: LocalDateTime = now
    ) = MedTrackUiState.build(
        medications, doseLogs,
        UserPreferences(userName = "Asha", hasCompletedOnboarding = true),
        at, date, firstDayOfWeek = DayOfWeek.MONDAY
    )
}
