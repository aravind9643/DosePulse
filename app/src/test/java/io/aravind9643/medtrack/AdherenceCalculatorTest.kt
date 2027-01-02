package io.aravind9643.medtrack

import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.MealTiming
import io.aravind9643.medtrack.data.model.daysOfSupply
import io.aravind9643.medtrack.data.repository.AdherenceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AdherenceCalculatorTest {

    private fun med(
        id: Long,
        name: String,
        timesCsv: String,
        daysCsv: String = "1,2,3,4,5,6,7",
        paused: Boolean = false,
        isPrn: Boolean = false,
        maxDaily: Int = 0,
        minHours: Int = 0
    ) = MedicationEntity(
        id = id,
        name = name,
        strength = "500",
        unit = "mg",
        form = "TABLET",
        doseQuantity = 1.0,
        colorArgb = 0xFF006A67L,
        mealTiming = "ANYTIME",
        timesCsv = timesCsv,
        daysOfWeekCsv = daysCsv,
        isPaused = paused,
        isPrn = isPrn,
        maxDailyDoses = maxDaily,
        minHoursBetweenDoses = minHours
    )

    @Test
    fun buildSchedule_filtersPausedAndPrnAndRespectsDays() {
        val monday = LocalDate.of(2026, 12, 28) // Monday = day 1
        val medications = listOf(
            med(1L, "Daily Med", "08:00,20:00", "1,2,3,4,5,6,7"),
            med(2L, "Weekend Med", "09:00", "6,7"),
            med(3L, "Paused Med", "10:00", "1,2,3,4,5,6,7", paused = true),
            med(4L, "PRN Med", "", "", isPrn = true)
        )
        val schedule = AdherenceCalculator.buildScheduleForDate(monday, medications, emptyList())
        assertEquals(2, schedule.size)
        assertEquals("08:00", schedule[0].timeSlot)
        assertEquals("20:00", schedule[1].timeSlot)
    }

    @Test
    fun calculateSummary_computesRateAndStreakExcludingPrn() {
        val today = LocalDate.of(2026, 12, 28)
        val meds = listOf(
            med(1L, "Scheduled Med", "08:00"),
            med(2L, "Rescue Med", "", "", isPrn = true)
        )
        val logs = listOf(
            DoseLogEntity(1, 1L, today.toEpochDay(), "08:00", DoseStatus.TAKEN.name, 100L),
            DoseLogEntity(2, 1L, today.minusDays(1).toEpochDay(), "08:00", DoseStatus.TAKEN.name, 100L),
            DoseLogEntity(3, 1L, today.minusDays(2).toEpochDay(), "08:00", DoseStatus.TAKEN.name, 100L),
            DoseLogEntity(4, 1L, today.minusDays(3).toEpochDay(), "08:00", DoseStatus.SKIPPED.name, 100L)
        )
        val summary = AdherenceCalculator.calculateSummary(today, periodDays = 4, meds, logs)
        assertEquals(4, summary.totalScheduled)
        assertEquals(3, summary.takenCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(0, summary.missedCount)
        assertEquals(75, summary.adherencePercent)
        assertEquals(3, summary.currentStreakDays)
        assertTrue(summary.bestStreakDays >= 3)
    }

    @Test
    fun buildPrnStatuses_tracksDailyLimitAndCooldown() {
        val today = LocalDate.of(2026, 12, 28)
        val baseMillis = 1_000_000_000L
        val meds = listOf(
            med(10L, "PRN Relief", "", "", isPrn = true, maxDaily = 2, minHours = 6)
        )
        val logs = listOf(
            DoseLogEntity(1, 10L, today.toEpochDay(), "PRN 08:00:00", DoseStatus.TAKEN.name, baseMillis)
        )

        val duringCooldown = AdherenceCalculator.buildPrnStatusesForDate(
            today,
            meds,
            logs,
            nowMillis = baseMillis + 2 * 3_600_000L
        ).single()
        assertEquals(1, duringCooldown.takenTodayCount)
        assertTrue(duringCooldown.isOnCooldown)
        assertFalse(duringCooldown.isLimitReached)

        val logsAtLimit = logs + DoseLogEntity(
            2, 10L, today.toEpochDay(), "PRN 15:00:00", DoseStatus.TAKEN.name, baseMillis + 7 * 3_600_000L
        )
        val afterLimit = AdherenceCalculator.buildPrnStatusesForDate(
            today,
            meds,
            logsAtLimit,
            nowMillis = baseMillis + 20 * 3_600_000L
        ).single()
        assertEquals(2, afterLimit.takenTodayCount)
        assertFalse(afterLimit.isOnCooldown)
        assertTrue(afterLimit.isLimitReached)
    }

    @Test
    fun calculateSummary_handlesEmptyMedicationsGracefully() {
        val summary = AdherenceCalculator.calculateSummary(
            LocalDate.of(2026, 12, 28),
            periodDays = 7,
            emptyList(),
            emptyList()
        )
        assertEquals(0, summary.totalScheduled)
        assertEquals(0, summary.adherencePercent)
        assertEquals(0, summary.currentStreakDays)
    }

    @Test
    fun calculateSummary_ignoresDaysBeforeTheMedicineWasAdded() {
        val today = LocalDate.of(2026, 12, 28)
        val meds = listOf(med(1L, "New", "08:00").copy(createdAtEpochDay = today.toEpochDay()))
        val logs = listOf(DoseLogEntity(1, 1L, today.toEpochDay(), "08:00", DoseStatus.TAKEN.name, 100L))
        val summary = AdherenceCalculator.calculateSummary(today, 30, meds, logs)
        assertEquals(1, summary.totalScheduled)
        assertEquals(100, summary.adherencePercent)
        assertEquals(30, summary.dailyPoints.size)
    }

    @Test
    fun calculateSummary_doesNotCountDosesThatAreNotDueYetAsMissed() {
        val today = LocalDate.of(2026, 12, 28)
        val meds = listOf(med(1L, "Twice", "08:00,20:00"))
        val summary = AdherenceCalculator.calculateSummary(today, 1, meds, emptyList(), LocalTime.of(12, 0))
        assertEquals(1, summary.totalScheduled)
        assertEquals(1, summary.missedCount)
    }

    @Test
    fun daysOfSupply_accountsForDoseSizeAndDays() {
        val daily = med(1L, "Daily", "08:00,20:00").copy(doseQuantity = 2.0, stockCount = 20)
        assertEquals(5, daysOfSupply(daily))
        assertEquals(35, daysOfSupply(med(2L, "Weekend", "08:00", "6,7").copy(stockCount = 10)))
        assertEquals(null, daysOfSupply(med(3L, "PRN", "", "", isPrn = true)))
    }
}
