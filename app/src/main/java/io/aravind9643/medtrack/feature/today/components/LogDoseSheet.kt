package io.aravind9643.medtrack.feature.today.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.TimeDialog
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.feature.medicine.components.NONE
import io.aravind9643.medtrack.ui.components.LocalIs24Hour
import io.aravind9643.medtrack.ui.components.Notice
import io.aravind9643.medtrack.ui.components.PillTile
import io.aravind9643.medtrack.ui.components.QuietButton
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.doseLine
import io.aravind9643.medtrack.ui.components.loggedAt
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch

/** Everything beyond a plain press: an exact time, a note, skipping, or clearing the entry. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogDoseSheet(
    medication: MedicationEntity,
    date: LocalDate,
    now: LocalDateTime,
    scheduledTime: LocalTime?,
    log: DoseLogEntity?,
    onDismiss: () -> Unit,
    onTaken: (note: String, epochMillis: Long) -> Unit,
    earlier: List<DoseLogEntity> = emptyList(),
    warning: String? = null,
    onRemoveEarlier: (DoseLogEntity) -> Unit = {},
    onSkipped: ((note: String) -> Unit)? = null,
    onClear: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        LogDoseForm(
            medication, date, now, scheduledTime, log, onTaken, earlier, warning, onRemoveEarlier, onSkipped, onClear,
            close = { action ->
                action()
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LogDoseForm(
    medication: MedicationEntity,
    date: LocalDate,
    now: LocalDateTime,
    scheduledTime: LocalTime?,
    log: DoseLogEntity?,
    onTaken: (note: String, epochMillis: Long) -> Unit,
    earlier: List<DoseLogEntity>,
    warning: String?,
    onRemoveEarlier: (DoseLogEntity) -> Unit,
    onSkipped: ((note: String) -> Unit)?,
    onClear: () -> Unit,
    close: (action: () -> Unit) -> Unit
) {
    val isToday = date == now.toLocalDate()
    val currentTime = now.toLocalTime().withSecond(0).withNano(0)
    val alreadyTaken = log?.status == DoseStatus.TAKEN.name
    val loggedTime = if (alreadyTaken) log?.loggedAt()?.withSecond(0)?.withNano(0) else null

    val presets = buildList {
        if (loggedTime != null) add("As logged" to loggedTime)
        if (isToday) add("Now" to currentTime)
        if (scheduledTime != null && (!isToday || !scheduledTime.isAfter(currentTime))) add("On time" to scheduledTime)
    }.distinctBy { it.second }

    var chosen by remember { mutableStateOf(presets.firstOrNull()?.second ?: currentTime) }
    var note by remember { mutableStateOf(log?.note.orEmpty()) }
    var showTime by remember { mutableStateOf(false) }
    val inFuture = isToday && chosen.isAfter(currentTime)

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PillTile(medication, size = 64.dp)
            Column(Modifier.weight(1f)) {
                Text(medication.name, style = MaterialTheme.typography.headlineSmall)
                Text(doseLine(medication), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (medication.instructions.isNotBlank()) {
            Text(medication.instructions, style = MaterialTheme.typography.bodyLarge)
        }
        if (warning != null) Notice(warning, severe = false)

        if (earlier.isNotEmpty()) {
            Column {
                Text("Already logged", style = MaterialTheme.typography.titleSmall)
                earlier.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            clock(entry.loggedAt()) + if (entry.note.isNotBlank()) ". ${entry.note}" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onRemoveEarlier(entry) }) { Text("Remove") }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("When did you take it?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { (label, time) ->
                    FilterChip(
                        selected = chosen == time,
                        onClick = { chosen = time },
                        label = { Text("$label, ${clock(time)}", Modifier.padding(vertical = 10.dp)) }
                    )
                }
                val custom = presets.none { it.second == chosen }
                FilterChip(
                    selected = custom,
                    onClick = { showTime = true },
                    label = { Text(if (custom) clock(chosen) else "Another time", Modifier.padding(vertical = 10.dp)) }
                )
            }
            if (inFuture) Notice("That time hasn't happened yet", severe = true)
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            placeholder = { Text("How you felt, side effects") },
            shape = MaterialTheme.shapes.medium,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !inFuture,
                onClick = {
                    val millis = date.atTime(chosen).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    close { onTaken(note.trim(), millis) }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text(if (alreadyTaken) "Save changes" else "Log as taken") }
            if (onSkipped != null && log?.status != DoseStatus.SKIPPED.name) {
                QuietButton(
                    onClick = { close { onSkipped(note.trim()) } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) { Text("Skip this dose") }
            }
            if (log != null) {
                TextButton(
                    onClick = { close(onClear) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Clear this entry") }
            }
        }
    }

    if (showTime) {
        TimeDialog("Taken at", chosen.hour, chosen.minute, LocalIs24Hour.current, onDismiss = { showTime = false }) { h, m ->
            chosen = LocalTime.of(h, m)
            showTime = false
        }
    }
}
