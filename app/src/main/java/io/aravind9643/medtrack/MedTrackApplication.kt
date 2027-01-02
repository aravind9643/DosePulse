package io.aravind9643.medtrack

import android.app.Application
import io.aravind9643.core.lock.AppLock
import io.aravind9643.core.ui.intro.IntroStore
import io.aravind9643.core.ui.theme.ThemeStore
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.medtrack.data.local.AppDatabase
import io.aravind9643.medtrack.data.prefs.AppPreferences
import io.aravind9643.medtrack.data.repository.MedicationRepository
import io.aravind9643.medtrack.service.NotificationHelper

class MedTrackApplication : Application() {
    lateinit var database: AppDatabase
        private set

    lateinit var repository: MedicationRepository
        private set

    lateinit var preferences: AppPreferences
        private set

    /** Starts from the theme and wallpaper-colour choice made in 1.0, so nobody loses it. */
    val themeStore: ThemeStore by lazy { ThemeStore(this, preferences.legacyTheme()) }

    lateinit var lock: AppLock
        private set

    /** Whether the tour has been seen. Raise its version when the tour teaches something new. */
    val intro: IntroStore by lazy { IntroStore(this) }

    val updater: AppUpdater by lazy { AppUpdater(this, "aravind9643/medtrack-android", "MedTrack", BuildConfig.VERSION_NAME) }

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = MedicationRepository(database)
        preferences = AppPreferences(this)
        lock = AppLock(this)
        if (preferences.takeLegacyLock()) {
            lock.setEnabled(true)
            // A lock that was on before has to hold from the very first screen, like the old one did.
            lock.onStop()
            lock.onStart()
        }
        NotificationHelper.ensureChannels(this)
    }
}
