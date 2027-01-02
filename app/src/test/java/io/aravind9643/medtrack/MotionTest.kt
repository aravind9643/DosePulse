package io.aravind9643.medtrack

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.feature.today.TodayScreen
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.ui.components.loggedAt
import io.aravind9643.medtrack.ui.theme.MedTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/** Today with working state behind it. Frames go to app/build/motion, one folder per scene. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w411dp-h800dp-240dpi")
class MotionTest {
    @get:Rule val compose = createComposeRule()

    private var logs by mutableStateOf(SampleData.logs)

    private fun today(at: LocalDateTime) = compose.setContent {
        MedTrackTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                TodayScreen(
                    SampleData.state(doseLogs = logs, at = at), {},
                    onLog = { doses, status, note, _ ->
                        logs = logs + doses.map { dose ->
                            val loggedAt = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            DoseLogEntity(logs.size + 1L + dose.medication.id, dose.medication.id, dose.date.toEpochDay(), dose.timeSlot, status.name, loggedAt, note)
                        }
                    },
                    onUndo = { dose -> logs = logs.filterNot { it.id == dose.log?.id } },
                    onLogPrn = { _, _, _ -> }, onUndoPrn = {}, onAddMedication = {}, onOpenSettings = {}
                )
            }
        }
    }

    private fun film(scene: String, frames: Int, action: () -> Unit) {
        val folder = File("build/motion/$scene").apply { deleteRecursively(); mkdirs() }
        compose.mainClock.autoAdvance = false
        action()
        repeat(frames) { i ->
            File(folder, "%03d.png".format(i)).outputStream().use {
                compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            compose.mainClock.advanceTimeBy(FRAME_MILLIS)
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test fun finishingWhatsDueHandsOverToTheRestOfTheDay() {
        today(SampleData.now)
        compose.waitForIdle()
        film("one-pill", 22) { compose.onNodeWithContentDescription("Metformin, 1:00 PM").performClick() }
        compose.onNodeWithText("1 dose due now").assertIsDisplayed()
        film("hand-over", 50) { compose.onNodeWithContentDescription("Omega-3, 1:00 PM").performClick() }
        compose.onNodeWithText("Next dose at 8:00 PM").assertIsDisplayed()
        // Still on the page, in its place in the day, and still undoable.
        compose.onNodeWithContentDescription("Omega-3, 1:00 PM").assertIsOn().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("1 dose due now").assertIsDisplayed()
    }

    @Test fun undoingStraightAwayKeepsTheDoseInPlace() {
        today(SampleData.now)
        compose.onNodeWithText("Take all 2").performClick()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Omega-3, 1:00 PM").performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(1, logs.count { it.dateEpochDay == SampleData.today.toEpochDay() && it.timeSlot == "13:00" })
        compose.onNodeWithText("1 dose due now").assertIsDisplayed()
    }

    @Test fun lastDoseOfTheDayCelebrates() {
        val night = SampleData.today.atTime(21, 40)
        val state = SampleData.state(at = night)
        logs = logs + state.selectedDaySchedule.filter { it.status == DoseStatus.UPCOMING && it.scheduledTime.hour < 21 }.mapIndexed { i, dose ->
            DoseLogEntity(90_000L + i, dose.medication.id, dose.date.toEpochDay(), dose.timeSlot, "TAKEN", 0L, "")
        }
        today(night)
        compose.waitForIdle()
        film("last-dose", 78) { compose.onNodeWithContentDescription("Atorvastatin, 9:30 PM").performClick() }
        compose.onNodeWithText("All done for today").assertIsDisplayed()
    }

    private companion object { const val FRAME_MILLIS = 48L }
}
