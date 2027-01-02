package io.aravind9643.medtrack.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onPick: (LocalTime) -> Unit,
    onRemove: (() -> Unit)? = null
) {
    val state = rememberTimePickerState(initial.hour, initial.minute, LocalIs24Hour.current)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = { Button(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("Set time") } },
        dismissButton = {
            if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove") }
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
