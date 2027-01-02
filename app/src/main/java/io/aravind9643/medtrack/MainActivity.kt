package io.aravind9643.medtrack

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.aravind9643.medtrack.ui.navigation.MedTrackAppUi
import io.aravind9643.medtrack.ui.theme.MedTrackTheme
import io.aravind9643.medtrack.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val themeStore = (application as MedTrackApp).themeStore
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val theme by themeStore.settings.collectAsStateWithLifecycle()

            MedTrackTheme(theme) {
                MedTrackAppUi(
                    uiState = uiState,
                    viewModel = viewModel
                )
            }
        }
    }
}
