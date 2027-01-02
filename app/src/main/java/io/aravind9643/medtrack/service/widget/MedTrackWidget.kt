package io.aravind9643.medtrack.service.widget

import android.content.Context
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.aravind9643.core.format.formatClock
import io.aravind9643.core.ui.theme.Accent
import io.aravind9643.core.ui.theme.colorSchemeFrom
import io.aravind9643.medtrack.MainActivity
import io.aravind9643.medtrack.MedTrackApplication
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.repository.AdherenceCalculator
import io.aravind9643.medtrack.feature.today.components.Doses
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MedTrackWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MedTrackApplication
        val summary = withContext(Dispatchers.IO) {
            val meds = app.repository.getAllMedicationsOnce()
            val logs = app.repository.getAllLogsOnce()
            val schedule = AdherenceCalculator.buildScheduleForDate(LocalDate.now(), meds, logs)
            val taken = schedule.count { it.status == DoseStatus.TAKEN }
            val next = schedule.firstOrNull { it.status == DoseStatus.UPCOMING }
            Triple(taken, schedule.size, next?.let { "${it.medication.name}, ${formatClock(it.scheduledTime.hour, it.scheduledTime.minute, DateFormat.is24HourFormat(context))}" })
        }

        val useWallpaper = app.themeStore.settings.value.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        provideContent {
            val (taken, total, nextLabel) = summary
            GlanceTheme(if (useWallpaper) GlanceTheme.colors else ColorProviders(light = colorSchemeFrom(Accent.BLUE.seed, dark = false), dark = colorSchemeFrom(Accent.BLUE.seed, dark = true))) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.primary)
                        .cornerRadius(24.dp)
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            total == 0 -> "No doses today"
                            nextLabel != null -> nextLabel
                            taken == total -> "All done for today"
                            else -> "Nothing left for today"
                        },
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 2
                    )
                    if (total > 0) {
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = "$taken of $total taken",
                            style = TextStyle(color = GlanceTheme.colors.onPrimary, fontSize = 14.sp)
                        )
                    }
                }
            }
        }
    }
}

open class MedTrackWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MedTrackWidget()
}

object MedTrackWidgetUpdater {
    suspend fun refresh(context: Context) {
        runCatching {
            MedTrackWidget().updateAll(context)
        }
    }
}
