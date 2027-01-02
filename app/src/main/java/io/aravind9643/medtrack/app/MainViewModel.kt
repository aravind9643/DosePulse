package io.aravind9643.medtrack.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.aravind9643.core.update.UpdateState
import io.aravind9643.medtrack.BuildConfig
import io.aravind9643.medtrack.MedTrackApplication
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.InsightsPeriod
import io.aravind9643.medtrack.data.model.LowStockAlert
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.service.AlarmScheduler
import io.aravind9643.medtrack.service.NotificationHelper
import io.aravind9643.medtrack.service.widget.MedTrackWidgetUpdater
import io.aravind9643.medtrack.ui.components.clock
import io.aravind9643.medtrack.ui.components.minutes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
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

internal const val UPDATE_CHECK_INTERVAL = 24 * 60 * 60 * 1000L

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MedTrackApplication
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
            MedTrackWidgetUpdater.refresh(app)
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
            MedTrackWidgetUpdater.refresh(app)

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
            MedTrackWidgetUpdater.refresh(app)
            _events.emit(UiEvent(message = "${medication.name} logged"))
        }
    }

    fun undoPrnLog(log: DoseLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.undoLogEntity(log)
            MedTrackWidgetUpdater.refresh(app)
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
            MedTrackWidgetUpdater.refresh(app)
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
            MedTrackWidgetUpdater.refresh(app)
            _events.emit(UiEvent(if (medication.id == 0L) "Added ${medication.name}" else "Updated ${medication.name}"))
            withContext(Dispatchers.Main) { onComplete() }
        }
    }

    fun deleteMedication(medication: MedicationEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmScheduler.cancelMedication(app, medication)
            repository.deleteMedication(medication)
            MedTrackWidgetUpdater.refresh(app)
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
            MedTrackWidgetUpdater.refresh(app)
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
            MedTrackWidgetUpdater.refresh(app)
            _events.emit(UiEvent("All data cleared"))
        }
    }

    private val _showIntro = MutableStateFlow(app.intro.shouldShow)
    /** True while the tour shows: the first time, and when asked for again from Settings. */
    val showIntro: StateFlow<Boolean> = _showIntro

    fun replayIntro() {
        _showIntro.value = true
    }

    /** The tour's last page set these. It is seen now, on Skip too. */
    fun finishIntro(
        userName: String,
        remindersEnabled: Boolean
    ) {
        app.intro.markSeen()
        _showIntro.value = false
        prefs.setUserName(userName)
        prefs.setRemindersEnabled(remindersEnabled)
        viewModelScope.launch(Dispatchers.IO) {
            val meds = repository.getActiveMedicationsOnce()
            AlarmScheduler.rescheduleAll(app, meds, remindersEnabled)
        }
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
                MedTrackWidgetUpdater.refresh(app)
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
