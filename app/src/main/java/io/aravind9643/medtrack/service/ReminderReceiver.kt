package io.aravind9643.medtrack.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.aravind9643.medtrack.MedTrackApplication
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.service.widget.MedTrackWidgetUpdater
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MedTrackApplication ?: return
        val medId = intent.getLongExtra(NotificationHelper.EXTRA_MED_ID, -1L)
        val medName = intent.getStringExtra(NotificationHelper.EXTRA_MED_NAME) ?: "Medication"
        val doseLabel = intent.getStringExtra(NotificationHelper.EXTRA_DOSE_LABEL) ?: "Scheduled dose"
        val timeSlot = intent.getStringExtra(NotificationHelper.EXTRA_TIME_SLOT) ?: "08:00"
        val epochDay = intent.getLongExtra(NotificationHelper.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
        val notificationId = intent.getIntExtra(
            NotificationHelper.EXTRA_NOTIFICATION_ID,
            NotificationHelper.notificationIdForSlot(medId, timeSlot)
        )

        when (intent.action) {
            NotificationHelper.ACTION_REMIND -> {
                val snoozeMinutes = app.preferences.state.value.snoozeMinutes
                NotificationHelper.showReminderNotification(
                    context = context,
                    notificationId = notificationId,
                    medicationId = medId,
                    medicationName = medName,
                    doseLabel = doseLabel,
                    timeSlot = timeSlot,
                    epochDay = epochDay,
                    snoozeMinutes = snoozeMinutes
                )
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val med = app.repository.getMedicationById(medId)
                        if (med != null) {
                            AlarmScheduler.scheduleMedication(
                                context,
                                med,
                                app.preferences.state.value.remindersEnabled
                            )
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            NotificationHelper.ACTION_TAKE -> {
                NotificationHelper.cancel(context, notificationId)
                if (medId > 0) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val alert = app.repository.logDose(
                                medicationId = medId,
                                dateEpochDay = epochDay,
                                timeSlot = timeSlot,
                                status = DoseStatus.TAKEN
                            )
                            if (alert != null && app.preferences.state.value.refillAlertsEnabled) {
                                NotificationHelper.showLowStockNotification(
                                    context,
                                    alert.medicationId,
                                    alert.medicationName,
                                    alert.stockCount
                                )
                            }
                            MedTrackWidgetUpdater.refresh(context)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }

            NotificationHelper.ACTION_SNOOZE -> {
                NotificationHelper.cancel(context, notificationId)
                val snoozeMinutes = intent.getIntExtra(NotificationHelper.EXTRA_SNOOZE_MINUTES, 10)
                if (medId > 0) {
                    AlarmScheduler.scheduleSnooze(
                        context = context,
                        medicationId = medId,
                        medicationName = medName,
                        doseLabel = doseLabel,
                        timeSlot = timeSlot,
                        epochDay = epochDay,
                        snoozeMinutes = snoozeMinutes
                    )
                }
            }
        }
    }
}
