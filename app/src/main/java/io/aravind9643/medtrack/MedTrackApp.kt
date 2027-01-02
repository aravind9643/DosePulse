package io.aravind9643.medtrack

import android.app.Application
import io.aravind9643.medtrack.data.local.AppDatabase
import io.aravind9643.medtrack.data.prefs.AppPreferences
import io.aravind9643.medtrack.data.repository.MedicationRepository
import io.aravind9643.medtrack.notifications.NotificationHelper
import io.aravind9643.core.ui.theme.ThemeStore
import io.aravind9643.core.update.AppUpdater

class MedTrackApp : Application() {
    lateinit var database: AppDatabase
        private set

    lateinit var repository: MedicationRepository
        private set

    lateinit var preferences: AppPreferences
        private set

    /** Starts from the theme and wallpaper-colour choice made in 1.0, so nobody loses it. */
    val themeStore: ThemeStore by lazy { ThemeStore(this, preferences.legacyTheme()) }

    val updater: AppUpdater by lazy { AppUpdater(this, "aravind9643/medtrack-android", "MedTrack", BuildConfig.VERSION_NAME) }

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = MedicationRepository(database)
        preferences = AppPreferences(this)
        NotificationHelper.ensureChannel(this)
    }
}
