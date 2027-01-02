package io.aravind9643.medtrack.feature.medicine

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.ConfirmDialog
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.ui.motion.arrive
import io.aravind9643.medtrack.app.MedTrackUiState
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.repository.AdherenceCalculator
import io.aravind9643.medtrack.feature.medicines.attention
import io.aravind9643.medtrack.feature.medicines.scheduleText
import io.aravind9643.medtrack.feature.medicines.supplyText
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.ui.components.DayMark
import io.aravind9643.medtrack.ui.components.DayPip
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.Notice
import io.aravind9643.medtrack.ui.components.PageList
import io.aravind9643.medtrack.ui.components.PillGlyph
import io.aravind9643.medtrack.ui.components.QuietButton
import io.aravind9643.medtrack.ui.components.Settle
import io.aravind9643.medtrack.ui.components.dayMark
import io.aravind9643.medtrack.ui.components.doseLine
import io.aravind9643.medtrack.ui.components.formOrDefault
import io.aravind9643.medtrack.ui.components.phase
import io.aravind9643.medtrack.ui.components.pillTint
import io.aravind9643.medtrack.ui.components.rememberGrowth
import io.aravind9643.medtrack.ui.components.sharedPill
import io.aravind9643.medtrack.util.formatExpiryLabel

@Composable
fun MedicineDetailScreen(
    medication: MedicationEntity,
    uiState: MedTrackUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAdjustStock: (Int) -> Unit,
    onTogglePaused: () -> Unit,
    onDelete: () -> Unit
) {
    var showRefill by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val today = uiState.today

    CorePage("", onBack = onBack, actions = { FilledTonalButton(onClick = onEdit, Modifier.padding(end = 12.dp)) { Text("Edit") } }) { padding ->
        PageList(Modifier.padding(padding)) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(pillTint(Color(medication.colorArgb)), MaterialTheme.shapes.extraLarge)
                        .padding(start = 24.dp, end = 20.dp, top = 28.dp, bottom = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(Modifier.weight(1f).arrive(1), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(medication.name, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            if (medication.isPaused) "Paused. No doses or reminders." else doseLine(medication),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    PillGlyph(medication.formOrDefault, Color(medication.colorArgb), Modifier.sharedPill(medication.id), size = 96.dp)
                }
            }
            if (!medication.isPrn && !medication.isPaused) {
                item { RecentDays(medication, uiState, Modifier.arrive(2)) }
            }
            if (medication.trackInventory) {
                item {
                    Group(Modifier.arrive(3), title = "Supply") {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            // The count rolls the way it changed: up for a refill, down for a dose.
                            AnimatedContent(
                                targetState = medication,
                                contentKey = { it.stockCount },
                                transitionSpec = {
                                    val direction = if (targetState.stockCount > initialState.stockCount) 1 else -1
                                    (slideInVertically(tween(380, easing = Settle)) { it * direction } + fadeIn(tween(220)))
                                        .togetherWith(slideOutVertically(tween(300, easing = Settle)) { -it * direction } + fadeOut(tween(140)))
                                },
                                label = "stock"
                            ) { Text(supplyText(it), style = MaterialTheme.typography.headlineSmall) }
                            medication.attention(today)?.let { (text, severe) ->
                                if (text != supplyText(medication)) Notice(text, severe)
                            }
                            Text(
                                "Refill reminder at ${medication.refillThreshold} left",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { showRefill = true }, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Add refill") }
                                QuietButton(
                                    onClick = { onAdjustStock(-1) },
                                    enabled = medication.stockCount > 0,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Remove one") }
                            }
                        }
                    }
                }
            }
            item {
                SettingsGroup("Details", Modifier.arrive(4)) {
                    val facts = buildList {
                        add("When" to scheduleText(medication))
                        if (!medication.isPrn) add("Reminders" to if (medication.remindersEnabled && !medication.isPaused) "On" else "Off")
                        formatExpiryLabel(medication.expiryDateEpochDay, today)?.let { add("Expiry" to it) }
                        if (medication.instructions.isNotBlank()) add("Instructions" to medication.instructions)
                        if (medication.prescriberNotes.isNotBlank()) add("Doctor or pharmacy" to medication.prescriberNotes)
                    }
                    facts.forEachIndexed { i, (label, value) -> InfoRow(label, i, facts.size, subtitle = value) }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    QuietButton(onClick = onTogglePaused, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(if (medication.isPaused) "Resume medicine" else "Pause medicine")
                    }
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("Delete medicine") }
                }
            }
        }
    }

    if (showRefill) RefillDialog(onDismiss = { showRefill = false }) { onAdjustStock(it); showRefill = false }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete ${medication.name}?",
            message = "Its schedule, reminders and entire dose history go too. To stop taking it but keep the history, pause it instead.",
            confirm = "Delete",
            onDismiss = { confirmDelete = false },
            icon = Icons.Rounded.Delete,
            destructive = true,
            onConfirm = onDelete
        )
    }
}

@Composable
private fun RecentDays(medication: MedicationEntity, uiState: MedTrackUiState, modifier: Modifier) {
    val today = uiState.today
    val days = remember(medication, uiState.allLogs, today) {
        AdherenceCalculator.buildDayStripStatuses(today, listOf(medication), uiState.allLogs, daysBefore = 13, daysAfter = 0)
    }
    val taken = days.sumOf { it.takenCount }
    val total = days.sumOf { it.totalCount }
    if (total == 0) return
    val fill by rememberGrowth(1f, delayMillis = 200, durationMillis = 900)
    Group(modifier, title = "Last 14 days", trailing = "$taken of $total taken") {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .clearAndSetSemantics { contentDescription = "$taken of $total doses taken in the last 14 days" },
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEachIndexed { i, day ->
                DayPip(
                    dayMark(day.takenCount, day.totalCount, false, day.date == today),
                    Modifier.graphicsLayer {
                        val at = i / days.size.toFloat() * 0.7f
                        val s = phase(fill, at, at + 0.3f)
                        scaleX = s
                        scaleY = s
                    },
                    size = 17.dp
                )
            }
        }
    }
}

@Composable
private fun RefillDialog(onDismiss: () -> Unit, onAdd: (Int) -> Unit) {
    var text by remember { mutableStateOf("30") }
    val amount = text.toIntOrNull()?.takeIf { it in 1..9999 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add refill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit) },
                    label = { Text("How many did you get?") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 30, 90).forEach { n -> FilledTonalButton(onClick = { text = "$n" }) { Text("$n") } }
                }
            }
        },
        confirmButton = { Button(onClick = { amount?.let(onAdd) }, enabled = amount != null) { Text(if (amount != null) "Add $amount" else "Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
