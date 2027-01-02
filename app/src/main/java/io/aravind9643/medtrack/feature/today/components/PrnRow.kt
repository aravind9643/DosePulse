package io.aravind9643.medtrack.feature.today.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.data.model.PrnMedicationStatus
import io.aravind9643.medtrack.ui.components.Notice
import io.aravind9643.medtrack.ui.components.PillTile
import io.aravind9643.medtrack.ui.components.SupplyNotice
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.doseLine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun prnWarning(status: PrnMedicationStatus): String? {
    val med = status.medication
    val nextAllowed = status.nextAllowedMillis
    return when {
        status.isLimitReached -> "You set a limit of ${med.maxDailyDoses} a day for ${med.name}."
        status.isOnCooldown && nextAllowed != null -> {
            val at = Instant.ofEpochMilli(nextAllowed).atZone(ZoneId.systemDefault()).toLocalTime()
            "You set at least ${med.minHoursBetweenDoses} hours between doses of ${med.name}, so the next is from ${clock(at)}."
        }
        else -> null
    }
}

@Composable
internal fun PrnRow(status: PrnMedicationStatus, isToday: Boolean, onLog: () -> Unit, onOpen: () -> Unit) {
    val med = status.medication
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Add time or note", onClick = onOpen).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PillTile(med)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(med.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(doseLine(med), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val count = if (med.maxDailyDoses > 0) "${status.takenTodayCount} of ${med.maxDailyDoses}" else "${status.takenTodayCount}"
            val nextAllowed = status.nextAllowedMillis
            when {
                status.isLimitReached -> Notice("$count taken, daily limit reached", severe = true)
                isToday && status.isOnCooldown && nextAllowed != null -> Notice(
                    "Next from ${clock(Instant.ofEpochMilli(nextAllowed).atZone(ZoneId.systemDefault()).toLocalTime())}, $count taken",
                    severe = false
                )
                status.takenTodayCount > 0 || med.maxDailyDoses > 0 -> Text(
                    "$count taken" + if (isToday) " today" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!status.isLimitReached) SupplyNotice(med, LocalDate.now())
        }
        FilledTonalButton(onClick = onLog) { Text("Log") }
    }
}
