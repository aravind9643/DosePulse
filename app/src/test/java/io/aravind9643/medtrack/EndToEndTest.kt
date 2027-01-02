package io.aravind9643.medtrack

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import io.aravind9643.medtrack.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The real activity, view model and database, from first launch to a logged dose. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h1200dp-420dpi")
class EndToEndTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val repository get() = (compose.activity.application as MedTrackApp).repository
    private fun med() = runBlocking { repository.getAllMedicationsOnce().single() }
    private fun logs() = runBlocking { repository.getAllLogsOnce() }
    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 10_000)
        compose.onAllNodesWithText(text).onFirst().performClick()
    }

    @Test fun firstLaunchToLoggedDoseAndBack() {
        tap("Next")
        tap("Start using MedTrack")
        tap("Add medicine")
        compose.waitUntilAtLeastOneExists(hasSetTextAction() and hasText("Name"), 10_000)
        compose.onNode(hasSetTextAction() and hasText("Name")).performTextInput("Aspirin")
        tap("Next")
        tap("Next")
        tap("Add Aspirin")

        // It appears on Today; pressing the pill stores a log and uses up one tablet.
        val pill = hasContentDescription("Aspirin, 8:00 AM")
        compose.waitUntilAtLeastOneExists(pill, 10_000)
        assertEquals(30, med().stockCount)
        compose.onNode(pill).performClick()
        compose.waitUntil(10_000) { logs().size == 1 && med().stockCount == 29 }
        compose.waitUntilAtLeastOneExists(hasText("Undo"), 10_000)
        // The message and the redrawn screen arrive separately, in either order.
        compose.waitUntilAtLeastOneExists(pill and isOn(), 10_000)

        // Undo from the message restores both.
        tap("Undo")
        compose.waitUntil(10_000) { logs().isEmpty() && med().stockCount == 30 }

        // Detail opens from Medicines, a refill reaches the database, and Back returns to the list.
        tap("Medicines")
        tap("Aspirin")
        compose.waitUntilAtLeastOneExists(hasText("30 left, about 30 days"), 10_000)
        val viewModel = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        viewModel.refillStock(med(), 90)
        compose.waitUntilAtLeastOneExists(hasText("120 left, about 120 days"), 10_000)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Scheduled"), 10_000)

        // Settings opens on top and closes to the same tab.
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Dose reminders"), 10_000)
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntilAtLeastOneExists(hasText("Scheduled"), 10_000)
        compose.onNodeWithText("Aspirin").assertIsDisplayed()
        assertTrue(logs().isEmpty())
    }
}
