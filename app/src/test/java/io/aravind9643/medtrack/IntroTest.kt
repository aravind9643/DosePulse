package io.aravind9643.medtrack

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tour opens the first time, and once finished it stays away. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h900dp-420dpi")
class IntroTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = compose.activity.application as MedTrackApplication

    @Test fun showsOnFirstLaunchAndNotAfterFinishing() {
        compose.waitUntilAtLeastOneExists(hasText("Press the pill"), 10_000)
        assertTrue(app.intro.shouldShow)

        // The pack on the first page can be tried out.
        compose.onNodeWithContentDescription("Example pill 3", substring = true).performClick()

        repeat(4) { compose.onNodeWithText("Next").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Start using MedTrack"), 10_000)
        compose.onNodeWithText("Start using MedTrack").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Add your first medicine"), 10_000)
        assertFalse(app.intro.shouldShow)

        compose.activityRule.scenario.recreate()
        compose.waitUntilAtLeastOneExists(hasText("Add your first medicine"), 10_000)
        compose.waitUntilDoesNotExist(hasText("Press the pill"), 5_000)
    }
}
