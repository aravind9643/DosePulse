@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.feature.medicine

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.ConfirmDialog
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.motion.PageSwitch
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.MealTiming
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.data.model.MedicationPalette
import io.aravind9643.medtrack.feature.medicine.components.ADDING
import io.aravind9643.medtrack.feature.medicine.components.ChoiceChips
import io.aravind9643.medtrack.feature.medicine.components.ColorPicker
import io.aravind9643.medtrack.feature.medicine.components.DaysPicker
import io.aravind9643.medtrack.feature.medicine.components.ExpiryPicker
import io.aravind9643.medtrack.feature.medicine.components.Field
import io.aravind9643.medtrack.feature.medicine.components.FormPicker
import io.aravind9643.medtrack.feature.medicine.components.Labelled
import io.aravind9643.medtrack.feature.medicine.components.PillPreview
import io.aravind9643.medtrack.feature.medicine.components.StepProgress
import io.aravind9643.medtrack.feature.medicine.components.TimesPicker
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.Segmented
import io.aravind9643.medtrack.ui.components.SettingRow
import java.time.LocalDate

internal const val EVERY_DAY = "1,2,3,4,5,6,7"

enum class EditorStep(val title: String) { WHAT("Medicine"), WHEN("Schedule"), SUPPLY("Supply") }

/**
 * Adding walks through three short steps. Editing shows the same steps as tabs, with Save always
 * in reach, because someone editing already knows which one thing they came to change.
 */
