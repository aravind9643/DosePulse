package io.aravind9643.medtrack.feature.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import io.aravind9643.core.ui.components.CoreTopBar
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.motion.arrive
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.core.update.UpdateCard
import io.aravind9643.core.update.UpdateState
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.app.MedTrackUiState
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseSlot
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.PrnMedicationStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.data.model.toSlots
import io.aravind9643.medtrack.feature.today.components.DayPanel
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.feature.today.components.LogDoseSheet
import io.aravind9643.medtrack.feature.today.components.PrnRow
import io.aravind9643.medtrack.feature.today.components.SlotGroup
import io.aravind9643.medtrack.feature.today.components.WeekStrip
import io.aravind9643.medtrack.feature.today.components.prnWarning
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.PageList
import io.aravind9643.medtrack.ui.components.RowDivider
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.first

@Composable
fun TodayScreen(
    uiState: MedTrackUiState,
    onSelectDate: (LocalDate) -> Unit,
    onLog: (doses: List<ScheduledDoseItem>, status: DoseStatus, note: String, loggedAtMillis: Long?) -> Unit,
    onUndo: (ScheduledDoseItem) -> Unit,
    onLogPrn: (MedicationEntity, String, Long) -> Unit,
    onUndoPrn: (DoseLogEntity) -> Unit,
    onAddMedication: () -> Unit,
    onOpenSettings: () -> Unit,
    updater: AppUpdater? = null,
    updateState: UpdateState = UpdateState.Idle,
    modifier: Modifier = Modifier
) {
    var openDose by remember { mutableStateOf<ScheduledDoseItem?>(null) }
    var openPrn by remember { mutableStateOf<PrnMedicationStatus?>(null) }
    var confirmPrn by remember { mutableStateOf<PrnMedicationStatus?>(null) }

    val now = uiState.now
    val isToday = uiState.selectedDate == uiState.today
    val isFuture = uiState.selectedDate.isAfter(uiState.today)
    val slots = remember(uiState.selectedDaySchedule) { uiState.selectedDaySchedule.toSlots() }
    val heroSlot = rememberHeroSlot(slots, now, uiState.selectedDate, isToday)
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.selectedDate, uiState.isLoaded) {
        listState.scrollToItem(0)
        if (heroSlot == null) return@LaunchedEffect
        val layout = snapshotFlow { listState.layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
        val item = layout.visibleItemsInfo.find { it.index == HERO_INDEX }
        // At large text sizes the date and week can push what's due off the screen.
        val cutOff = item == null || (item.offset + item.size > layout.viewportEndOffset && item.offset > layout.viewportEndOffset / 3)
        if (cutOff) listState.animateScrollToItem(HERO_INDEX)
    }

    val toggle: (ScheduledDoseItem) -> Unit = { dose ->
        if (dose.status == DoseStatus.UPCOMING) onLog(listOf(dose), DoseStatus.TAKEN, "", null) else onUndo(dose)
    }
    val day = uiState.selectedDate.toEpochDay()

    Column(modifier.fillMaxSize()) {
        DayHeader(uiState, onSelectDate, onOpenSettings)
        PageList(Modifier.weight(1f), listState, spacing = 16) {
            item(key = "week") {
                WeekStrip(uiState.week, uiState.selectedDate, uiState.today, onSelectDate)
            }
            if (!uiState.isLoaded) return@PageList

            if (slots.isEmpty() && uiState.prnStatuses.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.fillParentMaxHeight(0.7f).arrive(0), Alignment.Center) {
                        if (uiState.medications.isEmpty()) {
                            EmptyState(
                                ImageVector.vectorResource(R.drawable.ic_pill), "Add your first medicine",
                                message = "Tell MedTrack what you take and when. Each dose then shows up here, ready to press when you've taken it.",
                                action = "Add medicine",
                                onAction = onAddMedication,
                                fill = false
                            )
                        } else {
                            EmptyState(ImageVector.vectorResource(R.drawable.ic_calendar), "Nothing scheduled", "No medicines are planned for this day.", fill = false)
                        }
                    }
                }
            }

            if (slots.isNotEmpty()) {
                item(key = "hero_$day") {
                    DayPanel(
                        slots = slots,
                        due = heroSlot,
                        now = now,
                        isToday = isToday,
                        isFuture = isFuture,
                        showHint = uiState.allLogs.isEmpty(),
                        onTakeAll = { onLog(it.open, DoseStatus.TAKEN, "", null) },
                        onToggle = toggle,
                        onOpen = { openDose = it },
                        modifier = Modifier.arrive(0)
                    )
                }
            }
            // Under what's due, because a dose matters more than an update.
            if (updater != null && updateState.offersUpdate) {
                item(key = "update") {
                    UpdateCard(updater, updateState, Modifier.animateItem())
                }
            }
            slots.filter { it.time != heroSlot?.time }.forEachIndexed { index, slot ->
                item(key = "${day}_${slot.time}") {
                    SlotGroup(
                        slot = slot,
                        now = now,
                        isToday = isToday,
                        isFuture = isFuture,
                        onTakeAll = { onLog(slot.open, DoseStatus.TAKEN, "", null) },
                        onToggle = toggle,
                        onOpen = { openDose = it },
                        modifier = Modifier.animateItem(fadeOutSpec = null).arrive(index + 1)
                    )
                }
            }
            if (uiState.prnStatuses.isNotEmpty() && !isFuture) {
                item(key = "prn") {
                    Group(Modifier.animateItem(fadeOutSpec = null).arrive(slots.size + 1), title = "As needed") {
                        uiState.prnStatuses.forEachIndexed { index, status ->
                            if (index > 0) RowDivider(84)
                            PrnRow(
                                status = status,
                                isToday = isToday,
                                onLog = {
                                    when {
                                        !isToday -> openPrn = status
                                        status.isLimitReached || status.isOnCooldown -> confirmPrn = status
                                        else -> onLogPrn(status.medication, "", System.currentTimeMillis())
                                    }
                                },
                                onOpen = { openPrn = status }
                            )
                        }
                    }
                }
            }
        }
    }

    openDose?.let { dose ->
        val live = uiState.selectedDaySchedule.find { it.id == dose.id } ?: dose
        LogDoseSheet(
            medication = live.medication,
            date = live.date,
            now = now,
            scheduledTime = live.scheduledTime,
            log = live.log,
            onDismiss = { openDose = null },
            onTaken = { note, millis -> onLog(listOf(live), DoseStatus.TAKEN, note, millis) },
            onSkipped = { note -> onLog(listOf(live), DoseStatus.SKIPPED, note, null) },
            onClear = { onUndo(live) }
        )
    }
    openPrn?.let { prn ->
        LogDoseSheet(
            medication = prn.medication,
            date = uiState.selectedDate,
            now = now,
            scheduledTime = null,
            log = null,
            earlier = uiState.prnStatuses.find { it.medication.id == prn.medication.id }?.todayLogs.orEmpty(),
            warning = prnWarning(prn),
            onRemoveEarlier = onUndoPrn,
            onDismiss = { openPrn = null },
            onTaken = { note, millis -> onLogPrn(prn.medication, note, millis) }
        )
    }
    confirmPrn?.let { prn ->
        // Not a ConfirmDialog: here the safe choice, not logging, is the one that stands out.
        AlertDialog(
            onDismissRequest = { confirmPrn = null },
            title = { Text(if (prn.isLimitReached) "Daily limit reached" else "It's sooner than you planned") },
            text = {
                Text(
                    prnWarning(prn).orEmpty() +
                        " Log it only if you've already taken it. If you're thinking of taking more, check with your doctor or pharmacist first."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onLogPrn(prn.medication, "", System.currentTimeMillis())
                    confirmPrn = null
                }) { Text("I've taken it") }
            },
            dismissButton = { Button(onClick = { confirmPrn = null }) { Text("Don't log") } }
        )
    }
}

