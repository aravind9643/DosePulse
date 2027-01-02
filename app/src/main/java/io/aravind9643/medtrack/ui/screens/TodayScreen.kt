package io.aravind9643.medtrack.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DayStripStatus
import io.aravind9643.medtrack.data.model.DoseSlot
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.MealTiming
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.data.model.PrnMedicationStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.data.model.formatDoseQuantity
import io.aravind9643.medtrack.data.model.formatDuration
import io.aravind9643.medtrack.data.model.isLowStock
import io.aravind9643.medtrack.data.model.toSlots
import io.aravind9643.medtrack.ui.components.BlisterCell
import io.aravind9643.medtrack.ui.components.DayPip
import io.aravind9643.medtrack.ui.components.FloodPanel
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.Notice
import io.aravind9643.medtrack.ui.components.PageList
import io.aravind9643.medtrack.ui.components.PillGlyph
import io.aravind9643.medtrack.ui.components.PillTile
import io.aravind9643.medtrack.ui.components.RowDivider
import io.aravind9643.medtrack.ui.components.Settle
import io.aravind9643.medtrack.ui.components.arrive
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.dayMark
import io.aravind9643.medtrack.ui.components.drawPillBurst
import io.aravind9643.medtrack.ui.components.drawTick
import io.aravind9643.medtrack.ui.components.formOrDefault
import io.aravind9643.medtrack.ui.components.phase
import io.aravind9643.medtrack.ui.components.rememberCelebration
import io.aravind9643.medtrack.ui.theme.LocalDoseColors
import io.aravind9643.medtrack.viewmodel.MedTrackUiState
import io.aravind9643.core.ui.components.CoreTopBar
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.update.AvailableUpdate
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.flow.first

