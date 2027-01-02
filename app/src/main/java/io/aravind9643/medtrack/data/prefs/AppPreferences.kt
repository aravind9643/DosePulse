package io.aravind9643.medtrack.data.prefs

import android.content.Context
import io.aravind9643.core.ui.theme.ThemeMode
import io.aravind9643.core.ui.theme.ThemeSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserPreferences(
    val remindersEnabled: Boolean = true,
    val refillAlertsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val snoozeMinutes: Int = 10,
    val userName: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val autoUpdateCheck: Boolean = true,
    /** The version of an update the user put off; not offered on Today again. */
    val dismissedUpdate: String = ""
)

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<UserPreferences> = _state.asStateFlow()

    private fun readState(): UserPreferences {
        return UserPreferences(
            remindersEnabled = prefs.getBoolean(KEY_REMINDERS_ENABLED, true),
            refillAlertsEnabled = prefs.getBoolean(KEY_REFILL_ALERTS_ENABLED, true),
            biometricLockEnabled = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false),
            snoozeMinutes = prefs.getInt(KEY_SNOOZE_MINUTES, 10),
            userName = prefs.getString(KEY_USER_NAME, "") ?: "",
            hasCompletedOnboarding = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
            autoUpdateCheck = prefs.getBoolean(KEY_AUTO_UPDATE, true),
            dismissedUpdate = prefs.getString(KEY_DISMISSED_UPDATE, "") ?: ""
        )
    }

    /** The look chosen in MedTrack 1.0, so the shared theme can start from it. */
    fun legacyTheme() = ThemeSettings(
        mode = when (prefs.getString(KEY_THEME_MODE, null)) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        },
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)
    )

    fun setRemindersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDERS_ENABLED, enabled).apply()
        _state.value = readState()
    }

    fun setRefillAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REFILL_ALERTS_ENABLED, enabled).apply()
        _state.value = readState()
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply()
        _state.value = readState()
    }

    fun setSnoozeMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_SNOOZE_MINUTES, minutes).apply()
        _state.value = readState()
    }

    fun setUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name.trim()).apply()
        _state.value = readState()
    }

    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, completed).apply()
        _state.value = readState()
    }

    fun setAutoUpdateCheck(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
        _state.value = readState()
    }

    fun setDismissedUpdate(version: String) {
        prefs.edit().putString(KEY_DISMISSED_UPDATE, version).apply()
        _state.value = readState()
    }

    var lastUpdateCheckMillis: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    companion object {
        private const val PREFS_NAME = "dosepulse_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
        private const val KEY_REFILL_ALERTS_ENABLED = "refill_alerts_enabled"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        private const val KEY_SNOOZE_MINUTES = "snooze_minutes"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_AUTO_UPDATE = "auto_update_check"
        private const val KEY_DISMISSED_UPDATE = "dismissed_update_version"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_ONBOARDING_DONE = "has_completed_onboarding"
    }
}
