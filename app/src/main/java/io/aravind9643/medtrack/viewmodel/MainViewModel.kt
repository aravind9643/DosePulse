package io.aravind9643.medtrack.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.aravind9643.medtrack.BuildConfig
import io.aravind9643.medtrack.MedTrackApp
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.AdherenceSummary
import io.aravind9643.medtrack.data.model.DayStripStatus
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.InsightsPeriod
import io.aravind9643.medtrack.data.model.LowStockAlert
import io.aravind9643.medtrack.data.model.PrnMedicationStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.data.model.isLowStock
import io.aravind9643.medtrack.data.prefs.UserPreferences
import io.aravind9643.medtrack.data.repository.AdherenceCalculator
import io.aravind9643.medtrack.notifications.AlarmScheduler
import io.aravind9643.medtrack.notifications.NotificationHelper
import io.aravind9643.medtrack.widget.DosePulseWidgetUpdater
import io.aravind9643.core.update.AvailableUpdate
import io.aravind9643.core.update.UpdateState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val UPDATE_CHECK_INTERVAL = 24 * 60 * 60 * 1000L

data class UiEvent(
    val message: String,
    val undoAction: (() -> Unit)? = null
)

data class MedTrackUiState(
    val isLoaded: Boolean = false,
    val now: LocalDateTime = LocalDateTime.now(),
    val selectedDate: LocalDate = now.toLocalDate(),
    val insightsPeriod: InsightsPeriod = InsightsPeriod.MONTH,
    val medications: List<MedicationEntity> = emptyList(),
    val allLogs: List<DoseLogEntity> = emptyList(),
    val selectedDaySchedule: List<ScheduledDoseItem> = emptyList(),
    val prnStatuses: List<PrnMedicationStatus> = emptyList(),
    val week: List<DayStripStatus> = emptyList(),
    val adherenceSummary: AdherenceSummary = AdherenceSummary(
        periodDays = 30,
        takenCount = 0,
        skippedCount = 0,
        missedCount = 0,
        totalScheduled = 0,
        currentStreakDays = 0,
        bestStreakDays = 0,
        dailyPoints = emptyList(),
        perMedication = emptyList()
    ),
    val preferences: UserPreferences = UserPreferences()
) {
    val today: LocalDate get() = now.toLocalDate()
    val lowStockCount: Int get() = medications.count { !it.isPaused && it.isLowStock }

    companion object {
        /** Pure derivation of everything on screen from stored data, the clock and the user's selections. */
        fun build(
            medications: List<MedicationEntity>,
            logs: List<DoseLogEntity>,
            preferences: UserPreferences,
            now: LocalDateTime,
            selectedDate: LocalDate = now.toLocalDate(),
            period: InsightsPeriod = InsightsPeriod.MONTH,
            firstDayOfWeek: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        ): MedTrackUiState = MedTrackUiState(
            isLoaded = true,
            now = now,
            selectedDate = selectedDate,
            insightsPeriod = period,
            medications = medications,
            allLogs = logs,
            selectedDaySchedule = AdherenceCalculator.buildScheduleForDate(selectedDate, medications, logs),
            prnStatuses = AdherenceCalculator.buildPrnStatusesForDate(
                date = selectedDate,
                medications = medications,
                logs = logs,
                nowMillis = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            ),
            week = AdherenceCalculator.buildDayStripStatuses(
                centerDate = selectedDate.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)),
                medications = medications,
                logs = logs,
                daysBefore = 0,
                daysAfter = 6
            ),
            adherenceSummary = AdherenceCalculator.calculateSummary(
                today = now.toLocalDate(),
                periodDays = period.days,
                medications = medications,
                logs = logs,
                now = now.toLocalTime()
            ),
            preferences = preferences
        )
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MedTrackApp
    private val repository = app.repository
    private val prefs = app.preferences

    /** Null follows today, so the screen rolls over at midnight by itself. */
    private val _selectedDate = MutableStateFlow<LocalDate?>(null)
    private val _insightsPeriod = MutableStateFlow(InsightsPeriod.MONTH)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val minuteTicker = flow {
        while (true) {
            val now = LocalDateTime.now()
            emit(now)
            delay(60_000L - (now.second * 1_000L + now.nano / 1_000_000L))
        }
    }

    private val selections = combine(_selectedDate, _insightsPeriod) { date, period -> date to period }

    val uiState: StateFlow<MedTrackUiState> = combine(
        repository.medications,
        repository.doseLogs,
        prefs.state,
        selections,
        minuteTicker
    ) { meds, logs, userPrefs, (date, period), _ ->
        val now = LocalDateTime.now()
        MedTrackUiState.build(
            medications = meds,
            logs = logs,
            preferences = userPrefs,
            now = now,
            selectedDate = date ?: now.toLocalDate(),
            period = period
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        // Real preferences from the first frame: no flash of onboarding, or of unlocked content.
        initialValue = MedTrackUiState(preferences = prefs.state.value)
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val activeMeds = repository.getActiveMedicationsOnce()
            AlarmScheduler.rescheduleAll(app, activeMeds, prefs.state.value.remindersEnabled)
            DosePulseWidgetUpdater.refresh(app)
        }
    }

    val updater = app.updater
    val updateState: StateFlow<UpdateState> = updater.state

    /** At most once a day. Development builds have a different key, so there is nothing for them to check. */
    fun checkForUpdatesIfDue(now: Long = System.currentTimeMillis()) {
        if (BuildConfig.DEBUG || !prefs.state.value.autoUpdateCheck) return
        if (updater.state.value != UpdateState.Idle && updater.state.value != UpdateState.UpToDate) return
        // A clock that was moved back must not switch checking off.
        if (now - prefs.lastUpdateCheckMillis in 0 until UPDATE_CHECK_INTERVAL) return
        prefs.lastUpdateCheckMillis = now
        viewModelScope.launch { updater.check() }
    }

    fun postponeUpdate(update: AvailableUpdate) = prefs.setDismissedUpdate(update.version)
    fun setAutoUpdateCheck(enabled: Boolean) = prefs.setAutoUpdateCheck(enabled)

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date.takeUnless { it == LocalDate.now() }
    }

    fun setInsightsPeriod(period: InsightsPeriod) {
        _insightsPeriod.value = period
    }

    /** Logs one or more doses in a single step, with a single undo. */
    fun markDoses(
        items: List<ScheduledDoseItem>,
        status: DoseStatus,
        note: String = "",
        loggedAtEpochMillis: Long? = null
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            items.forEach { item ->
                val alert = repository.logDose(
                    medicationId = item.medication.id,
                    dateEpochDay = item.date.toEpochDay(),
                    timeSlot = item.timeSlot,
                    status = status,
                    note = note,
                    loggedAtEpochMillis = loggedAtEpochMillis ?: item.defaultLogMillis()
                )
                // Dismiss any active notification for this dose slot when logged inside the app
                NotificationHelper.cancelForSlot(app, item.medication.id, item.timeSlot)
                notifyLowStock(alert)
            }
            DosePulseWidgetUpdater.refresh(app)

            val subject = items.singleOrNull()?.medication?.name ?: "${items.size} doses"
            val verb = if (status == DoseStatus.SKIPPED) "skipped" else "taken"
            _events.emit(UiEvent(message = "$subject $verb", undoAction = { undoDoses(items, announce = false) }))
        }
    }

    /** Now for today's doses; the scheduled time when filling in an earlier day. */
    private fun ScheduledDoseItem.defaultLogMillis(): Long =
        if (date.isBefore(LocalDate.now())) {
            date.atTime(scheduledTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } else {
            System.currentTimeMillis()
        }

    private fun notifyLowStock(alert: LowStockAlert?) {
        if (alert != null && prefs.state.value.refillAlertsEnabled) {
            NotificationHelper.showLowStockNotification(
                app,
                alert.medicationId,
                alert.medicationName,
                alert.stockCount
            )
        }
    }

    fun logPrnDose(
        medication: MedicationEntity,
        date: LocalDate,
        note: String = "",
        loggedAtEpochMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val alert = repository.logPrnDose(
                medicationId = medication.id,
                dateEpochDay = date.toEpochDay(),
                note = note,
                loggedAtEpochMillis = loggedAtEpochMillis
            )
            notifyLowStock(alert)
            DosePulseWidgetUpdater.refresh(app)
            _events.emit(UiEvent(message = "${medication.name} logged"))
        }
    }

    fun undoPrnLog(log: DoseLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.undoLogEntity(log)
            DosePulseWidgetUpdater.refresh(app)
            _events.emit(UiEvent(message = "Dose removed"))
        }
    }

    fun undoDoses(items: List<ScheduledDoseItem>, announce: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            items.forEach { item ->
                repository.undoDose(
                    medicationId = item.medication.id,
                    dateEpochDay = item.date.toEpochDay(),
                    timeSlot = item.timeSlot
                )
            }
            DosePulseWidgetUpdater.refresh(app)
            if (announce) {
                val subject = items.singleOrNull()?.medication?.name ?: "${items.size} doses"
                _events.emit(UiEvent(message = "$subject marked as not taken"))
            }
        }
    }

    fun saveMedication(medication: MedicationEntity, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val savedId = repository.saveMedication(medication)
            val savedEntity = medication.copy(id = savedId)
            AlarmScheduler.scheduleMedication(app, savedEntity, prefs.state.value.remindersEnabled)
            DosePulseWidgetUpdater.refresh(app)
            _events.emit(UiEvent(if (medication.id == 0L) "Added ${medication.name}" else "Updated ${medication.name}"))
            withContext(Dispatchers.Main) { onComplete() }
        }
    }

    fun deleteMedication(medication: MedicationEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmScheduler.cancelMedication(app, medication)
            repository.deleteMedication(medication)
            DosePulseWidgetUpdater.refresh(app)
            _events.emit(UiEvent("Deleted ${medication.name}"))
        }
    }

    fun togglePaused(medication: MedicationEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextPaused = !medication.isPaused
            repository.setPaused(medication, nextPaused)
            if (nextPaused) {
                AlarmScheduler.cancelMedication(app, medication)
            } else {
                AlarmScheduler.scheduleMedication(
                    app,
                    medication.copy(isPaused = false),
                    prefs.state.value.remindersEnabled
                )
            }
            DosePulseWidgetUpdater.refresh(app)
            _events.emit(UiEvent(if (nextPaused) "Paused ${medication.name}" else "Resumed ${medication.name}"))
        }
    }

    fun refillStock(medication: MedicationEntity, amount: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val alert = repository.adjustStock(medication, amount)
            notifyLowStock(alert)
            val label = if (amount >= 0) "Added $amount to ${medication.name}" else "${medication.name} supply updated"
            _events.emit(UiEvent(label))
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        prefs.setRemindersEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            val meds = repository.getActiveMedicationsOnce()
            AlarmScheduler.rescheduleAll(app, meds, enabled)
            _events.emit(UiEvent(if (enabled) "Reminders enabled" else "Reminders paused"))
        }
    }

    fun setRefillAlertsEnabled(enabled: Boolean) {
        prefs.setRefillAlertsEnabled(enabled)
        _events.tryEmit(UiEvent(if (enabled) "Refill alerts enabled" else "Refill alerts paused"))
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.setBiometricLockEnabled(enabled)
        _events.tryEmit(UiEvent(if (enabled) "App lock enabled" else "App lock disabled"))
    }

    fun setSnoozeMinutes(minutes: Int) {
        prefs.setSnoozeMinutes(minutes)
    }

    fun setUserName(name: String) {
        prefs.setUserName(name)
    }

    fun sendTestNotification() {
        NotificationHelper.showReminderNotification(
            context = app,
            notificationId = 9999,
            medicationId = -1L,
            medicationName = "Test Reminder",
            doseLabel = "Scheduled dose alert preview",
            timeSlot = "Now",
            epochDay = LocalDate.now().toEpochDay(),
            snoozeMinutes = prefs.state.value.snoozeMinutes
        )
        _events.tryEmit(UiEvent("Test reminder sent"))
    }

    fun clearAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            val meds = repository.getActiveMedicationsOnce()
            meds.forEach { AlarmScheduler.cancelMedication(app, it) }
            repository.clearAllData()
            DosePulseWidgetUpdater.refresh(app)
            _events.emit(UiEvent("All data cleared"))
        }
    }

    fun completeOnboarding(
        userName: String,
        remindersEnabled: Boolean
    ) {
        prefs.setUserName(userName)
        prefs.setRemindersEnabled(remindersEnabled)
        prefs.setOnboardingCompleted(true)
        viewModelScope.launch(Dispatchers.IO) {
            val meds = repository.getActiveMedicationsOnce()
            AlarmScheduler.rescheduleAll(app, meds, remindersEnabled)
        }
    }

    fun replayOnboarding() {
        prefs.setOnboardingCompleted(false)
    }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = repository.exportBackupJson()
            withContext(Dispatchers.Main) { onReady(json) }
        }
    }

    fun restoreBackup(jsonString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val count = repository.restoreBackupJson(jsonString)
                val activeMeds = repository.getActiveMedicationsOnce()
                AlarmScheduler.rescheduleAll(app, activeMeds, prefs.state.value.remindersEnabled)
                DosePulseWidgetUpdater.refresh(app)
                _events.emit(UiEvent("Restored $count medication${if (count == 1) "" else "s"}"))
            } catch (e: Exception) {
                _events.emit(UiEvent("Import failed: invalid backup file"))
            }
        }
    }

    fun exportClinicalCsv(onReady: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val csv = repository.exportClinicalCsv()
            withContext(Dispatchers.Main) { onReady(csv) }
        }
    }
}
