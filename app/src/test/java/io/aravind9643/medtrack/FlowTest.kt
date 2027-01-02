package io.aravind9643.medtrack

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import io.aravind9643.medtrack.app.MedTrackUiState
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.ScheduledDoseItem
import io.aravind9643.medtrack.feature.medicine.MedicineDetailScreen
import io.aravind9643.medtrack.feature.medicine.MedicineEditorScreen
import io.aravind9643.medtrack.feature.settings.SettingsActions
import io.aravind9643.medtrack.feature.settings.SettingsScreen
import io.aravind9643.medtrack.feature.today.TodayScreen
import io.aravind9643.medtrack.feature.today.components.Doses
import io.aravind9643.medtrack.ui.theme.MedTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w411dp-h1400dp-420dpi")
class FlowTest {
    @get:Rule val compose = createComposeRule()

    private val logged = mutableListOf<Pair<List<String>, DoseStatus>>()
    private val undone = mutableListOf<ScheduledDoseItem>()
    private val prn = mutableListOf<MedicationEntity>()

    private fun today(state: MedTrackUiState) = compose.setContent {
        MedTrackTheme {
            TodayScreen(
                state, {},
                onLog = { doses, status, _, _ -> logged += doses.map { it.id } to status },
                onUndo = { undone += it },
                onLogPrn = { med, _, _ -> prn += med },
                onUndoPrn = {}, onAddMedication = {}, onOpenSettings = {}
            )
        }
    }

    @Test fun pressingAPillLogsThatDoseOnly() {
        today(SampleData.state())
        compose.onNodeWithContentDescription("Omega-3, 1:00 PM").performClick()
        assertEquals(listOf(listOf("3_${SampleData.today.toEpochDay()}_13:00") to DoseStatus.TAKEN), logged)
    }

    @Test fun pressingATakenPillUndoesIt() {
        today(SampleData.state())
        compose.onNodeWithContentDescription("Vitamin D3, 8:00 AM").performClick()
        assertTrue(logged.isEmpty())
        assertEquals("Vitamin D3", undone.single().medication.name)
    }

    @Test fun takeAllLogsEveryOpenDoseInTheSlot() {
        today(SampleData.state())
        compose.onNodeWithText("Take all 2").performClick()
        assertEquals(2, logged.single().first.size)
    }

    @Test fun lateDosesAreCalledLate() {
        today(SampleData.state())
        compose.onNodeWithText("2 doses due now").assertIsDisplayed()
        compose.onNodeWithText("45 min late").assertIsDisplayed()
    }

    @Test fun skippingGoesThroughTheDoseSheet() {
        today(SampleData.state())
        compose.onNodeWithText("Omega-3").performClick()
        compose.onNodeWithText("Skip this dose").performClick()
        compose.waitForIdle()
        assertEquals(DoseStatus.SKIPPED, logged.single().second)
    }

    @Test fun futureDosesCannotBeLogged() {
        today(SampleData.state(date = SampleData.today.plusDays(1)))
        compose.onNodeWithContentDescription("Omega-3, 1:00 PM").assertIsNotEnabled()
    }

    @Test fun asNeededDoseTooSoonAsksFirst() {
        today(SampleData.state())
        compose.onNodeWithText("Log").performClick()
        assertTrue(prn.isEmpty())
        compose.onNodeWithText("Don't log").performClick()
        assertTrue(prn.isEmpty())
        compose.onNodeWithText("Log").performClick()
        compose.onNodeWithText("I've taken it").performClick()
        assertEquals("Salbutamol", prn.single().name)
    }

    private fun editor(editing: MedicationEntity?, onClose: () -> Unit = {}, onSave: (MedicationEntity) -> Unit) = compose.setContent {
        MedTrackTheme { MedicineEditorScreen(editing, SampleData.today, emptyList(), onClose, onSave) }
    }

    @Test fun addingAMedicineNeedsANameThenSavesTheChosenSchedule() {
        var saved: MedicationEntity? = null
        editor(null) { saved = it }
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Enter the name on the label").assertIsDisplayed()
        compose.onNode(hasText("Name") and hasSetTextAction()).performTextInput("Ibuprofen")
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Twice").performClick()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Add Ibuprofen").performClick()
        assertEquals("Ibuprofen", saved!!.name)
        assertEquals("08:00,20:00", saved!!.timesCsv)
        assertEquals("1,2,3,4,5,6,7", saved!!.daysOfWeekCsv)
        assertEquals(SampleData.today.toEpochDay(), saved!!.createdAtEpochDay)
    }

    @Test fun savingWithoutChangesKeepsEveryField() {
        SampleData.meds[2].let { med ->
            var saved: MedicationEntity? = null
            editor(med) { saved = it }
            compose.onNodeWithText("Save").performClick()
            assertEquals(med, saved)
        }
    }

    @Test fun closingWithChangesAsksBeforeDiscarding() {
        var closed = false
        editor(SampleData.meds[0], onClose = { closed = true }) {}
        compose.onNode(hasText("Name") and hasSetTextAction()).performTextReplacement("Other")
        compose.onNodeWithContentDescription("Back").performClick()
        assertFalse(closed)
        compose.onNodeWithText("Discard").performClick()
        assertTrue(closed)
    }

    @Test fun removingOneTakesOneFromStock() {
        var change: Int? = null
        compose.setContent {
            MedTrackTheme { MedicineDetailScreen(SampleData.meds[2], SampleData.state(), {}, {}, { change = it }, {}, {}) }
        }
        compose.onNodeWithText("Remove one").performClick()
        assertEquals(-1, change)
    }

    @Test fun restoringWarnsBeforeReplacingData() {
        var restored: Boolean? = null
        compose.setContent {
            MedTrackTheme { SettingsScreen(SampleData.state(), SettingsActions(onRestoreBackup = { restored = true })) {} }
        }
        compose.onNodeWithText("Restore from a backup").performScrollTo().performClick()
        assertNull(restored)
        compose.onNodeWithText("Choose a file").performClick()
        assertEquals(true, restored)
    }

    @Test @Config(fontScale = 2f, qualifiers = "w360dp-h640dp-320dpi")
    fun atLargeTextTheDueSlotIsScrolledIntoView() {
        today(SampleData.state())
        compose.onNodeWithText("Take all 2").assertIsDisplayed()
    }
}
