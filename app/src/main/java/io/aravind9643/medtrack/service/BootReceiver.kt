package io.aravind9643.medtrack.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.aravind9643.medtrack.MedTrackApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val app = context.applicationContext as? MedTrackApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = app.preferences.state.value.remindersEnabled
                val meds = app.repository.getActiveMedicationsOnce()
                AlarmScheduler.rescheduleAll(context, meds, enabled)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
