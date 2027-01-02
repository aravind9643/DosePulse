@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.feature.medicine.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.TimeDialog
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.LocalIs24Hour
import io.aravind9643.medtrack.ui.components.RowDivider
import io.aravind9643.medtrack.ui.components.SettingRow
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.util.formatTimesCsv
import io.aravind9643.medtrack.util.parseTimesCsv
import java.time.LocalTime

/** Typical times for one to four doses a day; every one of them can be changed. */
internal val TIME_PRESETS = listOf(
    "Once" to "08:00",
    "Twice" to "08:00,20:00",
    "3 times" to "08:00,14:00,20:00",
    "4 times" to "08:00,12:00,16:00,20:00"
)

@Composable
internal fun TimesPicker(timesCsv: String, onChange: (String) -> Unit) {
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

internal const val NONE = -2

internal const val ADDING = -1
