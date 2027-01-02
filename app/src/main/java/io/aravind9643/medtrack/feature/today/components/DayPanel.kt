package io.aravind9643.medtrack.feature.today.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.data.model.DoseSlot
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.ui.components.FloodPanel
import io.aravind9643.medtrack.ui.components.PillGlyph
import io.aravind9643.medtrack.ui.components.Settle
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.drawPillBurst
import io.aravind9643.medtrack.ui.components.drawTick
import io.aravind9643.medtrack.ui.components.formOrDefault
import io.aravind9643.medtrack.ui.components.lateText
import io.aravind9643.medtrack.ui.components.minutes
import io.aravind9643.medtrack.ui.components.phase
import io.aravind9643.medtrack.ui.components.plural
import io.aravind9643.medtrack.ui.components.rememberCelebration
import io.aravind9643.medtrack.ui.components.rememberTakeAllLabel
import io.aravind9643.medtrack.ui.theme.LocalDoseColors
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.sin

/**
 * The state of the day in one look. Yellow holds what's due, ready to press. Once that's done the
 * panel floods blue and shows the day's whole pack, emptying as you go.
 */
@Composable
internal fun DayPanel(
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
            "In ${minutes(Duration.between(now, next.date.atTime(next.scheduledTime)).toMinutes())}. $taken of ${doses.size} taken so far."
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
internal fun DueDoses(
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
internal fun DayAsPack(slots: List<DoseSlot>, finished: Boolean) {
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
internal fun MiniPocket(dose: ScheduledDoseItem, ink: Color, panel: Color, modifier: Modifier) {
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
