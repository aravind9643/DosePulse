package io.aravind9643.medtrack.app

import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.AdherenceSummary
import io.aravind9643.medtrack.data.model.DayStripStatus
import io.aravind9643.medtrack.data.model.InsightsPeriod
import io.aravind9643.medtrack.data.model.PrnMedicationStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.data.model.isLowStock
import io.aravind9643.medtrack.data.prefs.UserPreferences
import io.aravind9643.medtrack.data.repository.AdherenceCalculator
import io.aravind9643.medtrack.ui.components.clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

data class UiEvent(
    val message: String,
    val undoAction: (() -> Unit)? = null
)

data class MedTrackUiState(
    val isLoaded: Boolean = false,
    val now: LocalDateTime = LocalDateTime.now(),
    val selectedDate: LocalDate = now.toLocalDate(),
    val insightsPeriod: InsightsPeriod = InsightsPeriod.MONTH,
    val medications: List<MedicationEntity> = emptyList(),
    val allLogs: List<DoseLogEntity> = emptyList(),
    val selectedDaySchedule: List<ScheduledDoseItem> = emptyList(),
    val prnStatuses: List<PrnMedicationStatus> = emptyList(),
    val week: List<DayStripStatus> = emptyList(),
    val adherenceSummary: AdherenceSummary = AdherenceSummary(
        periodDays = 30,
        takenCount = 0,
        skippedCount = 0,
        missedCount = 0,
        totalScheduled = 0,
        currentStreakDays = 0,
        bestStreakDays = 0,
        dailyPoints = emptyList(),
        perMedication = emptyList()
    ),
    val preferences: UserPreferences = UserPreferences()
) {
    val today: LocalDate get() = now.toLocalDate()
    val lowStockCount: Int get() = medications.count { !it.isPaused && it.isLowStock }

    companion object {
        /** Pure derivation of everything on screen from stored data, the clock and the user's selections. */
        fun build(
            medications: List<MedicationEntity>,
            logs: List<DoseLogEntity>,
            preferences: UserPreferences,
            now: LocalDateTime,
            selectedDate: LocalDate = now.toLocalDate(),
            period: InsightsPeriod = InsightsPeriod.MONTH,
            firstDayOfWeek: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        ): MedTrackUiState = MedTrackUiState(
            isLoaded = true,
            now = now,
            selectedDate = selectedDate,
            insightsPeriod = period,
            medications = medications,
            allLogs = logs,
            selectedDaySchedule = AdherenceCalculator.buildScheduleForDate(selectedDate, medications, logs),
            prnStatuses = AdherenceCalculator.buildPrnStatusesForDate(
                date = selectedDate,
                medications = medications,
                logs = logs,
                nowMillis = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            ),
            week = AdherenceCalculator.buildDayStripStatuses(
                centerDate = selectedDate.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)),
                medications = medications,
                logs = logs,
                daysBefore = 0,
                daysAfter = 6
            ),
            adherenceSummary = AdherenceCalculator.calculateSummary(
                today = now.toLocalDate(),
                periodDays = period.days,
                medications = medications,
                logs = logs,
                now = now.toLocalTime()
            ),
            preferences = preferences
        )
    }
}
