package io.aravind9643.medtrack

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.aravind9643.core.lock.LockScreen
import io.aravind9643.medtrack.ui.navigation.MedTrackAppUi
import io.aravind9643.medtrack.ui.theme.MedTrackTheme
import io.aravind9643.medtrack.viewmodel.MainViewModel

/** A FragmentActivity, because the unlock prompt needs one. */
class MainActivity : FragmentActivity() {
    private val app get() = application as MedTrackApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val theme by app.themeStore.settings.collectAsStateWithLifecycle()
            val locked by app.lock.isLocked.collectAsStateWithLifecycle()

            MedTrackTheme(theme) {
                if (locked) LockScreen(onUnlock = app.lock::unlock, title = "MedTrack is locked")
                else MedTrackAppUi(uiState = uiState, viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.lock.onStart()
    }

    override fun onStop() {
        app.lock.onStop()
        super.onStop()
    }
}