package io.aravind9643.medtrack.data.model

import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.feature.today.components.Doses
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class ScheduledDoseItem(
    val id: String,
    val medication: MedicationEntity,
    val date: LocalDate,
    val scheduledTime: LocalTime,
    val timeSlot: String,
    val bucket: TimeOfDayBucket,
    val status: DoseStatus,
    val log: DoseLogEntity?
) {
    val isLowStock: Boolean
        get() = medication.isLowStock

    /** Due and not yet logged. */
    fun isDue(now: LocalDateTime): Boolean =
        status == DoseStatus.UPCOMING && !date.atTime(scheduledTime).isAfter(now)
}

/** Doses that share a time, and so are normally taken together. */
data class DoseSlot(val time: LocalTime, val doses: List<ScheduledDoseItem>) {
    val open: List<ScheduledDoseItem> get() = doses.filter { it.status == DoseStatus.UPCOMING }
}

fun List<ScheduledDoseItem>.toSlots(): List<DoseSlot> =
    groupBy { it.scheduledTime }.toSortedMap().map { (time, doses) -> DoseSlot(time, doses) }

val MedicationEntity.isLowStock: Boolean
    get() = trackInventory && stockCount <= refillThreshold

data class PrnMedicationStatus(
    val medication: MedicationEntity,
    val takenTodayCount: Int,
    val lastTakenMillis: Long?,
    val nextAllowedMillis: Long?,
    val isLimitReached: Boolean,
    val isOnCooldown: Boolean,
    val todayLogs: List<DoseLogEntity>
) {
    val isLowStock: Boolean
        get() = medication.isLowStock
}

data class DailyAdherencePoint(
    val date: LocalDate,
    val label: String,
    val taken: Int,
    val total: Int
) {
    val ratio: Float get() = if (total == 0) 0f else taken.toFloat() / total.toFloat()
}

data class MedicationAdherenceStat(
    val medication: MedicationEntity,
    val taken: Int,
    val skipped: Int,
    val total: Int
) {
    val ratePercent: Int
        get() = if (total == 0) 100 else ((taken.toFloat() / total.toFloat()) * 100f).toInt()
}

data class TimeOfDayStat(
    val bucket: TimeOfDayBucket,
    val taken: Int,
    val total: Int
)

data class AdherenceSummary(
    val periodDays: Int,
    val takenCount: Int,
    val skippedCount: Int,
    val missedCount: Int,
    val totalScheduled: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val dailyPoints: List<DailyAdherencePoint>,
    val perMedication: List<MedicationAdherenceStat>,
    val perTimeOfDay: List<TimeOfDayStat> = emptyList()
) {
    val adherenceRatio: Float
        get() = if (totalScheduled == 0) 0f else takenCount.toFloat() / totalScheduled.toFloat()

    val adherencePercent: Int
        get() = (adherenceRatio * 100f).toInt()
}

data class DayStripStatus(
    val date: LocalDate,
    val takenCount: Int,
    val totalCount: Int
) {
    val isComplete: Boolean get() = totalCount > 0 && takenCount >= totalCount
    val hasPartial: Boolean get() = totalCount > 0 && takenCount in 1 until totalCount
}

data class LowStockAlert(
    val medicationId: Long,
    val medicationName: String,
    val stockCount: Int
)
