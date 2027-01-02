package io.aravind9643.medtrack.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.aravind9643.medtrack.MainActivity
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.data.model.formatClock
import java.time.LocalTime
import kotlin.math.abs

object NotificationHelper {
    const val CHANNEL_ID = "dosepulse_reminders"
    const val CHANNEL_NAME = "Dose reminders"
    const val REFILL_CHANNEL_ID = "dosepulse_refills"
    const val REFILL_CHANNEL_NAME = "Refill reminders"

    const val ACTION_TAKE = "io.aravind9643.medtrack.ACTION_TAKE_DOSE"
    const val ACTION_SNOOZE = "io.aravind9643.medtrack.ACTION_SNOOZE_DOSE"
    const val ACTION_REMIND = "io.aravind9643.medtrack.ACTION_REMIND_DOSE"

    const val EXTRA_MED_ID = "extra_med_id"
    const val EXTRA_MED_NAME = "extra_med_name"
    const val EXTRA_DOSE_LABEL = "extra_dose_label"
    const val EXTRA_TIME_SLOT = "extra_time_slot"
    const val EXTRA_EPOCH_DAY = "extra_epoch_day"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

    /** Safe to repeat: it refreshes the wording and leaves the user's own sound and priority choices alone. */
    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "When a dose is due."
                enableVibration(true)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                REFILL_CHANNEL_ID,
                REFILL_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "When a medicine is running low."
            }
        )
    }

    fun notificationIdForSlot(medicationId: Long, timeSlot: String): Int {
        val raw = (medicationId * 10007L + timeSlot.hashCode().toLong())
        return abs(raw.toInt()).coerceAtLeast(1)
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        medicationId: Long,
        medicationName: String,
        doseLabel: String,
        timeSlot: String,
        epochDay: Long,
        snoozeMinutes: Int
    ) {
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val takeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TAKE
            putExtra(EXTRA_MED_ID, medicationId)
            putExtra(EXTRA_TIME_SLOT, timeSlot)
            putExtra(EXTRA_EPOCH_DAY, epochDay)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val takePending = PendingIntent.getBroadcast(
            context,
            notificationId + 1_000_000,
            takeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(EXTRA_MED_ID, medicationId)
            putExtra(EXTRA_MED_NAME, medicationName)
            putExtra(EXTRA_DOSE_LABEL, doseLabel)
            putExtra(EXTRA_TIME_SLOT, timeSlot)
            putExtra(EXTRA_EPOCH_DAY, epochDay)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId + 2_000_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val due = runCatching { formatClock(LocalTime.parse(timeSlot), DateFormat.is24HourFormat(context)) }.getOrDefault(timeSlot)
        val text = "$doseLabel, due at $due"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_medtrack)
            .setContentTitle("Time for $medicationName")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(R.drawable.ic_check, "I've taken it", takePending)
            .addAction(R.drawable.ic_snooze, "Snooze $snoozeMinutes min", snoozePending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun showLowStockNotification(
        context: Context,
        medicationId: Long,
        medicationName: String,
        stockCount: Int
    ) {
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            abs(medicationId.toInt()) + 500_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (stockCount == 0) {
            "You have none left."
        } else {
            "$stockCount left. Time to plan a refill."
        }
        val notification = NotificationCompat.Builder(context, REFILL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_medtrack)
            .setContentTitle("$medicationName is running low")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(abs(medicationId.toInt()) + 500_000, notification)
        }
    }

    fun cancel(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    fun cancelForSlot(context: Context, medicationId: Long, timeSlot: String) {
        cancel(context, notificationIdForSlot(medicationId, timeSlot))
    }
}
