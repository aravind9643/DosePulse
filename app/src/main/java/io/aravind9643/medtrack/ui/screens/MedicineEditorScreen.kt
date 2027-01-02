@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.ConfirmDialog
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.TimeDialog
import io.aravind9643.core.ui.motion.PageSwitch
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.MealTiming
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.data.model.MedicationPalette
import io.aravind9643.medtrack.data.model.formatDaysCsv
import io.aravind9643.medtrack.data.model.formatDaysSummary
import io.aravind9643.medtrack.data.model.formatExpiryLabel
import io.aravind9643.medtrack.data.model.formatTimesCsv
import io.aravind9643.medtrack.data.model.parseDaysCsv
import io.aravind9643.medtrack.data.model.parseTimesCsv
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.LocalIs24Hour
import io.aravind9643.medtrack.ui.components.PillGlyph
import io.aravind9643.medtrack.ui.components.QuietButton
import io.aravind9643.medtrack.ui.components.RowDivider
import io.aravind9643.medtrack.ui.components.Segmented
import io.aravind9643.medtrack.ui.components.SettingRow
import io.aravind9643.medtrack.ui.components.Settle
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.pillTint
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

/** Typical times for one to four doses a day; every one of them can be changed. */
private val TIME_PRESETS = listOf(
    "Once" to "08:00",
    "Twice" to "08:00,20:00",
    "3 times" to "08:00,14:00,20:00",
    "4 times" to "08:00,12:00,16:00,20:00"
)
private const val EVERY_DAY = "1,2,3,4,5,6,7"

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

private fun numberText(value: Double) = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

private fun quantityLabel(form: MedicationForm) = when (form) {
    MedicationForm.TABLET -> "Tablets per dose"
    MedicationForm.CAPSULE -> "Capsules per dose"
    MedicationForm.LIQUID -> "mL per dose"
    MedicationForm.INJECTION -> "Injections per dose"
    MedicationForm.DROPS -> "Drops per dose"
    MedicationForm.INHALER -> "Puffs per dose"
    MedicationForm.OTHER -> "Amount per dose"
}

/** One bar per step; the current one fills as you arrive. */
@Composable
private fun StepProgress(step: EditorStep) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val track = MaterialTheme.colorScheme.surfaceContainerHighest
        val done = MaterialTheme.colorScheme.primary
        EditorStep.entries.forEach { s ->
            val fill by animateFloatAsState(if (s <= step) 1f else 0f, tween(450, easing = Settle), label = "progress")
            Canvas(Modifier.weight(1f).height(6.dp)) {
                val round = CornerRadius(size.height / 2f)
                drawRoundRect(track, cornerRadius = round)
                if (fill > 0f) drawRoundRect(done, size = Size(size.width * fill, size.height), cornerRadius = round)
            }
        }
    }
}

/** The medicine as it will look everywhere else, changing as you describe it. */
@Composable
private fun PillPreview(form: MedicationForm, color: Color, name: String, strength: String, unit: String) {
    val shade by animateColorAsState(color, tween(400), label = "pill colour")
    Row(
        Modifier
            .fillMaxWidth()
            .background(pillTint(shade), MaterialTheme.shapes.extraLarge)
            .padding(20.dp)
            .clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        AnimatedContent(
            targetState = form,
            transitionSpec = {
                (scaleIn(spring(0.5f, 380f), 0.3f) + fadeIn(tween(120))).togetherWith(scaleOut(tween(160), 0.3f) + fadeOut(tween(120)))
            },
            label = "form"
        ) { PillGlyph(it, shade, size = 76.dp) }
        Column(Modifier.weight(1f)) {
            Text(name.ifBlank { "Your medicine" }, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                if (strength.isBlank()) form.label else "$strength $unit".trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    capitalize: Boolean = false,
    lines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences
        ),
        singleLine = lines == 1,
        maxLines = lines,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun Labelled(title: String, supporting: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content()
    }
}

@Composable
private fun <T> ChoiceChips(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(option == selected, { onSelect(option) }, { Text(label(option), Modifier.padding(vertical = 10.dp)) })
        }
    }
}

