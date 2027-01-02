package io.aravind9643.medtrack.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.ui.components.BlisterCell
import io.aravind9643.medtrack.ui.components.Group
import io.aravind9643.medtrack.ui.components.SettingRow
import io.aravind9643.medtrack.ui.components.Wordmark
import io.aravind9643.medtrack.ui.components.arrive
import io.aravind9643.medtrack.ui.theme.LocalDoseColors
import io.aravind9643.core.ui.motion.PageSwitch

private val DEMO_PILLS = listOf(
    MedicationForm.TABLET to 0xFF2F6FED, MedicationForm.CAPSULE to 0xFFE8590C, MedicationForm.TABLET to 0xFFF2B705,
    MedicationForm.CAPSULE to 0xFF0C8599, MedicationForm.TABLET to 0xFFD6336C, MedicationForm.CAPSULE to 0xFF7A4FD0
)

/** Two screens: learn the one gesture the app is built on, then set up reminders. */
@Composable
fun OnboardingScreen(
    initialUserName: String,
    initialRemindersEnabled: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onFinish: (userName: String, remindersEnabled: Boolean) -> Unit,
    initialSetup: Boolean = false
) {
    var setup by rememberSaveable { mutableStateOf(initialSetup) }
    var name by rememberSaveable { mutableStateOf(initialUserName) }
    var reminders by rememberSaveable { mutableStateOf(initialRemindersEnabled) }
    BackHandler(enabled = setup) { setup = false }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PageSwitch(setup, { if (it) 1 else 0 }, Modifier.weight(1f).widthIn(max = 560.dp)) { second ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically)
                ) {
                    if (second) Setup(name, { name = it }, reminders, { reminders = it }) else Intro()
                }
            }
            Button(
                onClick = {
                    if (!setup) setup = true else {
                        if (reminders) onRequestNotificationPermission()
                        onFinish(name.trim(), reminders)
                    }
                },
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(24.dp).heightIn(min = 56.dp)
            ) { Text(if (setup) "Start using MedTrack" else "Next") }
        }
    }
}

@Composable
private fun Intro() {
    val taken = remember { mutableStateListOf(0, 1) }
    Wordmark(Modifier.arrive(0))
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = LocalDoseColors.current.due,
        modifier = Modifier.fillMaxWidth().arrive(0)
    ) {
        Column(Modifier.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            DEMO_PILLS.chunked(3).forEachIndexed { row, pills ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    pills.forEachIndexed { col, (form, color) ->
                        val i = row * 3 + col
                        BlisterCell(
                            form = form,
                            color = Color(color),
                            status = if (i in taken) DoseStatus.TAKEN else DoseStatus.UPCOMING,
                            label = "Example pill ${i + 1}",
                            enabled = true,
                            onToggle = { if (!taken.remove(i)) taken.add(i) },
                            modifier = Modifier.arrive(i + 1),
                            size = 84.dp
                        )
                    }
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Press the pill.\nThat's the whole job.",
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            "MedTrack lays out each day like a blister pack. Try one: press when you've taken it, press again to undo.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Setup(name: String, onName: (String) -> Unit, reminders: Boolean, onReminders: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Never wonder if you took it", style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
        Text(
            "There's no account. Your medicines and history stay on this phone unless you share them.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Group {
        SettingRow(
            "Remind me when a dose is due",
            "Android will ask you to allow notifications next",
            trailing = { Switch(reminders, onReminders) }
        )
    }
    OutlinedTextField(
        value = name,
        onValueChange = onName,
        label = { Text("First name (optional)") },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    )
}
