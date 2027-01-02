package io.aravind9643.medtrack.data.model

import androidx.compose.ui.graphics.Color
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.util.parseDaysCsv
import io.aravind9643.medtrack.util.parseTimesCsv
import java.time.LocalTime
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

/** How many whole days the current stock covers, or null when that can't be known. */
fun daysOfSupply(med: MedicationEntity): Int? {
    if (!med.trackInventory || med.isPrn) return null
    val dosesPerWeek = parseTimesCsv(med.timesCsv).size * parseDaysCsv(med.daysOfWeekCsv).size
    if (dosesPerWeek == 0) return null
    val unitsPerWeek = dosesPerWeek * ceil(med.doseQuantity).toInt().coerceAtLeast(1)
    return med.stockCount * 7 / unitsPerWeek
}
