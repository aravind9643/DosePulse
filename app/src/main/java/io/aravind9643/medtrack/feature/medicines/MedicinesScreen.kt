package io.aravind9643.medtrack.feature.medicines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.CoreTopBar
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.SearchBox
import io.aravind9643.core.ui.motion.arrive
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.app.MedTrackUiState
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.daysOfSupply
import io.aravind9643.medtrack.data.model.isLowStock
import io.aravind9643.medtrack.feature.medicine.components.NONE
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.Notice
import io.aravind9643.medtrack.ui.components.PageList
import io.aravind9643.medtrack.ui.components.PillTile
import io.aravind9643.medtrack.ui.components.RowDivider
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.formOrDefault
import io.aravind9643.medtrack.ui.components.plural
import io.aravind9643.medtrack.util.formatDaysSummary
import io.aravind9643.medtrack.util.formatDoseQuantity
import io.aravind9643.medtrack.util.parseDaysCsv
import io.aravind9643.medtrack.util.parseTimesCsv
import java.time.LocalDate

/** Below this many medicines the whole list is visible at a glance and search is just clutter. */
private const val SEARCH_FROM = 7

@Composable
fun MedicinesScreen(
    uiState: MedTrackUiState,
    onOpen: (MedicationEntity) -> Unit,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by rememberSaveable { mutableStateOf("") }
    val meds = uiState.medications.sortedBy { it.name.lowercase() }
    val shown = query.trim().let { q ->
        if (q.isEmpty()) meds else meds.filter { med ->
            listOf(med.name, med.instructions, med.prescriberNotes).any { it.contains(q, ignoreCase = true) }
        }
    }
    val active = shown.filter { !it.isPaused }
    val attention = active.filter { it.attention(uiState.today) != null }
    val sections = listOf(
        "Needs attention" to attention,
        "Scheduled" to (active - attention.toSet()).filter { !it.isPrn },
        "As needed" to (active - attention.toSet()).filter { it.isPrn },
        "Paused" to shown.filter { it.isPaused }
    )

    Column(modifier.fillMaxSize()) {
        CoreTopBar("Medicines") {
            if (meds.isNotEmpty()) {
                Button(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(painterResource(R.drawable.ic_add), null, Modifier.padding(end = 6.dp).size(20.dp))
                    Text("Add")
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
            }
        }
        PageList(Modifier.weight(1f)) {
            if (!uiState.isLoaded) return@PageList
            if (meds.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.fillParentMaxHeight(0.8f), Alignment.Center) {
                        EmptyState(ImageVector.vectorResource(R.drawable.ic_pill), "No medicines yet", "Add tablets, liquids, inhalers or anything else you take, on a schedule or as needed.", action = "Add medicine", onAction = onAdd, fill = false)
                    }
                }
                return@PageList
            }
            if (meds.size >= SEARCH_FROM) {
                item(key = "search") {
                    SearchBox(query, { query = it }, "Search name, notes or doctor")
                }
                if (shown.isEmpty()) {
                    item(key = "no_match") {
                        EmptyState(ImageVector.vectorResource(R.drawable.ic_search), "No match for \"${query.trim()}\"", "Check the spelling, or clear the search.", fill = false)
                    }
                }
            }
            sections.filter { it.second.isNotEmpty() }.forEachIndexed { order, (title, list) ->
                item(key = title) {
                    Group(Modifier.animateItem().arrive(order), title = title) {
                        list.forEachIndexed { i, med ->
                            if (i > 0) RowDivider(82)
                            MedicineRow(med, uiState.today) { onOpen(med) }
                        }
                    }
                }
            }
        }
    }
}

/** Why a medicine needs attention, and whether it is urgent. */
internal fun MedicationEntity.attention(today: LocalDate): Pair<String, Boolean>? {
    val expiresIn = expiryDateEpochDay?.minus(today.toEpochDay())
    return when {
        expiresIn != null && expiresIn < 0 -> "Past its expiry date" to true
        trackInventory && stockCount == 0 -> "None left" to true
        isLowStock -> supplyText(this) to false
        expiresIn != null && expiresIn == 0L -> "Expires today" to false
        expiresIn != null && expiresIn <= 30 -> "Expires in $expiresIn ${plural(expiresIn.toInt(), "day")}" to false
        else -> null
    }
}

internal fun supplyText(med: MedicationEntity): String {
    val days = daysOfSupply(med)
    val left = "${med.stockCount} left"
    return if (days == null) left else "$left, about $days ${plural(days, "day")}"
}

@Composable
internal fun scheduleText(med: MedicationEntity): String = if (med.isPrn) {
    buildList {
        if (med.maxDailyDoses > 0) add("Up to ${med.maxDailyDoses} a day")
        if (med.minHoursBetweenDoses > 0) add("${med.minHoursBetweenDoses} h apart")
    }.joinToString(", ").ifEmpty { "When you need it" }
} else {
    val times = parseTimesCsv(med.timesCsv)
    val timeText = if (times.size > 3) "${times.size} times a day" else {
        val parts = mutableListOf<String>()
        for (time in times) parts += clock(time)
        parts.joinToString(", ")
    }
    "${formatDaysSummary(parseDaysCsv(med.daysOfWeekCsv))}, $timeText"
}

@Composable
private fun MedicineRow(med: MedicationEntity, today: LocalDate, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PillTile(med, Modifier.graphicsLayer { alpha = if (med.isPaused) 0.55f else 1f })
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                listOf(med.name, "${med.strength} ${med.unit}".takeIf { med.strength.isNotBlank() }?.trim()).filterNotNull().joinToString(" "),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (med.isPaused) formatDoseQuantity(med.doseQuantity, med.formOrDefault) + ", no reminders" else scheduleText(med),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val attention = med.attention(today)
            when {
                med.isPaused -> Unit
                attention != null -> Notice(attention.first, severe = attention.second)
                med.trackInventory -> Text(
                    supplyText(med),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
