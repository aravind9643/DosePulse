package io.aravind9643.medtrack.data.repository

import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.AdherenceSummary
import io.aravind9643.medtrack.data.model.DailyAdherencePoint
import io.aravind9643.medtrack.data.model.DayStripStatus
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.MedicationAdherenceStat
import io.aravind9643.medtrack.data.model.PrnMedicationStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.data.model.TimeOfDayBucket
import io.aravind9643.medtrack.data.model.TimeOfDayStat
import io.aravind9643.medtrack.data.model.parseDaysCsv
import io.aravind9643.medtrack.data.model.parseTimesCsv
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

object AdherenceCalculator {

    fun buildScheduleForDate(
        date: LocalDate,
        medications: List<MedicationEntity>,
        logs: List<DoseLogEntity>
    ): List<ScheduledDoseItem> {
        val dayValue = date.dayOfWeek.value
        val epochDay = date.toEpochDay()
        val logsByKey = logs
            .filter { it.dateEpochDay == epochDay }
            .associateBy { "${it.medicationId}|${it.timeSlot}" }

        return medications
            .filter { !it.isPaused && !it.isPrn }
            .filter { dayValue in parseDaysCsv(it.daysOfWeekCsv) }
            .flatMap { med ->
                parseTimesCsv(med.timesCsv).mapNotNull { time ->
                    val slot = "%02d:%02d".format(time.hour, time.minute)
                    val log = logsByKey["${med.id}|$slot"]
                    // Days before the medicine was added were never scheduled, so they can't be missed.
                    if (log == null && epochDay < med.createdAtEpochDay) return@mapNotNull null
                    val status = log?.let {
                        runCatching { DoseStatus.valueOf(it.status) }.getOrNull()
                    } ?: DoseStatus.UPCOMING
                    ScheduledDoseItem(
                        id = "${med.id}_${epochDay}_$slot",
                        medication = med,
                        date = date,
                        scheduledTime = time,
                        timeSlot = slot,
                        bucket = TimeOfDayBucket.fromTime(time),
                        status = status,
                        log = log
                    )
                }
            }
            .sortedWith(compareBy({ it.scheduledTime }, { it.medication.name.lowercase() }))
    }

