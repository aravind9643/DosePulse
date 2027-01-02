package io.aravind9643.medtrack

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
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
    // The first frame on a cold CI runner can take much longer than on a laptop.
    private companion object { const val FIRST_FRAME = 60_000L; const val STEP = 20_000L }

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = compose.activity.application as MedTrackApplication

    @Test fun showsOnFirstLaunchAndNotAfterFinishing() {
        try {
            compose.waitUntilAtLeastOneExists(hasText("Press the pill", substring = true), FIRST_FRAME)
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            // Says what was on screen instead, which is what a CI failure needs.
            val roots = compose.onAllNodes(androidx.compose.ui.test.isRoot(), useUnmergedTree = true)
            val screen = (0 until roots.fetchSemanticsNodes().size).joinToString("\n") { roots[it].printToString() }
            throw AssertionError("The tour did not open. On screen:\n$screen", e)
        }
        assertTrue(app.intro.shouldShow)

        // The pack on the first page can be tried out.
        compose.onNodeWithContentDescription("Example pill 3", substring = true).performClick()

        repeat(4) { compose.onNodeWithText("Next").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Start using MedTrack"), STEP)
        compose.onNodeWithText("Start using MedTrack").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Add your first medicine"), STEP)
        assertFalse(app.intro.shouldShow)

        compose.activityRule.scenario.recreate()
        compose.waitUntilAtLeastOneExists(hasText("Add your first medicine"), STEP)
        compose.waitUntilDoesNotExist(hasText("Press the pill", substring = true), STEP)
    }
}
