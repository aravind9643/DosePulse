package io.aravind9643.medtrack

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.aravind9643.core.ui.theme.ThemeMode
import io.aravind9643.core.ui.theme.ThemeSettings
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.core.update.AvailableUpdate
import io.aravind9643.core.update.UpdateState
import io.aravind9643.medtrack.app.AppTab
import io.aravind9643.medtrack.app.MedTrackUiState
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.feature.history.HistoryScreen
import io.aravind9643.medtrack.feature.intro.IntroScreen
import io.aravind9643.medtrack.feature.medicine.EditorStep
import io.aravind9643.medtrack.feature.medicine.MedicineDetailScreen
import io.aravind9643.medtrack.feature.medicine.MedicineEditorScreen
import io.aravind9643.medtrack.feature.medicines.MedicinesScreen
import io.aravind9643.medtrack.feature.settings.SettingsActions
import io.aravind9643.medtrack.feature.settings.SettingsScreen
import io.aravind9643.medtrack.feature.today.TodayScreen
import io.aravind9643.medtrack.feature.today.components.LogDoseForm
import io.aravind9643.medtrack.ui.components.BlisterCell
import io.aravind9643.medtrack.ui.components.BrandMark
import io.aravind9643.medtrack.ui.theme.MedTrackTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalTime

