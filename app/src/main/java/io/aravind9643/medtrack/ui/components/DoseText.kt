package io.aravind9643.medtrack.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import io.aravind9643.core.format.formatSpan
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseSlot
import io.aravind9643.medtrack.data.model.MealTiming
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.data.model.isLowStock
import io.aravind9643.medtrack.feature.medicine.components.NONE
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.util.formatDoseQuantity
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first

/** Minutes past the scheduled time before a due dose is described as late. */
internal const val LATE_AFTER_MINUTES = 30L

internal fun plural(count: Int, word: String): String = if (count == 1) word else "${word}s"

internal fun lateText(slot: DoseSlot, now: LocalDateTime): String? {
    val lateBy = Duration.between(slot.doses.first().date.atTime(slot.time), now).toMinutes()
    return when {
        slot.doses.none { it.isDue(now) } -> null
        lateBy >= LATE_AFTER_MINUTES -> "${minutes(lateBy)} late"
        else -> "Due now"
    }
}

/** Keeps its last wording while the button fades out, rather than counting down to one. */
@Composable
internal fun rememberTakeAllLabel(slot: DoseSlot): String {
    val label = if (slot.open.size == slot.doses.size) "Take all ${slot.open.size}" else "Take other ${slot.open.size}"
    var shown by remember { mutableStateOf(label) }
    if (slot.open.size > 1) shown = label
    return shown
}

@Composable
internal fun SupplyNotice(med: MedicationEntity, today: LocalDate) {
    val expired = med.expiryDateEpochDay?.let { it < today.toEpochDay() } == true
    when {
        expired -> Notice("Past its expiry date", severe = true)
        med.trackInventory && med.stockCount == 0 -> Notice("None left", severe = true)
        med.isLowStock -> Notice("${med.stockCount} left", severe = false)
    }
}

internal fun DoseLogEntity.loggedAt(): LocalTime =
    Instant.ofEpochMilli(loggedAtEpochMillis).atZone(ZoneId.systemDefault()).toLocalTime()

/** "2 tablets of 500 mg, with food" */
internal fun doseLine(med: MedicationEntity): String = buildString {
    append(formatDoseQuantity(med.doseQuantity, med.formOrDefault))
    if (med.strength.isNotBlank()) {
        // "1 tablet of 500 mg" is exact; "5 mL of 250 mg" would read as a concentration.
        val solid = med.formOrDefault == MedicationForm.TABLET || med.formOrDefault == MedicationForm.CAPSULE
        append((if (solid) " of " else ", ") + "${med.strength} ${med.unit}".trimEnd())
    }
    val meal = MealTiming.entries.find { it.name == med.mealTiming } ?: MealTiming.ANYTIME
    if (meal != MealTiming.ANYTIME) append(", ${meal.shortLabel.lowercase()}")
}

/** "2 h 10 min", "45 min"; never less than a minute. */
internal fun minutes(count: Long) = formatSpan(count.coerceAtLeast(1) * 60_000L)