@Composable
private fun FormPicker(selected: MedicationForm, color: Color, onSelect: (MedicationForm) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        maxItemsInEachRow = 4,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MedicationForm.entries.forEach { form ->
            val isSelected = form == selected
            val lift by animateFloatAsState(if (isSelected) 1.14f else 1f, spring(0.45f, 500f), label = "form")
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(scheme.surfaceContainerLowest)
                    .border(2.dp, if (isSelected) scheme.primary else Color.Transparent, MaterialTheme.shapes.medium)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(form) }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillGlyph(form, if (isSelected) color else scheme.outline, Modifier.graphicsLayer { scaleX = lift; scaleY = lift }, size = 32.dp)
                Text(form.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        // Keeps the last row's cells the same width as the others.
        Box(Modifier.weight(1f))
    }
}

@Composable
private fun ColorPicker(selected: Long, onSelect: (Long) -> Unit) {
    val swatches = remember(selected in MedicationPalette.swatches) {
        // A colour from an older version stays selectable.
        if (selected in MedicationPalette.swatches) MedicationPalette.swatches else listOf(selected) + MedicationPalette.swatches.drop(1)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        swatches.forEach { swatch ->
            val isSelected = swatch == selected
            val label = MedicationPalette.names.getOrElse(MedicationPalette.swatches.indexOf(swatch)) { "Current colour" }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(swatch) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .border(3.dp, if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                        .padding(5.dp)
                        .background(Color(swatch), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun TimesPicker(timesCsv: String, onChange: (String) -> Unit) {
    val times = parseTimesCsv(timesCsv)
    // -1 adds a time; otherwise the index of the time being changed.
    var editingIndex by remember { mutableIntStateOf(NONE) }
    Labelled("How often each day?") {
        val matching = TIME_PRESETS.getOrNull(times.size - 1)
        ChoiceChips(TIME_PRESETS, matching, { it?.first.orEmpty() }) { preset ->
            if (preset != null && preset != matching) onChange(preset.second)
        }
        Group {
            times.forEachIndexed { i, time ->
                if (i > 0) RowDivider()
                SettingRow(
                    clock(time),
                    onClick = { editingIndex = i },
                    trailing = {
                        if (times.size > 1) {
                            IconButton(onClick = { onChange(formatTimesCsv(times - time)) }) { Icon(painterResource(R.drawable.ic_close), "Remove ${clock(time)}") }
                        } else {
                            Text("Change", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                )
            }
            RowDivider()
            SettingRow("Add another time", titleColor = MaterialTheme.colorScheme.primary, onClick = { editingIndex = ADDING }) {
                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (editingIndex != NONE) {
        val current = times.getOrNull(editingIndex)
        val start = current ?: LocalTime.of(12, 0)
        TimeDialog(if (current == null) "Add a time" else "Change time", start.hour, start.minute, LocalIs24Hour.current, onDismiss = { editingIndex = NONE }) { h, m ->
            val picked = LocalTime.of(h, m)
            onChange(formatTimesCsv(times - setOfNotNull(current) + picked))
            editingIndex = NONE
        }
    }
}

private const val NONE = -2
private const val ADDING = -1

@Composable
private fun DaysPicker(daysCsv: String, onChange: (String) -> Unit) {
    val days = parseDaysCsv(daysCsv)
    val scheme = MaterialTheme.colorScheme
    Labelled("Which days?", formatDaysSummary(days)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DayOfWeek.entries.forEach { day ->
                val on = day.value in days
                val fill by animateColorAsState(if (on) scheme.primary else scheme.surfaceContainerLowest, label = "day")
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(fill)
                        .toggleable(on, role = Role.Checkbox) { checked ->
                            val next = if (checked) days + day.value else days - day.value
                            // At least one day has to stay on.
                            if (next.isNotEmpty()) onChange(formatDaysCsv(next))
                        }
                        .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault()) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) scheme.onPrimary else scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpiryPicker(expiry: Long?, today: LocalDate, onChange: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Group {
        SettingRow("Expiry date", formatExpiryLabel(expiry, today) ?: "Optional. MedTrack warns you 30 days before.", onClick = { open = true }) {
            if (expiry != null) TextButton(onClick = { onChange(null) }) { Text("Clear") }
            else QuietButton(onClick = { open = true }) { Text("Set") }
        }
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = expiry?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                Button(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        onChange(state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() })
                        open = false
                    }
                ) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        ) { DatePicker(state) }
    }
}
