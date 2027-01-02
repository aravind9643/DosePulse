package io.aravind9643.medtrack.feature.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.CoreTopBar
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.motion.arrive
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.app.MedTrackUiState
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.model.AdherenceSummary
import io.aravind9643.medtrack.data.model.DailyAdherencePoint
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.InsightsPeriod
import io.aravind9643.medtrack.feature.medicine.components.NONE
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.feature.today.components.WeekDays
import io.aravind9643.medtrack.ui.components.DayMark
import io.aravind9643.medtrack.ui.components.DayPip
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.PageList
import io.aravind9643.medtrack.ui.components.PillGlyph
import io.aravind9643.medtrack.ui.components.QuietButton
import io.aravind9643.medtrack.ui.components.RowDivider
import io.aravind9643.medtrack.ui.components.Segmented
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.dayMark
import io.aravind9643.medtrack.ui.components.formOrDefault
import io.aravind9643.medtrack.ui.components.loggedAt
import io.aravind9643.medtrack.ui.components.phase
import io.aravind9643.medtrack.ui.components.rememberGrowth
import io.aravind9643.medtrack.ui.theme.LocalDoseColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToInt

private const val RECENT_LOGS = 20

@Composable
fun HistoryScreen(
    uiState: MedTrackUiState,
    onSelectPeriod: (InsightsPeriod) -> Unit,
    onShareReport: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.adherenceSummary
    val meds = uiState.medications.associateBy { it.id }

    Column(modifier.fillMaxSize()) {
        CoreTopBar("History") {
            IconButton(onClick = onOpenSettings) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
            }
        }
        PageList(Modifier.weight(1f)) {
            if (!uiState.isLoaded) return@PageList
            if (uiState.allLogs.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.fillParentMaxHeight(0.8f), Alignment.Center) {
                        EmptyState(ImageVector.vectorResource(R.drawable.ic_history), "Your history starts with one dose", "Log a dose on Today and it's recorded here, ready to share with your doctor.", fill = false)
                    }
                }
                return@PageList
            }
            item(key = "period") {
                Segmented(InsightsPeriod.entries, uiState.insightsPeriod, { it.label }, onSelectPeriod)
            }
            if (summary.totalScheduled > 0) {
                item(key = "pack") { PackCard(summary, uiState.today, Modifier.arrive(1)) }
                if (summary.perTimeOfDay.size > 1) {
                    item(key = "times") {
                        Group(Modifier.arrive(2), title = "By time of day") {
                            Column(Modifier.padding(vertical = 6.dp)) {
                                summary.perTimeOfDay.forEach { RateRow(it.bucket.label, it.taken, it.total) }
                            }
                        }
                    }
                }
                item(key = "meds") {
                    Group(Modifier.arrive(3), title = "By medicine") {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            summary.perMedication.filter { it.total > 0 }.forEach { stat ->
                                RateRow(stat.medication.name, stat.taken, stat.total) {
                                    PillGlyph(stat.medication.formOrDefault, Color(stat.medication.colorArgb), size = 28.dp)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "report") {
                QuietButton(onClick = onShareReport, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(painterResource(R.drawable.ic_share), null, Modifier.padding(end = 8.dp).size(20.dp))
                    Text("Share report with your doctor")
                }
            }
            val recent = uiState.allLogs
                .sortedWith(compareByDescending<DoseLogEntity> { it.dateEpochDay }.thenByDescending { it.loggedAtEpochMillis })
                .take(RECENT_LOGS)
                .groupBy { it.dateEpochDay }
            recent.forEach { (epochDay, logs) ->
                item(key = "log_$epochDay") {
                    Group(title = dayTitle(LocalDate.ofEpochDay(epochDay), uiState.today)) {
                        logs.forEachIndexed { i, log ->
                            if (i > 0) RowDivider()
                            val skipped = log.status == DoseStatus.SKIPPED.name
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(meds[log.medicationId]?.name ?: "Deleted medicine", style = MaterialTheme.typography.titleSmall)
                                    if (log.note.isNotBlank()) {
                                        Text(log.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    if (skipped) "Skipped" else clock(log.loggedAt()),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun dayTitle(date: LocalDate, today: LocalDate) = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
}

@Composable
private fun PackCard(summary: AdherenceSummary, today: LocalDate, modifier: Modifier) {
    val colors = LocalDoseColors.current
    val percent by rememberGrowth(summary.adherencePercent.toFloat(), delayMillis = 120, durationMillis = 900)
    Surface(modifier = modifier, shape = MaterialTheme.shapes.extraLarge, color = colors.panel, contentColor = colors.onPanel) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column {
                Row(Modifier.semantics(mergeDescendants = true) {}) {
                    Text("${percent.roundToInt()}%", style = MaterialTheme.typography.displayLarge, modifier = Modifier.alignByBaseline())
                    Text("taken", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp).alignByBaseline())
                }
                val rest = buildList {
                    if (summary.skippedCount > 0) add("${summary.skippedCount} skipped")
                    if (summary.missedCount > 0) add("${summary.missedCount} not logged")
                }
                Text(
                    "${summary.takenCount} of ${summary.totalScheduled} doses" + if (rest.isEmpty()) "" else ". " + rest.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.graphicsLayer { alpha = 0.86f }
                )
            }
            // A new period is a new pack: it slides in and fills from the first day.
            AnimatedContent(
                targetState = summary.dailyPoints,
                contentKey = { it.size },
                transitionSpec = {
                    fadeIn(tween(240, 80)).togetherWith(fadeOut(tween(120))).using(SizeTransform { _, _ -> spring(0.85f, 320f) })
                },
                label = "period"
            ) { DayPack(it, today) }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Legend(DayMark.COMPLETE, "All")
                Legend(DayMark.PARTIAL, "Some")
                Legend(DayMark.MISSED, "None")
            }
            if (summary.currentStreakDays > 1) {
                Text(
                    "${summary.currentStreakDays} full days in a row" +
                        if (summary.bestStreakDays > summary.currentStreakDays) ". Your best here is ${summary.bestStreakDays}." else ", your best in this period.",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun PanelPip(mark: DayMark, size: Dp, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    DayPip(mark, modifier, size, color = ink, open = ink.copy(alpha = 0.55f), quiet = ink.copy(alpha = 0.3f))
}

@Composable
private fun Legend(mark: DayMark, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelPip(mark, 12.dp)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** The period laid out as a calendar pack: weekdays across, weeks down, one pocket per day. */
@Composable
private fun DayPack(points: List<DailyAdherencePoint>, today: LocalDate) {
    if (points.isEmpty()) return
    val byDate = points.associateBy { it.date }
    val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val start = points.first().date.with(TemporalAdjusters.previousOrSame(firstDay))
    val weeks = generateSequence(start) { it.plusWeeks(1) }.takeWhile { !it.isAfter(today) }.toList()
    val pip: Dp = when {
        weeks.size <= 2 -> 26.dp
        weeks.size <= 6 -> 22.dp
        else -> 14.dp
    }
    val fill by rememberGrowth(1f, delayMillis = 150, durationMillis = 1300)
    val full = points.count { it.total > 0 && it.taken >= it.total }
    val planned = points.count { it.total > 0 }
    Column(
        Modifier.clearAndSetSemantics { contentDescription = "All doses taken on $full of $planned days" },
        verticalArrangement = Arrangement.spacedBy(if (weeks.size > 6) 7.dp else 10.dp)
    ) {
        Row {
            Text("", Modifier.weight(1.3f))
            repeat(7) { i ->
                Text(
                    firstDay.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        weeks.forEachIndexed { index, week ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Name the month where it starts; otherwise the week's first date.
                val monthChange = index == 0 || week.month != weeks[index - 1].month
                Text(
                    if (monthChange) week.format(DateTimeFormatter.ofPattern("d MMM")) else if (weeks.size > 6) "" else week.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier.weight(1.3f)
                )
                repeat(7) { i ->
                    val date = week.plusDays(i.toLong())
                    val point = byDate[date]
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (point != null) {
                            PanelPip(
                                dayMark(point.taken, point.total, isFuture = false, isToday = date == today),
                                pip,
                                Modifier.graphicsLayer {
                                    val at = (index * 7 + i) / (weeks.size * 7f) * 0.75f
                                    val s = phase(fill, at, at + 0.25f)
                                    scaleX = s
                                    scaleY = s
                                }
                            )
                        } else {
                            Box(Modifier.size(pip))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RateRow(label: String, taken: Int, total: Int, leading: @Composable (() -> Unit)? = null) {
    val ratio by rememberGrowth(if (total == 0) 0f else taken / total.toFloat(), delayMillis = 250, durationMillis = 900)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row {
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(
                    "$taken of $total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 8.dp, max = 8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Box(Modifier.fillMaxWidth(ratio).heightIn(min = 8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
            }
        }
    }
}
