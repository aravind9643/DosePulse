package io.aravind9643.medtrack.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.data.model.formatDoseQuantity
import io.aravind9643.medtrack.data.model.parseDaysCsv
import io.aravind9643.medtrack.data.model.parseTimesCsv
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object AlarmScheduler {

    fun scheduleMedication(context: Context, medication: MedicationEntity, globalEnabled: Boolean) {
        cancelMedication(context, medication)
        if (!globalEnabled || medication.isPaused || medication.isPrn || !medication.remindersEnabled) return

        val allowedDays = parseDaysCsv(medication.daysOfWeekCsv).toSet()
        if (allowedDays.isEmpty()) return

        val times = parseTimesCsv(medication.timesCsv)
        val form = runCatching { MedicationForm.valueOf(medication.form) }.getOrDefault(MedicationForm.TABLET)
        val doseLabel = buildString {
            append(formatDoseQuantity(medication.doseQuantity, form))
            if (medication.strength.isNotBlank()) {
                append(" (${medication.strength} ${medication.unit})")
            }
        }

        times.forEach { time ->
            val nextDateTime = findNextOccurrence(time, allowedDays)
            val triggerAtMillis = nextDateTime
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            val slot = "%02d:%02d".format(time.hour, time.minute)
            val requestCode = NotificationHelper.notificationIdForSlot(medication.id, slot)

            scheduleExactOrFallback(
                context = context,
                requestCode = requestCode,
                triggerAtMillis = triggerAtMillis,
                medicationId = medication.id,
                medicationName = medication.name,
                doseLabel = doseLabel,
                timeSlot = slot,
                epochDay = nextDateTime.toLocalDate().toEpochDay()
            )
        }
    }

    fun scheduleSnooze(
        context: Context,
        medicationId: Long,
        medicationName: String,
        doseLabel: String,
        timeSlot: String,
        epochDay: Long,
        snoozeMinutes: Int
    ) {
        val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        val requestCode = NotificationHelper.notificationIdForSlot(medicationId, timeSlot)
        scheduleExactOrFallback(
            context = context,
            requestCode = requestCode,
            triggerAtMillis = triggerAtMillis,
            medicationId = medicationId,
            medicationName = medicationName,
            doseLabel = doseLabel,
            timeSlot = timeSlot,
            epochDay = epochDay
        )
    }

    fun cancelMedication(context: Context, medication: MedicationEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        parseTimesCsv(medication.timesCsv).forEach { time ->
            val slot = "%02d:%02d".format(time.hour, time.minute)
            val requestCode = NotificationHelper.notificationIdForSlot(medication.id, slot)
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = NotificationHelper.ACTION_REMIND
            }
            val pending = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
            NotificationHelper.cancel(context, requestCode)
        }
    }

    fun rescheduleAll(
        context: Context,
        medications: List<MedicationEntity>,
        globalEnabled: Boolean
    ) {
        medications.forEach { scheduleMedication(context, it, globalEnabled) }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    private fun scheduleExactOrFallback(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        medicationId: Long,
        medicationName: String,
        doseLabel: String,
        timeSlot: String,
        epochDay: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = NotificationHelper.ACTION_REMIND
            putExtra(NotificationHelper.EXTRA_MED_ID, medicationId)
            putExtra(NotificationHelper.EXTRA_MED_NAME, medicationName)
            putExtra(NotificationHelper.EXTRA_DOSE_LABEL, doseLabel)
            putExtra(NotificationHelper.EXTRA_TIME_SLOT, timeSlot)
            putExtra(NotificationHelper.EXTRA_EPOCH_DAY, epochDay)
            putExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val useExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        try {
            if (useExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    private fun findNextOccurrence(time: LocalTime, allowedDays: Set<Int>): LocalDateTime {
        val now = LocalDateTime.now()
        val candidateDate = LocalDate.now()
        for (i in 0..7) {
            val date = candidateDate.plusDays(i.toLong())
            if (date.dayOfWeek.value in allowedDays) {
                val dt = LocalDateTime.of(date, time)
                if (dt.isAfter(now.plusSeconds(10))) {
                    return dt
                }
            }
        }
        return LocalDateTime.of(candidateDate.plusDays(1), time)
    }
}