/** Minutes past the scheduled time before a due dose is described as late. */
private const val LATE_AFTER_MINUTES = 30L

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
    update: AvailableUpdate? = null,
    onUpdate: (AvailableUpdate) -> Unit = {},
    onUpdateLater: (AvailableUpdate) -> Unit = {},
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
                    Box(Modifier.fillParentMaxHeight(0.7f).arrive(0)) {
                        if (uiState.medications.isEmpty()) {
                            EmptyState(
                                ImageVector.vectorResource(R.drawable.ic_pill), "Add your first medicine",
                                message = "Tell MedTrack what you take and when. Each dose then shows up here, ready to press when you've taken it.",
                                action = "Add medicine",
                                onAction = onAddMedication
                            )
                        } else {
                            EmptyState(ImageVector.vectorResource(R.drawable.ic_calendar), "Nothing scheduled", "No medicines are planned for this day.")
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
            if (update != null) {
                item(key = "update") {
                    UpdateCard(update, { onUpdate(update) }, { onUpdateLater(update) }, Modifier.animateItem())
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
private const val HERO_INDEX = 1

/**
 * The earliest slot with something due. When its last dose is logged it stays put long enough for
 * the tick to land and for a slip to be undone, then gives way to the rest of the day.
 */
@Composable
private fun rememberHeroSlot(slots: List<DoseSlot>, now: LocalDateTime, date: LocalDate, isToday: Boolean): DoseSlot? {
    val due = if (isToday) slots.firstOrNull { slot -> slot.doses.any { it.isDue(now) } } else null
    var held by remember(date) { mutableStateOf(due?.time) }
    LaunchedEffect(date, due?.time) {
        if (held != null && held != due?.time) Animatable(0f).animateTo(1f, tween(1100, easing = LinearEasing))
        held = due?.time
    }
    return if (!isToday) null else slots.find { it.time == held }
}

@Composable
private fun DayHeader(uiState: MedTrackUiState, onSelectDate: (LocalDate) -> Unit, onOpenSettings: () -> Unit) {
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

@Composable
private fun WeekStrip(days: List<DayStripStatus>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onSelect(selected.minusWeeks(1)) }, modifier = Modifier.size(width = 32.dp, height = 48.dp)) {
            Icon(painterResource(R.drawable.ic_arrow_back), "Previous week", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedContent(
            targetState = days,
            contentKey = { it.firstOrNull()?.date },
            transitionSpec = {
                val first = initialState.firstOrNull()?.date
                val next = targetState.firstOrNull()?.date
                val direction = if (first != null && next != null && next.isBefore(first)) -1 else 1
                (slideInHorizontally(tween(380, easing = Settle)) { it * direction } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(380, easing = Settle)) { -it * direction } + fadeOut(tween(160)))
            },
            label = "week",
            modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.large)
        ) { week -> WeekDays(week, selected, today, onSelect) }
        IconButton(onClick = { onSelect(selected.plusWeeks(1)) }, modifier = Modifier.size(width = 32.dp, height = 48.dp)) {
            Icon(painterResource(R.drawable.ic_arrow_forward), "Next week", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeekDays(week: List<DayStripStatus>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val index = week.indexOfFirst { it.date == selected }
    // Outside the chosen week there is nothing to mark, so the marker stays where it was while sliding away.
    var last by remember { mutableIntStateOf(index.coerceAtLeast(0)) }
    if (index >= 0) last = index
    val position by animateFloatAsState(last.toFloat(), spring(0.72f, 420f), label = "selected day")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        Modifier.fillMaxWidth().drawBehind {
            val width = size.width / week.size.coerceAtLeast(1)
            val x = (if (rtl) week.size - 1 - position else position) * width
            drawRoundRect(scheme.onBackground, Offset(x, 0f), Size(width, size.height), CornerRadius(18.dp.toPx()))
        }
    ) {
        week.forEachIndexed { i, day ->
            val on = i == last
            val ink by animateColorAsState(
                when {
                    on -> scheme.background
                    day.date == today -> scheme.primary
                    else -> scheme.onSurface
                },
                label = "day"
            )
            val mark = dayMark(day.takenCount, day.totalCount, day.date.isAfter(today), day.date == today)
            val description = day.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
                if (day.totalCount > 0) ", ${day.takenCount} of ${day.totalCount} taken" else ", nothing scheduled"
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .selectable(day.date == selected, role = Role.Tab) { onSelect(day.date) }
                    .describedAs(description)
                    .padding(vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (on) ink else scheme.onSurfaceVariant
                )
                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = ink)
                DayPip(
                    mark,
                    color = if (on) ink else scheme.primary,
                    open = if (on) ink else scheme.outline,
                    quiet = if (on) ink.copy(alpha = 0.5f) else scheme.outlineVariant
                )
            }
        }
    }
}

private fun Modifier.describedAs(description: String): Modifier =
    semantics(mergeDescendants = true) { contentDescription = description }

/**
 * The state of the day in one look. Yellow holds what's due, ready to press. Once that's done the
 * panel floods blue and shows the day's whole pack, emptying as you go.
 */
@Composable
private fun DayPanel(
    slots: List<DoseSlot>,
    due: DoseSlot?,
    now: LocalDateTime,
    isToday: Boolean,
    isFuture: Boolean,
    showHint: Boolean,
    onTakeAll: (DoseSlot) -> Unit,
    onToggle: (ScheduledDoseItem) -> Unit,
    onOpen: (ScheduledDoseItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalDoseColors.current
    val doses = slots.flatMap { it.doses }
    val open = doses.filter { it.status == DoseStatus.UPCOMING }
    val dueCount = if (isToday) open.count { it.isDue(now) } else 0
    val taken = doses.count { it.status == DoseStatus.TAKEN }
    val next = open.firstOrNull { !it.isDue(now) }

    val headline = when {
        isFuture -> "${doses.size} ${plural(doses.size, "dose")} planned"
        !isToday -> "$taken of ${doses.size} taken"
        dueCount > 0 -> "$dueCount ${plural(dueCount, "dose")} due now"
        next != null -> "Next dose at ${clock(next.scheduledTime)}"
        taken == doses.size -> "All done for today"
        else -> "Nothing left for today"
    }
    val detail = when {
        showHint && !isFuture -> "Press a pill once you've taken it. Press again to undo."
        isFuture -> "You can log these on the day."
        !isToday -> if (open.isEmpty()) "Everything was logged." else "${open.size} not logged. Press a pill if you did take it."
        dueCount == 0 && next != null ->
            "In ${formatDuration(Duration.between(now, next.date.atTime(next.scheduledTime)).toMinutes())}. $taken of ${doses.size} taken so far."
        else -> "$taken of ${doses.size} taken so far."
    }
    val finished = isToday && due == null && taken == doses.size
    val celebration = rememberCelebration(finished)
    val confetti = listOf(colors.due, Color.White, Color(0xFFFF8A5B), Color(0xFF7FD6E8))

    FloodPanel(
        color = if (due != null) colors.due else colors.panel,
        contentColor = if (due != null) colors.onDue else colors.onPanel,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.drawWithContent {
            drawContent()
            drawPillBurst(celebration.value, confetti)
        }) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AnimatedContent(
                    targetState = headline,
                    transitionSpec = {
                        (slideInVertically(tween(420, easing = Settle)) { it / 2 } + fadeIn(tween(260, 60)))
                            .togetherWith(slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(140)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "headline"
                ) { Text(it, style = MaterialTheme.typography.headlineMedium) }
                Text(detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.graphicsLayer { alpha = 0.86f })
            }
            AnimatedContent(
                targetState = due,
                contentKey = { it?.time },
                transitionSpec = {
                    (fadeIn(tween(380, 180)) + slideInVertically(tween(520, 120, Settle)) { it / 6 })
                        .togetherWith(fadeOut(tween(160)))
                        .using(SizeTransform { _, _ -> spring(0.85f, 320f) })
                },
                label = "panel"
            ) { slot ->
                if (slot != null) DueDoses(slot, now, { onTakeAll(slot) }, onToggle, onOpen) else DayAsPack(slots, finished)
            }
        }
    }
}

@Composable
private fun DueDoses(
    slot: DoseSlot,
    now: LocalDateTime,
    onTakeAll: () -> Unit,
    onToggle: (ScheduledDoseItem) -> Unit,
    onOpen: (ScheduledDoseItem) -> Unit
) {
    val colors = LocalDoseColors.current
    Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 8.dp)) {
        // Wraps onto a second line at large text sizes instead of squeezing the time.
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                Modifier.padding(vertical = 4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(clock(slot.time), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                lateText(slot, now)?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            }
            AnimatedVisibility(slot.open.size > 1, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                Button(
                    onClick = onTakeAll,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.onDue, contentColor = colors.due),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(rememberTakeAllLabel(slot)) }
            }
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) { Doses(slot, enabled = true, onToggle, onOpen) }
    }
}

