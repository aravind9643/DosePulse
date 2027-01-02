package io.aravind9643.medtrack.data.model

import androidx.compose.ui.graphics.Color
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.data.local.MedicationEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

enum class MedicationForm(val label: String, val defaultUnit: String, val iconRes: Int) {
    TABLET("Tablet", "mg", R.drawable.ic_pill),
    CAPSULE("Capsule", "mg", R.drawable.ic_capsule),
    LIQUID("Liquid", "mL", R.drawable.ic_liquid),
    INJECTION("Injection", "units", R.drawable.ic_injection),
    DROPS("Drops", "drops", R.drawable.ic_drops),
    INHALER("Inhaler", "puffs", R.drawable.ic_inhaler),
    OTHER("Other", "dose", R.drawable.ic_medication)
}

enum class MealTiming(val label: String, val shortLabel: String) {
    ANYTIME("Anytime", "Anytime"),
    BEFORE_MEAL("Before meal", "Before food"),
    WITH_MEAL("With meal", "With food"),
    AFTER_MEAL("After meal", "After food")
}

enum class DoseStatus(val label: String) {
    UPCOMING("Upcoming"),
    TAKEN("Taken"),
    SKIPPED("Skipped")
}

enum class TimeOfDayBucket(val label: String, val iconRes: Int) {
    MORNING("Morning", R.drawable.ic_wb_sunny),
    AFTERNOON("Afternoon", R.drawable.ic_light_mode),
    EVENING("Evening", R.drawable.ic_wb_twilight),
    BEDTIME("Bedtime", R.drawable.ic_bedtime);

    companion object {
        fun fromTime(time: LocalTime): TimeOfDayBucket {
            val hour = time.hour
            return when {
                hour in 4..11 -> MORNING
                hour in 12..16 -> AFTERNOON
                hour in 17..20 -> EVENING
                else -> BEDTIME
            }
        }
    }
}

enum class InsightsPeriod(val label: String, val days: Int) {
    WEEK("7 days", 7),
    MONTH("30 days", 30),
    QUARTER("90 days", 90)
}

object MedicationPalette {
    val swatches: List<Long> = listOf(
        0xFF2F6FEDL, // Blue
        0xFFE8590CL, // Orange
        0xFFD6336CL, // Rose
        0xFF0C8599L, // Teal
        0xFFF2B705L, // Yellow
        0xFF7A4FD0L, // Violet
        0xFF2B8A3EL, // Green
        0xFF8A93A6L  // Grey
    )

    val names: List<String> = listOf("Blue", "Orange", "Rose", "Teal", "Yellow", "Violet", "Green", "Grey")

    /** The least-used swatch, so a new medicine starts out easy to tell apart from the others. */
    fun suggest(inUse: List<Long>): Long = swatches.minBy { swatch -> inUse.count { it == swatch } }

    fun color(argb: Long): Color = Color(argb)
}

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

fun formatTime12h(time: LocalTime): String {
    val hour12 = when {
        time.hour == 0 -> 12
        time.hour > 12 -> time.hour - 12
        else -> time.hour
    }
    val amPm = if (time.hour < 12) "AM" else "PM"
    return "%d:%02d %s".format(hour12, time.minute, amPm)
}

fun formatClock(time: LocalTime, is24Hour: Boolean): String =
    if (is24Hour) "%02d:%02d".format(time.hour, time.minute) else formatTime12h(time)

/** "2 h 10 min", "45 min". */
fun formatDuration(totalMinutes: Long): String {
    val minutes = totalMinutes.coerceAtLeast(1)
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> "$m min"
        m == 0L -> "$h h"
        else -> "$h h $m min"
    }
}

/** How many whole days the current stock covers, or null when that can't be known. */
fun daysOfSupply(med: MedicationEntity): Int? {
    if (!med.trackInventory || med.isPrn) return null
    val dosesPerWeek = parseTimesCsv(med.timesCsv).size * parseDaysCsv(med.daysOfWeekCsv).size
    if (dosesPerWeek == 0) return null
    val unitsPerWeek = dosesPerWeek * ceil(med.doseQuantity).toInt().coerceAtLeast(1)
    return med.stockCount * 7 / unitsPerWeek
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
    return formatTime12h(time)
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