@Composable
fun MedicineEditorScreen(
    editing: MedicationEntity?,
    today: LocalDate,
    colorsInUse: List<Long>,
    onClose: () -> Unit,
    onSave: (MedicationEntity) -> Unit,
    initialStep: EditorStep = EditorStep.WHAT
) {
    val start = remember(editing) {
        editing ?: MedicationEntity(
            name = "", strength = "", unit = MedicationForm.TABLET.defaultUnit, form = MedicationForm.TABLET.name,
            colorArgb = MedicationPalette.suggest(colorsInUse), mealTiming = MealTiming.ANYTIME.name,
            timesCsv = "08:00", daysOfWeekCsv = EVERY_DAY, createdAtEpochDay = today.toEpochDay()
        )
    }
    var step by rememberSaveable { mutableStateOf(initialStep) }
    var name by rememberSaveable { mutableStateOf(start.name) }
    var form by rememberSaveable { mutableStateOf(MedicationForm.entries.find { it.name == start.form } ?: MedicationForm.TABLET) }
    var strength by rememberSaveable { mutableStateOf(start.strength) }
    var unit by rememberSaveable { mutableStateOf(start.unit) }
    var quantity by rememberSaveable { mutableStateOf(numberText(start.doseQuantity)) }
    var color by rememberSaveable { mutableStateOf(start.colorArgb) }
    var isPrn by rememberSaveable { mutableStateOf(start.isPrn) }
    var timesCsv by rememberSaveable { mutableStateOf(start.timesCsv.ifBlank { "08:00" }) }
    var daysCsv by rememberSaveable { mutableStateOf(start.daysOfWeekCsv.ifBlank { EVERY_DAY }) }
    var reminders by rememberSaveable { mutableStateOf(start.remindersEnabled || start.isPrn) }
    var maxDaily by rememberSaveable { mutableStateOf(start.maxDailyDoses.takeIf { it > 0 }?.toString().orEmpty()) }
    var minHours by rememberSaveable { mutableStateOf(start.minHoursBetweenDoses.takeIf { it > 0 }?.toString().orEmpty()) }
    var meal by rememberSaveable { mutableStateOf(MealTiming.entries.find { it.name == start.mealTiming } ?: MealTiming.ANYTIME) }
    var instructions by rememberSaveable { mutableStateOf(start.instructions) }
    var track by rememberSaveable { mutableStateOf(start.trackInventory) }
    var stock by rememberSaveable { mutableStateOf(start.stockCount.toString()) }
    var threshold by rememberSaveable { mutableStateOf(start.refillThreshold.toString()) }
    var expiry by rememberSaveable { mutableStateOf(start.expiryDateEpochDay) }
    var prescriber by rememberSaveable { mutableStateOf(start.prescriberNotes) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val parsedQuantity = quantity.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    val stockValid = !track || (stock.toIntOrNull() != null && threshold.toIntOrNull() != null)
    val whatValid = name.isNotBlank() && parsedQuantity != null

    fun result() = start.copy(
        name = name.trim(),
        strength = strength.trim(),
        unit = unit.trim(),
        form = form.name,
        doseQuantity = parsedQuantity ?: start.doseQuantity,
        colorArgb = color,
        mealTiming = meal.name,
        instructions = instructions.trim(),
        timesCsv = if (isPrn) "" else timesCsv,
        daysOfWeekCsv = if (isPrn) "" else daysCsv,
        remindersEnabled = !isPrn && reminders,
        trackInventory = track,
        stockCount = stock.toIntOrNull() ?: start.stockCount,
        refillThreshold = threshold.toIntOrNull() ?: start.refillThreshold,
        isPrn = isPrn,
        maxDailyDoses = if (isPrn) maxDaily.toIntOrNull() ?: 0 else 0,
        minHoursBetweenDoses = if (isPrn) minHours.toIntOrNull() ?: 0 else 0,
        expiryDateEpochDay = expiry,
        prescriberNotes = prescriber.trim()
    )

    fun save() {
        when {
            !whatValid -> { showErrors = true; step = EditorStep.WHAT }
            !stockValid -> { showErrors = true; step = EditorStep.SUPPLY }
            !saving -> { saving = true; onSave(result()) }
        }
    }

    fun back() {
        when {
            editing == null && step != EditorStep.WHAT -> step = EditorStep.entries[step.ordinal - 1]
            result() != start || parsedQuantity == null -> confirmDiscard = true
            else -> onClose()
        }
    }
    BackHandler(onBack = ::back)

    CorePage(
        if (editing == null) "Add medicine" else "Edit ${editing.name}",
        onBack = ::back,
        actions = {
            if (editing != null) {
                Button(onClick = ::save, enabled = !saving, modifier = Modifier.padding(end = 12.dp)) { Text("Save") }
            } else {
                Text(
                    "${step.ordinal + 1} of ${EditorStep.entries.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 16.dp)
                )
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            if (editing != null) {
                PrimaryTabRow(step.ordinal, containerColor = Color.Transparent) {
                    EditorStep.entries.forEach { s ->
                        Tab(step == s, { step = s }, text = { Text(s.title, style = MaterialTheme.typography.titleSmall) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (editing == null) StepProgress(step)
            // Steps slide the way you're going.
            PageSwitch(step, { it.ordinal }, Modifier.weight(1f)) { shown ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        Modifier.widthIn(max = 640.dp).padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        when (shown) {
                            EditorStep.WHAT -> {
                                PillPreview(form, Color(color), name, strength, unit)
                                Field(
                                    name, { name = it }, "Name",
                                    error = if (showErrors && name.isBlank()) "Enter the name on the label" else null,
                                    capitalize = true
                                )
                                Labelled("What does it look like?") {
                                    FormPicker(form, Color(color)) { picked ->
                                        if (unit == form.defaultUnit) unit = picked.defaultUnit
                                        form = picked
                                    }
                                    ColorPicker(color) { color = it }
                                }
                                Labelled("Strength on the label", "Optional") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Field(strength, { strength = it }, "Amount", Modifier.weight(1f), keyboard = KeyboardType.Decimal)
                                        Field(unit, { unit = it }, "Unit", Modifier.weight(1f))
                                    }
                                }
                                Field(
                                    quantity, { quantity = it }, quantityLabel(form),
                                    keyboard = KeyboardType.Decimal,
                                    error = if (showErrors && parsedQuantity == null) "Enter a number above 0" else null
                                )
                            }

                            EditorStep.WHEN -> {
                                Segmented(listOf(false, true), isPrn, { if (it) "As needed" else "On a schedule" }, { isPrn = it })
                                if (isPrn) {
                                    Labelled("Safe limits", "MedTrack warns you before you log a dose past these. Use the limits from your label or doctor.") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Field(maxDaily, { maxDaily = it.filter(Char::isDigit) }, "Most in a day", Modifier.weight(1f), keyboard = KeyboardType.Number)
                                            Field(minHours, { minHours = it.filter(Char::isDigit) }, "Hours apart", Modifier.weight(1f), keyboard = KeyboardType.Number)
                                        }
                                    }
                                } else {
                                    TimesPicker(timesCsv) { timesCsv = it }
                                    DaysPicker(daysCsv) { daysCsv = it }
                                    Group {
                                        SettingRow("Remind me", "A notification at each time", trailing = { Switch(reminders, { reminders = it }) })
                                    }
                                }
                                Labelled("Food") {
                                    ChoiceChips(MealTiming.entries, meal, { if (it == MealTiming.ANYTIME) "Doesn't matter" else it.label }) { meal = it }
                                }
                                Field(instructions, { instructions = it }, "Instructions (optional)", placeholder = "Take with a full glass of water", lines = 3)
                            }

                            EditorStep.SUPPLY -> {
                                Group {
                                    SettingRow("Count what's left", "Goes down as you log, and warns you before you run out", trailing = { Switch(track, { track = it }) })
                                    AnimatedVisibility(track) {
                                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Field(
                                                stock, { stock = it.filter(Char::isDigit) }, "Left now", Modifier.weight(1f),
                                                keyboard = KeyboardType.Number, error = if (showErrors && stock.toIntOrNull() == null) "Enter a number" else null
                                            )
                                            Field(
                                                threshold, { threshold = it.filter(Char::isDigit) }, "Warn me at", Modifier.weight(1f),
                                                keyboard = KeyboardType.Number, error = if (showErrors && threshold.toIntOrNull() == null) "Enter a number" else null
                                            )
                                        }
                                    }
                                }
                                ExpiryPicker(expiry, today) { expiry = it }
                                Field(prescriber, { prescriber = it }, "Doctor or pharmacy (optional)", lines = 3)
                            }
                        }
                    }
                }
            }

            if (editing == null) {
                val last = step == EditorStep.SUPPLY
                Button(
                    onClick = {
                        when {
                            last -> save()
                            step == EditorStep.WHAT && !whatValid -> showErrors = true
                            else -> { showErrors = false; step = EditorStep.entries[step.ordinal + 1] }
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .heightIn(min = 56.dp)
                ) { Text(if (last) "Add ${name.trim()}" else "Next", maxLines = 1) }
            }
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = if (editing == null) "Discard this medicine?" else "Discard your changes?",
            message = "What you've entered won't be saved.",
            confirm = "Discard",
            onDismiss = { confirmDiscard = false },
            onConfirm = onClose
        )
    }
}

internal fun numberText(value: Double) = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

internal fun quantityLabel(form: MedicationForm) = when (form) {
    MedicationForm.TABLET -> "Tablets per dose"
    MedicationForm.CAPSULE -> "Capsules per dose"
    MedicationForm.LIQUID -> "mL per dose"
    MedicationForm.INJECTION -> "Injections per dose"
    MedicationForm.DROPS -> "Drops per dose"
    MedicationForm.INHALER -> "Puffs per dose"
    MedicationForm.OTHER -> "Amount per dose"
}
