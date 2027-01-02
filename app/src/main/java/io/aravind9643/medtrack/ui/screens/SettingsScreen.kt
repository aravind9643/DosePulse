package io.aravind9643.medtrack.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.aravind9643.medtrack.BuildConfig
import io.aravind9643.medtrack.notifications.AlarmScheduler
import io.aravind9643.medtrack.ui.components.PageList
import io.aravind9643.medtrack.ui.components.Wordmark
import io.aravind9643.medtrack.ui.components.arrive
import io.aravind9643.medtrack.viewmodel.MedTrackUiState
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.AppearanceSection
import io.aravind9643.core.ui.components.ChoiceDialog
import io.aravind9643.core.ui.components.ConfirmDialog
import io.aravind9643.core.ui.components.CoreTopBar
import io.aravind9643.core.ui.components.SectionLabel
import io.aravind9643.core.ui.components.SwitchRow
import io.aravind9643.core.ui.components.TextDialog
import io.aravind9643.core.ui.theme.ThemeSettings
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.core.update.UpdateDialog
import io.aravind9643.core.update.UpdateRow
import io.aravind9643.core.update.UpdateState

class SettingsActions(
    val onTheme: (ThemeSettings) -> Unit = {},
    val onReminders: (Boolean) -> Unit = {},
    val onRefillAlerts: (Boolean) -> Unit = {},
    val onAppLock: (Boolean) -> Unit = {},
    val onSnoozeMinutes: (Int) -> Unit = {},
    val onUserName: (String) -> Unit = {},
    val onRequestNotifications: () -> Unit = {},
    val onTestNotification: () -> Unit = {},
    val onSaveBackup: () -> Unit = {},
    val onRestoreBackup: () -> Unit = {},
    val onShareBackup: () -> Unit = {},
    val onShareReport: () -> Unit = {},
    val onClearData: () -> Unit = {},
    val onReplayIntro: () -> Unit = {},
    val onAutoUpdate: (Boolean) -> Unit = {}
)

private enum class SettingsDialog { NAME, SNOOZE, RESTORE, CLEAR }

