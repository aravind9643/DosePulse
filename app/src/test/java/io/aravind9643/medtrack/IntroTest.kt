package io.aravind9643.medtrack

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.aravind9643.core.ui.intro.IntroStore
import io.aravind9643.medtrack.app.MainViewModel
import io.aravind9643.medtrack.feature.intro.IntroScreen
import io.aravind9643.medtrack.ui.theme.MedTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The tour opens the first time, and once finished it stays away.
 *
 * Each part is checked on its own (the stored flag, the view model, the screen) rather than by launching the
 * whole activity, which made this test depend on what earlier tests in the same run had left behind.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h900dp-420dpi")
class IntroTest {
    @get:Rule val compose = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<MedTrackApplication>()

    @Before fun freshInstall() = app.intro.reset()

    @Test fun storeShowsUntilSeenAndRemembersIt() {
        assertTrue(app.intro.shouldShow)
        app.intro.markSeen()
        assertFalse(app.intro.shouldShow)
        assertFalse("a new store reads the same flag", IntroStore(app).shouldShow)
    }

    @Test fun viewModelOpensWithTheTourAndFinishingHidesItForGood() {
        val first = MainViewModel(app)
        assertTrue(first.showIntro.value)

        first.finishIntro(userName = "Asha", remindersEnabled = false)
        assertFalse(first.showIntro.value)
        assertFalse("the next start skips the tour", MainViewModel(app).showIntro.value)
    }

    @Test fun screenCanBeTriedAndSteppedThroughToTheEnd() {
        var finished: Pair<String, Boolean>? = null
        compose.setContent {
            MedTrackTheme {
                IntroScreen(
                    initialUserName = "",
                    initialRemindersEnabled = true,
                    onRequestNotificationPermission = {},
                    onFinish = { name, reminders -> finished = name to reminders },
                )
            }
        }
        compose.waitUntilAtLeastOneExists(hasText("Press the pill", substring = true), 20_000)

        // The pack on the first page can be tried out.
        compose.onNodeWithContentDescription("Example pill 3", substring = true).performClick()

        repeat(4) { compose.onNodeWithText("Next").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Start using MedTrack"), 20_000)
        compose.onNodeWithText("Start using MedTrack").performClick()
        compose.waitForIdle()
        assertEquals("" to true, finished)
    }
}
