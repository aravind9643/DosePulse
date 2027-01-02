package io.aravind9643.medtrack.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Warning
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.aravind9643.core.lock.AppLock
import io.aravind9643.core.lock.LockRow
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.AppearanceSection
import io.aravind9643.core.ui.components.ChoiceDialog
import io.aravind9643.core.ui.components.ConfirmDialog
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.NoticeCard
import io.aravind9643.core.ui.components.NoticeTone
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.ui.components.SwitchRow
import io.aravind9643.core.ui.components.TextDialog
import io.aravind9643.core.ui.intro.TutorialRow
import io.aravind9643.core.ui.motion.arrive
import io.aravind9643.core.ui.notify.canPostNotifications
import io.aravind9643.core.ui.theme.ThemeSettings
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.core.update.UpdateDialog
import io.aravind9643.core.update.UpdateRow
import io.aravind9643.core.update.UpdateState
import io.aravind9643.medtrack.BuildConfig
import io.aravind9643.medtrack.app.MedTrackUiState
import io.aravind9643.medtrack.service.AlarmScheduler
import io.aravind9643.medtrack.ui.components.PageList
import io.aravind9643.medtrack.ui.components.Wordmark
import io.aravind9643.medtrack.ui.components.minutes

class SettingsActions(
    val onTheme: (ThemeSettings) -> Unit = {},
    val onReminders: (Boolean) -> Unit = {},
    val onRefillAlerts: (Boolean) -> Unit = {},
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
    lock: AppLock? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = uiState.preferences
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }

    // Re-read when returning from system settings, where these are changed.
    var notificationsAllowed by remember { mutableStateOf(canPostNotifications(context)) }
    var exactAlarms by remember { mutableStateOf(AlarmScheduler.canScheduleExactAlarms(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = canPostNotifications(context)
        exactAlarms = AlarmScheduler.canScheduleExactAlarms(context)
    }

    CorePage("Settings", onBack = onBack) { padding ->
        PageList(Modifier.padding(padding), spacing = 0) {
            if (!notificationsAllowed) {
                item {
                    NoticeCard(
                        Icons.Rounded.NotificationsOff, "Notifications are off", "MedTrack can't remind you until you allow them.",
                        Modifier.padding(top = 8.dp), tone = NoticeTone.Error, action = "Allow" to actions.onRequestNotifications
                    )
                }
            }
            if (!exactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    NoticeCard(
                        Icons.Rounded.Warning, "Reminders may arrive late", "Allow exact alarms so they come on time.",
                        Modifier.padding(top = 8.dp), tone = NoticeTone.Warning,
                        action = "Allow" to {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                            }
                            Unit
                        }
                    )
                }
            }
            item {
                val count = if (notificationsAllowed) 4 else 3
                SettingsGroup("Reminders", Modifier.arrive(0)) {
                    SwitchRow(Icons.Rounded.Alarm, "Dose reminders", prefs.remindersEnabled, 0, count, subtitle = "At each scheduled time", onChange = actions.onReminders)
                    SwitchRow(Icons.Rounded.Inventory2, "Refill reminders", prefs.refillAlertsEnabled, 1, count, subtitle = "When a medicine is running low", onChange = actions.onRefillAlerts)
                    ActionRow(Icons.Rounded.Snooze, "Snooze for", 2, count, subtitle = "${prefs.snoozeMinutes} minutes", onClick = { dialog = SettingsDialog.SNOOZE })
                    if (notificationsAllowed) ActionRow(Icons.Rounded.NotificationsActive, "Send a test reminder", 3, count, onClick = actions.onTestNotification)
                }
            }
            item {
                SettingsGroup("You", Modifier.arrive(1)) {
                    ActionRow(Icons.Rounded.Person, "Your name", 0, 1, subtitle = prefs.userName.ifBlank { "Not set" }, onClick = { dialog = SettingsDialog.NAME })
                }
            }
            item { AppearanceSection(theme, actions.onTheme, Modifier.arrive(2)) }
            if (lock != null) {
                item {
                    SettingsGroup("Privacy", Modifier.arrive(3)) { LockRow(lock, 0, 1) }
                }
            }
            item {
                SettingsGroup("Your data", Modifier.arrive(4)) {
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
                SettingsGroup("About", Modifier.arrive(5)) {
                    val count = if (updater != null) 3 else 2
                    if (updater != null) UpdateRow(updater, update, BuildConfig.VERSION_NAME, 0, count)
                    SwitchRow(
                        Icons.Rounded.Autorenew, "Check for updates automatically", prefs.autoUpdateCheck, count - 2, count,
                        subtitle = "Once a day, from GitHub. Nothing about you or your medicines is sent.",
                        onChange = actions.onAutoUpdate
                    )
                    TutorialRow(count - 1, count, actions.onReplayIntro)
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
            icon = Icons.Rounded.Restore,
            onConfirm = actions.onRestoreBackup
        )
        SettingsDialog.CLEAR -> ConfirmDialog(
            title = "Delete all data?",
            message = "Every medicine, reminder and logged dose is deleted from this phone. This can't be undone.",
            confirm = "Delete all",
            onDismiss = close,
            icon = Icons.Rounded.DeleteForever,
            destructive = true,
            onConfirm = actions.onClearData
        )
        null -> Unit
    }
}