/** Every dose of the day as a small pocket under its time. The rows below carry the same facts as text. */
@Composable
private fun DayAsPack(slots: List<DoseSlot>, finished: Boolean) {
    val ink = LocalContentColor.current
    val wave = remember { Animatable(0f) }
    LaunchedEffect(finished) {
        wave.snapTo(0f)
        if (finished) wave.animateTo(1f, tween(1100, 250, LinearEasing))
    }
    FlowRow(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        var position = 0
        val count = slots.sumOf { it.doses.size }
        slots.forEach { slot ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    slot.doses.forEach { dose ->
                        val at = position++ / count.toFloat() * 0.6f
                        MiniPocket(
                            dose, ink, LocalDoseColors.current.panel,
                            Modifier.graphicsLayer {
                                val hop = sin(phase(wave.value, at, at + 0.4f) * PI.toFloat())
                                translationY = -hop * 9.dp.toPx()
                                scaleX = 1f + hop * 0.1f
                                scaleY = 1f + hop * 0.1f
                            }
                        )
                    }
                }
                Text(clock(slot.time), style = MaterialTheme.typography.labelSmall, modifier = Modifier.graphicsLayer { alpha = 0.86f })
            }
        }
    }
}

@Composable
private fun MiniPocket(dose: ScheduledDoseItem, ink: Color, panel: Color, modifier: Modifier) {
    val fill by animateFloatAsState(if (dose.status == DoseStatus.TAKEN) 1f else 0f, tween(450, easing = Settle), label = "pocket")
    Box(
        modifier.size(38.dp).drawBehind {
            drawCircle(ink.copy(alpha = 0.16f))
            drawCircle(ink, size.minDimension / 2f * fill)
        },
        contentAlignment = Alignment.Center
    ) {
        when (dose.status) {
            DoseStatus.SKIPPED -> Box(Modifier.size(12.dp, 3.dp).background(ink, CircleShape))
            else -> {
                if (fill < 1f) {
                    PillGlyph(dose.medication.formOrDefault, Color(dose.medication.colorArgb), Modifier.graphicsLayer { alpha = 1f - fill }, size = 23.dp)
                }
                Canvas(Modifier.size(38.dp)) { drawTick(panel, phase(fill, 0.3f, 1f), size.minDimension * 0.5f) }
            }
        }
    }
}

internal fun plural(count: Int, word: String): String = if (count == 1) word else "${word}s"

private fun lateText(slot: DoseSlot, now: LocalDateTime): String? {
    val lateBy = Duration.between(slot.doses.first().date.atTime(slot.time), now).toMinutes()
    return when {
        slot.doses.none { it.isDue(now) } -> null
        lateBy >= LATE_AFTER_MINUTES -> "${formatDuration(lateBy)} late"
        else -> "Due now"
    }
}

/** Keeps its last wording while the button fades out, rather than counting down to one. */
@Composable
private fun rememberTakeAllLabel(slot: DoseSlot): String {
    val label = if (slot.open.size == slot.doses.size) "Take all ${slot.open.size}" else "Take other ${slot.open.size}"
    var shown by remember { mutableStateOf(label) }
    if (slot.open.size > 1) shown = label
    return shown
}

@Composable
private fun SlotGroup(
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
private fun Doses(slot: DoseSlot, enabled: Boolean, onToggle: (ScheduledDoseItem) -> Unit, onOpen: (ScheduledDoseItem) -> Unit) {
    Column {
        slot.doses.forEachIndexed { index, dose ->
            if (index > 0) RowDivider(20)
            DoseRow(dose, enabled, onToggle = { onToggle(dose) }, onOpen = { onOpen(dose) })
        }
    }
}

@Composable
private fun DoseRow(dose: ScheduledDoseItem, enabled: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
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

@Composable
private fun prnWarning(status: PrnMedicationStatus): String? {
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
private fun PrnRow(status: PrnMedicationStatus, isToday: Boolean, onLog: () -> Unit, onOpen: () -> Unit) {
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

/** A quiet card on Today. It sits under what's due, because a dose matters more than an update. */
@Composable
private fun UpdateCard(update: AvailableUpdate, onUpdate: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        FlowRow(
            Modifier.padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text("Version ${update.version} is available", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 8.dp))
            Row {
                TextButton(onClick = onLater) { Text("Later") }
                Button(onClick = onUpdate) { Text("Update") }
            }
        }
    }
}