/** After the week. */
internal const val HERO_INDEX = 1

/**
 * The earliest slot with something due. When its last dose is logged it stays put long enough for
 * the tick to land and for a slip to be undone, then gives way to the rest of the day.
 */
@Composable
internal fun rememberHeroSlot(slots: List<DoseSlot>, now: LocalDateTime, date: LocalDate, isToday: Boolean): DoseSlot? {
    val due = if (isToday) slots.firstOrNull { slot -> slot.doses.any { it.isDue(now) } } else null
    var held by remember(date) { mutableStateOf(due?.time) }
    LaunchedEffect(date, due?.time) {
        if (held != null && held != due?.time) Animatable(0f).animateTo(1f, tween(1100, easing = LinearEasing))
        held = due?.time
    }
    return if (!isToday) null else slots.find { it.time == held }
}

@Composable
internal fun DayHeader(uiState: MedTrackUiState, onSelectDate: (LocalDate) -> Unit, onOpenSettings: () -> Unit) {
    val date = uiState.selectedDate
    val title = when (date) {
        uiState.today -> "Today"
        uiState.today.minusDays(1) -> "Yesterday"
        uiState.today.plusDays(1) -> "Tomorrow"
        else -> date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
    val name = uiState.preferences.userName
    CoreTopBar(
        if (date == uiState.today && name.isNotBlank()) "$title, $name" else title,
        subtitle = date.format(DateTimeFormatter.ofPattern(if (title.startsWith(date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()))) "d MMMM yyyy" else "EEEE, d MMMM"))
    ) {
        if (date != uiState.today) {
            FilledTonalButton(onClick = { onSelectDate(uiState.today) }) { Text("Today") }
        }
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
        }
    }
}

internal val UpdateState.offersUpdate get() = this is UpdateState.Available || this is UpdateState.Downloading || (this is UpdateState.Failed && update != null)