    fun buildPrnStatusesForDate(
        date: LocalDate,
        medications: List<MedicationEntity>,
        logs: List<DoseLogEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<PrnMedicationStatus> {
        val epochDay = date.toEpochDay()
        return medications
            .filter { !it.isPaused && it.isPrn }
            .sortedBy { it.name.lowercase() }
            .map { med ->
                val medLogsAll = logs.filter { it.medicationId == med.id && it.status == DoseStatus.TAKEN.name }
                val todayLogs = medLogsAll
                    .filter { it.dateEpochDay == epochDay }
                    .sortedByDescending { it.loggedAtEpochMillis }
                val lastTakenMillis = medLogsAll.maxOfOrNull { it.loggedAtEpochMillis }
                val nextAllowed = if (med.minHoursBetweenDoses > 0 && lastTakenMillis != null) {
                    lastTakenMillis + med.minHoursBetweenDoses * 3_600_000L
                } else null
                val onCooldown = nextAllowed != null && nowMillis < nextAllowed
                val limitReached = med.maxDailyDoses > 0 && todayLogs.size >= med.maxDailyDoses
                PrnMedicationStatus(
                    medication = med,
                    takenTodayCount = todayLogs.size,
                    lastTakenMillis = lastTakenMillis,
                    nextAllowedMillis = nextAllowed,
                    isLimitReached = limitReached,
                    isOnCooldown = onCooldown,
                    todayLogs = todayLogs
                )
            }
    }

    fun buildDayStripStatuses(
        centerDate: LocalDate,
        medications: List<MedicationEntity>,
        logs: List<DoseLogEntity>,
        daysBefore: Int = 3,
        daysAfter: Int = 3
    ): List<DayStripStatus> {
        val range = (-daysBefore..daysAfter).map { centerDate.plusDays(it.toLong()) }
        return range.map { day ->
            val scheduled = buildScheduleForDate(day, medications, logs)
            val taken = scheduled.count { it.status == DoseStatus.TAKEN }
            DayStripStatus(
                date = day,
                takenCount = taken,
                totalCount = scheduled.size
            )
        }
    }

    fun calculateSummary(
        today: LocalDate,
        periodDays: Int,
        medications: List<MedicationEntity>,
        logs: List<DoseLogEntity>,
        now: LocalTime = LocalTime.MAX
    ): AdherenceSummary {
        val scheduledMeds = medications.filter { !it.isPaused && !it.isPrn }
        val startDate = today.minusDays((periodDays - 1).toLong())
        val perMedTaken = mutableMapOf<Long, Int>()
        val perMedSkipped = mutableMapOf<Long, Int>()
        val perMedTotal = mutableMapOf<Long, Int>()

        val bucketTaken = mutableMapOf<TimeOfDayBucket, Int>()
        val bucketTotal = mutableMapOf<TimeOfDayBucket, Int>()

        var totalScheduled = 0
        var totalTaken = 0
        var totalSkipped = 0

        val allDailyPoints = mutableListOf<DailyAdherencePoint>()
        var currentRun = 0
        var bestStreak = 0

        var cursor = startDate
        while (!cursor.isAfter(today)) {
            val isToday = cursor == today
            val scheduled = buildScheduleForDate(cursor, scheduledMeds, logs)
                // A dose that isn't due yet is neither taken nor missed.
                .filterNot { isToday && it.status == DoseStatus.UPCOMING && it.scheduledTime.isAfter(now) }
            val dayTaken = scheduled.count { it.status == DoseStatus.TAKEN }
            val daySkipped = scheduled.count { it.status == DoseStatus.SKIPPED }
            val dayTotal = scheduled.size

            totalScheduled += dayTotal
            totalTaken += dayTaken
            totalSkipped += daySkipped

            scheduled.forEach { item ->
                val medId = item.medication.id
                perMedTotal[medId] = (perMedTotal[medId] ?: 0) + 1
                bucketTotal[item.bucket] = (bucketTotal[item.bucket] ?: 0) + 1
                if (item.status == DoseStatus.TAKEN) {
                    bucketTaken[item.bucket] = (bucketTaken[item.bucket] ?: 0) + 1
                }
                if (item.status == DoseStatus.TAKEN) {
                    perMedTaken[medId] = (perMedTaken[medId] ?: 0) + 1
                } else if (item.status == DoseStatus.SKIPPED) {
                    perMedSkipped[medId] = (perMedSkipped[medId] ?: 0) + 1
                }
            }

            if (dayTotal > 0 && dayTaken >= dayTotal) {
                currentRun += 1
                if (currentRun > bestStreak) bestStreak = currentRun
            } else if (dayTotal > 0 && cursor.isBefore(today)) {
                currentRun = 0
            }

            val label = if (periodDays <= 7) {
                cursor.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(1)
            } else {
                cursor.dayOfMonth.toString()
            }
            allDailyPoints.add(
                DailyAdherencePoint(
                    date = cursor,
                    label = label,
                    taken = dayTaken,
                    total = dayTotal
                )
            )
            cursor = cursor.plusDays(1)
        }

        var backwardStreak = 0
        val todayScheduled = buildScheduleForDate(today, scheduledMeds, logs)
        val todayComplete = todayScheduled.isNotEmpty() &&
            todayScheduled.all { it.status == DoseStatus.TAKEN }
        var streakCursor = if (todayComplete) today else today.minusDays(1)
        var guard = 0
        while (guard < 365) {
            val dayItems = buildScheduleForDate(streakCursor, scheduledMeds, logs)
            if (dayItems.isEmpty()) {
                streakCursor = streakCursor.minusDays(1)
                guard += 1
                continue
            }
            if (dayItems.all { it.status == DoseStatus.TAKEN }) {
                backwardStreak += 1
                streakCursor = streakCursor.minusDays(1)
                guard += 1
            } else {
                break
            }
        }

        val effectiveBest = maxOf(bestStreak, backwardStreak)
        val missed = (totalScheduled - totalTaken - totalSkipped).coerceAtLeast(0)

        val perMedicationStats = scheduledMeds.map { med ->
            MedicationAdherenceStat(
                medication = med,
                taken = perMedTaken[med.id] ?: 0,
                skipped = perMedSkipped[med.id] ?: 0,
                total = perMedTotal[med.id] ?: 0
            )
        }.sortedByDescending { it.ratePercent }

        return AdherenceSummary(
            periodDays = periodDays,
            takenCount = totalTaken,
            skippedCount = totalSkipped,
            missedCount = missed,
            totalScheduled = totalScheduled,
            currentStreakDays = backwardStreak,
            bestStreakDays = effectiveBest,
            dailyPoints = allDailyPoints,
            perMedication = perMedicationStats,
            perTimeOfDay = TimeOfDayBucket.entries.mapNotNull { bucket ->
                bucketTotal[bucket]?.let { TimeOfDayStat(bucket, bucketTaken[bucket] ?: 0, it) }
            }
        )
    }
}