/** Renders every screen to app/build/screens. Fails if a screen can't compose or lay out. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w411dp-h800dp-420dpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shoot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            MedTrackTheme(ThemeSettings(mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT)) { content() }
        }
        compose.waitForIdle()
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Composable
    private fun Frame(tab: AppTab?, content: @Composable () -> Unit) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (tab != null) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        AppTab.entries.forEach {
                            NavigationBarItem(it == tab, {}, { Icon(painterResource(it.iconRes), null) }, label = { Text(stringResource(it.labelRes)) })
                        }
                    }
                }
            }
        ) { padding -> Box(Modifier.fillMaxSize().padding(padding)) { content() } }
    }

    @Composable
    private fun Today(state: MedTrackUiState) = Frame(AppTab.TODAY) {
        TodayScreen(state, {}, { _, _, _, _ -> }, {}, { _, _, _ -> }, {}, {}, {})
    }

    @Test fun today() = shoot("today") { Today(SampleData.state()) }
    @Test fun todayDark() = shoot("today-dark", dark = true) { Today(SampleData.state()) }
    @Test fun todayEmpty() = shoot("today-empty") { Today(SampleData.state(emptyList(), emptyList())) }
    @Test fun yesterday() = shoot("yesterday") { Today(SampleData.state(date = SampleData.today.minusDays(4))) }

    @Test @Config(fontScale = 2f)
    fun todayLargeText() = shoot("today-large-text") { Today(SampleData.state()) }

    @Test @Config(qualifiers = "w320dp-h640dp-320dpi")
    fun todaySmallPhone() = shoot("today-small") { Today(SampleData.state()) }

    @Test fun medicines() = shoot("medicines") { Frame(AppTab.MEDICINES) { MedicinesScreen(SampleData.state(), {}, {}, {}) } }
    @Test fun history() = shoot("history") { Frame(AppTab.HISTORY) { HistoryScreen(SampleData.state(), {}, {}, {}) } }
    @Test fun historyDark() = shoot("history-dark", dark = true) { Frame(AppTab.HISTORY) { HistoryScreen(SampleData.state(), {}, {}, {}) } }
    @Test fun detail() = shoot("detail") { Frame(null) { MedicineDetailScreen(SampleData.meds[2], SampleData.state(), {}, {}, {}, {}, {}) } }
    @Test fun settings() = shoot("settings") { Frame(null) { SettingsScreen(SampleData.state(), SettingsActions()) {} } }

    private val update = AvailableUpdate("1.2.0", "Smoother animations", "https://example.com/a-universal.apk", 4_134_427, null)

    @Test fun todayWithUpdate() = shoot("today-update") {
        Frame(AppTab.TODAY) { TodayScreen(SampleData.state(), {}, { _, _, _, _ -> }, {}, { _, _, _ -> }, {}, {}, {}, AppUpdater(LocalContext.current, "aravind9643/medtrack-android", "MedTrack", "1.0.0"), UpdateState.Available(update)) }
    }
    @Test fun editorWhat() = shoot("editor-1") { Frame(null) { MedicineEditorScreen(null, SampleData.today, emptyList(), {}, {}) } }
    @Test fun editorWhen() = shoot("editor-2") { Frame(null) { MedicineEditorScreen(null, SampleData.today, emptyList(), {}, {}, EditorStep.WHEN) } }
    @Test fun editorSupply() = shoot("editor-3") { Frame(null) { MedicineEditorScreen(SampleData.meds[2], SampleData.today, emptyList(), {}, {}, EditorStep.SUPPLY) } }

    @Test fun intro() = shoot("intro") { IntroScreen("", true, {}, { _, _ -> }) }

    @Test @Config(qualifiers = "w800dp-h1100dp-240dpi")
    fun todayTablet() = shoot("today-tablet") { Today(SampleData.state()) }

    @Test @Config(qualifiers = "w411dp-h1500dp-420dpi")
    fun todayFullLength() = shoot("today-full") { Today(SampleData.state()) }

    @Test fun doseSheet() = shoot("dose-sheet") {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(top = 48.dp)) {
            LogDoseForm(
                SampleData.meds[2], SampleData.today, SampleData.now, LocalTime.of(13, 0), null,
                { _, _ -> }, emptyList(), null, {}, {}, {}, {}
            )
        }
    }

    @Test @Config(qualifiers = "w1024dp-h500dp-mdpi")
    fun storeFeatureGraphic() = shoot("feature-graphic") { FeatureGraphic() }

    @Test @Config(qualifiers = "w512dp-h512dp-xhdpi")
    fun storeIcon() = shoot("icon-1024") {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(768.dp))
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(768.dp))
        }
    }

    /** Every shape a launcher, theme or status bar gives the logo. */
    @Test @Config(qualifiers = "w600dp-h200dp-xhdpi")
    fun logoSheet() = shoot("logo-sheet") {
        Row(Modifier.fillMaxSize().background(Color.White).padding(20.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
            BrandMark(size = 120.dp)
            BrandMark(Modifier.clip(CircleShape), size = 96.dp)
            BrandMark(size = 48.dp)
            Box(Modifier.size(96.dp).clip(CircleShape).background(Color(0xFFDDE1F9)), Alignment.Center) {
                Icon(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.requiredSize(144.dp), tint = Color(0xFF2B3A78))
            }
            Box(Modifier.size(56.dp).background(Color.Black), Alignment.Center) {
                Icon(painterResource(R.drawable.ic_stat_medtrack), null, Modifier.size(24.dp), tint = Color.White)
            }
        }
    }

    @Composable
    private fun FeatureGraphic() {
        Row(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 72.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BrandMark(size = 88.dp)
                Text("MedTrack", fontSize = 72.sp, lineHeight = 80.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp)
                Text("Press the pill when\nyou've taken it.", fontSize = 32.sp, lineHeight = 42.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(
                    listOf(MedicationForm.TABLET to 0xFF2F6FED, MedicationForm.CAPSULE to 0xFFE8590C, MedicationForm.TABLET to 0xFFF2B705),
                    listOf(MedicationForm.CAPSULE to 0xFF0C8599, MedicationForm.TABLET to 0xFFD6336C, MedicationForm.CAPSULE to 0xFF7A4FD0)
                ).forEachIndexed { row, pills ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        pills.forEachIndexed { i, (form, color) ->
                            BlisterCell(form, Color(color), if (row == 0 && i < 2) DoseStatus.TAKEN else DoseStatus.UPCOMING, "", true, {}, size = 136.dp)
                        }
                    }
                }
            }
        }
    }
}
