package io.aravind9643.medtrack.feature.today.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.data.model.DayStripStatus
import io.aravind9643.medtrack.ui.components.DayMark
import io.aravind9643.medtrack.ui.components.DayPip
import io.aravind9643.medtrack.ui.components.Settle
import io.aravind9643.medtrack.ui.components.dayMark
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.first

@Composable
internal fun WeekStrip(days: List<DayStripStatus>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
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
internal fun WeekDays(week: List<DayStripStatus>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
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

internal fun Modifier.describedAs(description: String): Modifier =
    semantics(mergeDescendants = true) { contentDescription = description }
