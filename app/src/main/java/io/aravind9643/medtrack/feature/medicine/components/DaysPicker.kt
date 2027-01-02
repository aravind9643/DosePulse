@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.feature.medicine.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.util.formatDaysCsv
import io.aravind9643.medtrack.util.formatDaysSummary
import io.aravind9643.medtrack.util.parseDaysCsv
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun DaysPicker(daysCsv: String, onChange: (String) -> Unit) {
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