@Composable
fun SettingsScreen(
    uiState: MedTrackUiState,
    actions: SettingsActions,
    theme: ThemeSettings = ThemeSettings(),
    updater: AppUpdater? = null,
    update: UpdateState = UpdateState.Idle,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = uiState.preferences
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }

    // Re-read when returning from system settings, where these are changed.
    var notificationsAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var exactAlarms by remember { mutableStateOf(AlarmScheduler.canScheduleExactAlarms(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        exactAlarms = AlarmScheduler.canScheduleExactAlarms(context)
    }
    val canLock = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    Column(Modifier.fillMaxSize()) {
        CoreTopBar("Settings", onBack = onBack)
        PageList(spacing = 0) {
            item {
                val lateAlarms = !exactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                val rows = listOfNotNull(
                    "off".takeIf { !notificationsAllowed },
                    "late".takeIf { lateAlarms },
                    "doses", "refills", "snooze",
                    "test".takeIf { notificationsAllowed }
                )
                SettingsGroup(Modifier.arrive(0), "Reminders") {
                    rows.forEachIndexed { i, row ->
                        when (row) {
                            "off" -> ActionRow(
                                Icons.Rounded.NotificationsOff, "Notifications are off", i, rows.size,
                                subtitle = "MedTrack can't remind you until you allow them.",
                                titleColor = MaterialTheme.colorScheme.error,
                                trailing = { Button(onClick = actions.onRequestNotifications) { Text("Allow") } },
                                onClick = actions.onRequestNotifications
                            )
                            "late" -> {
                                val allow = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                                        )
                                    }
                                    Unit
                                }
                                ActionRow(
                                    Icons.Rounded.Warning, "Reminders may arrive late", i, rows.size,
                                    subtitle = "Allow exact alarms so they come on time.",
                                    titleColor = MaterialTheme.colorScheme.error,
                                    trailing = { Button(onClick = allow) { Text("Allow") } },
                                    onClick = allow
                                )
                            }
                            "doses" -> SwitchRow(
                                Icons.Rounded.Alarm, "Dose reminders", prefs.remindersEnabled, i, rows.size,
                                subtitle = "At each scheduled time", onChange = actions.onReminders
                            )
                            "refills" -> SwitchRow(
                                Icons.Rounded.Inventory2, "Refill reminders", prefs.refillAlertsEnabled, i, rows.size,
                                subtitle = "When a medicine is running low", onChange = actions.onRefillAlerts
                            )
                            "snooze" -> ActionRow(
                                Icons.Rounded.Snooze, "Snooze for", i, rows.size,
                                subtitle = "${prefs.snoozeMinutes} minutes", onClick = { dialog = SettingsDialog.SNOOZE }
                            )
                            "test" -> ActionRow(Icons.Rounded.NotificationsActive, "Send a test reminder", i, rows.size, onClick = actions.onTestNotification)
                        }
                    }
                }
            }
            item {
                SettingsGroup(Modifier.arrive(1), "You") {
                    ActionRow(Icons.Rounded.Person, "Your name", 0, 1, subtitle = prefs.userName.ifBlank { "Not set" }, onClick = { dialog = SettingsDialog.NAME })
                }
            }
            item { AppearanceSection(theme, actions.onTheme, Modifier.arrive(2)) }
            item {
                SettingsGroup(Modifier.arrive(3), "Privacy") {
                    SwitchRow(
                        Icons.Rounded.Fingerprint, "App lock", prefs.biometricLockEnabled, 0, 1,
                        subtitle = if (canLock) "Ask for your fingerprint, face or PIN on opening" else "Set up a screen lock on this phone first",
                        enabled = canLock || prefs.biometricLockEnabled,
                        onChange = actions.onAppLock
                    )
                }
            }
            item {
                SettingsGroup(Modifier.arrive(4), "Your data") {
                    ActionRow(Icons.Rounded.Share, "Share report with your doctor", 0, 5, subtitle = "Dose history as a spreadsheet (CSV)", onClick = actions.onShareReport)
                    ActionRow(Icons.Rounded.Backup, "Save a backup", 1, 5, subtitle = "Medicines and history, in a file you keep", onClick = actions.onSaveBackup)
                    ActionRow(Icons.Rounded.Send, "Send a backup", 2, 5, subtitle = "Through another app", onClick = actions.onShareBackup)
                    ActionRow(Icons.Rounded.Restore, "Restore from a backup", 3, 5, subtitle = "Replaces everything in MedTrack now", onClick = {
                        if (uiState.medications.isEmpty()) actions.onRestoreBackup() else dialog = SettingsDialog.RESTORE
                    })
                    ActionRow(
                        Icons.Rounded.DeleteForever, "Delete all data", 4, 5,
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = { dialog = SettingsDialog.CLEAR }
                    )
                }
            }
            item {
                SettingsGroup(Modifier.arrive(5), "App updates") {
                    if (updater != null) UpdateRow(updater, update, BuildConfig.VERSION_NAME, 0, 2)
                    SwitchRow(
                        Icons.Rounded.Autorenew, "Check automatically", prefs.autoUpdateCheck,
                        if (updater != null) 1 else 0, if (updater != null) 2 else 1,
                        subtitle = "Once a day, from GitHub. Nothing about you or your medicines is sent.",
                        onChange = actions.onAutoUpdate
                    )
                }
            }
            item {
                Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Wordmark()
                    Text(
                        "Version ${BuildConfig.VERSION_NAME}. Works offline; your health data stays on this phone unless you share it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(onClick = actions.onReplayIntro) { Text("Show the intro again") }
                }
            }
        }
    }

    if (updater != null) UpdateDialog(updater, update)

    val close = { dialog = null }
    when (dialog) {
        SettingsDialog.NAME -> TextDialog("Your name", "First name", "Save", initial = prefs.userName, onDismiss = close, onConfirm = actions.onUserName)
        SettingsDialog.SNOOZE -> ChoiceDialog("Snooze for", listOf(5, 10, 15, 30), prefs.snoozeMinutes, { "$it minutes" }, close, actions.onSnoozeMinutes)
        SettingsDialog.RESTORE -> ConfirmDialog(
            title = "Replace everything?",
            message = "The backup replaces all medicines and history in MedTrack now. Save a backup of what's here first if you might want it back.",
            confirm = "Choose a file",
            onDismiss = close,
            onConfirm = actions.onRestoreBackup
        )
        SettingsDialog.CLEAR -> ConfirmDialog(
            title = "Delete all data?",
            message = "Every medicine, reminder and logged dose is deleted from this phone. This can't be undone.",
            confirm = "Delete all",
            onDismiss = close,
            onConfirm = actions.onClearData
        )
        null -> Unit
    }
}

/** A heading over rows that share one rounded group. */
@Composable
private fun SettingsGroup(modifier: Modifier, title: String, rows: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionLabel(title)
        rows()
    }
}
