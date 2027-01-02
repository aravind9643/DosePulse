@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.feature.medicine.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.QuietButton
import io.aravind9643.medtrack.ui.components.SettingRow
import io.aravind9643.medtrack.util.formatExpiryLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun ExpiryPicker(expiry: Long?, today: LocalDate, onChange: (Long?) -> Unit) {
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
