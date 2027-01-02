package io.aravind9643.medtrack.feature.intro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.SwitchRow
import io.aravind9643.core.ui.intro.Intro
import io.aravind9643.core.ui.intro.IntroPage
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.ui.components.BlisterCell
import io.aravind9643.medtrack.ui.theme.LocalDoseColors

private val DEMO_PILLS = listOf(
    MedicationForm.TABLET to 0xFF2F6FED, MedicationForm.CAPSULE to 0xFFE8590C, MedicationForm.TABLET to 0xFFF2B705,
    MedicationForm.CAPSULE to 0xFF0C8599, MedicationForm.TABLET to 0xFFD6336C, MedicationForm.CAPSULE to 0xFF7A4FD0
)

/**
 * The tour MedTrack opens with: the one gesture the app is built on (tried on a real pack), reminders, history,
 * refills, and last the reminders switch and a name.
 */
@Composable
fun IntroScreen(
    initialUserName: String,
    initialRemindersEnabled: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onFinish: (userName: String, remindersEnabled: Boolean) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialUserName) }
    var reminders by rememberSaveable { mutableStateOf(initialRemindersEnabled) }
    val pages = listOf(
        IntroPage(
            "Press the pill",
            "Each day is laid out like a blister pack. Try it: press a pill when you've taken it, press again to undo.",
            visual = { PackDemo() }
        ),
        IntroPage(
            "Reminders that wait for you",
            "When a dose is due, your phone tells you. Mark it taken or snooze it right from the notification.",
            Icons.Rounded.NotificationsActive
        ),
        IntroPage(
            "See how you're doing",
            "History shows every dose you took or missed, and makes a report you can share with your doctor.",
            Icons.Rounded.Insights
        ),
        IntroPage(
            "Never run out",
            "Tell MedTrack how many you have and it counts down as you take them, then warns you before you run low or a pack expires.",
            Icons.Rounded.Inventory2
        ),
        IntroPage(
            "Let's set up",
            "There's no account. Your medicines and history stay on this phone unless you share them.",
            Icons.Rounded.Alarm,
            content = {
                SwitchRow(Icons.Rounded.NotificationsActive, "Remind me when a dose is due", reminders, 0, 1, subtitle = "Android asks to allow notifications") { on ->
                    reminders = on
                    if (on) onRequestNotificationPermission()
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("First name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
            }
        )
    )
    Intro(pages, onFinish = { onFinish(name.trim(), reminders) }, finishLabel = "Start using MedTrack")
}

/** A small pack to try the gesture on. Two pills start out taken. */
@Composable
private fun PackDemo() {
    val taken = remember { mutableStateListOf(0, 1) }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = LocalDoseColors.current.due, modifier = Modifier.widthIn(max = 320.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            DEMO_PILLS.chunked(3).forEachIndexed { row, pills ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    pills.forEachIndexed { col, (form, color) ->
                        val i = row * 3 + col
                        BlisterCell(
                            form = form,
                            color = Color(color),
                            status = if (i in taken) DoseStatus.TAKEN else DoseStatus.UPCOMING,
                            label = "Example pill ${i + 1}",
                            enabled = true,
                            onToggle = { if (!taken.remove(i)) taken.add(i) },
                            size = 72.dp
                        )
                    }
                }
            }
        }
    }
}
