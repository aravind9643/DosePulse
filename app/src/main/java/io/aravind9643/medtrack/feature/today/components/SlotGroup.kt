package io.aravind9643.medtrack.feature.today.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.data.model.DoseSlot
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.ui.components.BlisterCell
import io.aravind9643.medtrack.ui.components.RowDivider
import io.aravind9643.medtrack.ui.components.SupplyNotice
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.doseLine
import io.aravind9643.medtrack.ui.components.formOrDefault
import io.aravind9643.medtrack.ui.components.lateText
import io.aravind9643.medtrack.ui.components.loggedAt
import io.aravind9643.medtrack.ui.components.rememberTakeAllLabel
import io.aravind9643.medtrack.ui.theme.LocalDoseColors
import java.time.LocalDateTime

@Composable
internal fun SlotGroup(
    slot: DoseSlot,
    now: LocalDateTime,
    isToday: Boolean,
    isFuture: Boolean,
    onTakeAll: () -> Unit,
    onToggle: (ScheduledDoseItem) -> Unit,
    onOpen: (ScheduledDoseItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalDoseColors.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    Modifier.padding(top = 12.dp, bottom = 6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(clock(slot.time), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    val late = if (isToday) lateText(slot, now) else null
                    if (late != null) {
                        Text(
                            late,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onDue,
                            modifier = Modifier.background(colors.due, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                AnimatedVisibility(slot.open.size > 1 && !isFuture, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                    FilledTonalButton(onClick = onTakeAll) { Text(rememberTakeAllLabel(slot)) }
                }
            }
            Doses(slot, enabled = !isFuture, onToggle, onOpen)
        }
    }
}

@Composable
internal fun Doses(slot: DoseSlot, enabled: Boolean, onToggle: (ScheduledDoseItem) -> Unit, onOpen: (ScheduledDoseItem) -> Unit) {
    Column {
        slot.doses.forEachIndexed { index, dose ->
            if (index > 0) RowDivider(20)
            DoseRow(dose, enabled, onToggle = { onToggle(dose) }, onOpen = { onOpen(dose) })
        }
    }
}

@Composable
internal fun DoseRow(dose: ScheduledDoseItem, enabled: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    val med = dose.medication
    val settled = dose.status != DoseStatus.UPCOMING
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClickLabel = "Add time or note", onClick = onOpen)
            .padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val nameColor by animateColorAsState(
            if (settled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface, tween(500), label = "name"
        )
        Column(Modifier.weight(1f).animateContentSize(spring(0.85f, 420f)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                med.name,
                style = MaterialTheme.typography.titleMedium,
                color = nameColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(doseLine(med), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val log = dose.log
            when {
                log != null -> Text(
                    buildString {
                        append(if (dose.status == DoseStatus.SKIPPED) "Skipped" else "Taken ${clock(log.loggedAt())}")
                        if (log.note.isNotBlank()) append(". ${log.note}")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                med.instructions.isNotBlank() -> Text(
                    med.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!settled) SupplyNotice(med, dose.date)
        }
        BlisterCell(
            form = med.formOrDefault,
            color = Color(med.colorArgb),
            status = dose.status,
            label = "${med.name}, ${clock(dose.scheduledTime)}",
            enabled = enabled,
            onToggle = onToggle
        )
    }
}
