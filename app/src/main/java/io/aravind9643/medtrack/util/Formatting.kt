package io.aravind9643.medtrack.util

import io.aravind9643.core.format.formatClock
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.feature.today.components.WeekDays
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun formatDaysSummary(days: List<Int>): String {
    if (days.size >= 7) return "Every day"
    val sorted = days.distinct().sorted()
    if (sorted == listOf(1, 2, 3, 4, 5)) return "Weekdays"
    if (sorted == listOf(6, 7)) return "Weekends"
    return sorted.mapNotNull { value ->
        runCatching { DayOfWeek.of(value) }.getOrNull()
    }.joinToString(", ") { day ->
        day.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
    }.ifEmpty { "No days set" }
}

fun parseTimesCsv(csv: String): List<LocalTime> =
    csv.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { raw ->
            runCatching { LocalTime.parse(raw) }.getOrNull()
        }
        .distinct()
        .sorted()

fun formatTimesCsv(times: List<LocalTime>): String =
    times.distinct().sorted().joinToString(",") {
        "%02d:%02d".format(it.hour, it.minute)
    }

fun parseDaysCsv(csv: String): List<Int> =
    csv.split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..7 }
        .distinct()
        .sorted()

fun formatDaysCsv(days: List<Int>): String =
    days.distinct().filter { it in 1..7 }.sorted().joinToString(",")

fun formatDoseQuantity(quantity: Double, form: MedicationForm): String {
    val qtyText = if (quantity % 1.0 == 0.0) quantity.toInt().toString() else quantity.toString()
    val unitLabel = when (form) {
        MedicationForm.TABLET -> if (quantity == 1.0) "tablet" else "tablets"
        MedicationForm.CAPSULE -> if (quantity == 1.0) "capsule" else "capsules"
        MedicationForm.LIQUID -> "mL"
        MedicationForm.INJECTION -> if (quantity == 1.0) "injection" else "injections"
        MedicationForm.DROPS -> if (quantity == 1.0) "drop" else "drops"
        MedicationForm.INHALER -> if (quantity == 1.0) "puff" else "puffs"
        MedicationForm.OTHER -> if (quantity == 1.0) "dose" else "doses"
    }
    return "$qtyText $unitLabel"
}

fun formatExpiryLabel(expiryEpochDay: Long?, today: LocalDate = LocalDate.now()): String? {
    if (expiryEpochDay == null) return null
    val date = LocalDate.ofEpochDay(expiryEpochDay)
    val formatted = date.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    val daysUntil = expiryEpochDay - today.toEpochDay()
    return when {
        daysUntil < 0 -> "Expired $formatted"
        daysUntil == 0L -> "Expires today"
        daysUntil <= 30 -> "Expires in ${daysUntil}d ($formatted)"
        else -> "Exp $formatted"
    }
}

fun formatEpochMillisTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val time = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime()
    return formatClock(time.hour, time.minute, is24Hour = false)
}

fun formatCooldownRemaining(nextAllowedMillis: Long, nowMillis: Long): String {
    val remainingMinutes = ((nextAllowedMillis - nowMillis) / 60_000L).coerceAtLeast(1L)
    val hours = remainingMinutes / 60L
    val mins = remainingMinutes % 60L
    return when {
        hours > 0 && mins > 0 -> "Wait ${hours}h ${mins}m"
        hours > 0 -> "Wait ${hours}h"
        else -> "Wait ${mins}m"
    }
}

fun escapeCsvField(value: String): String {
    val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
    val escaped = value.replace("\"", "\"\"")
    return if (needsQuotes) "\"$escaped\"" else escaped
}
