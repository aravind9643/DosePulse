package io.aravind9643.medtrack

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import io.aravind9643.medtrack.app.MainViewModel
import io.aravind9643.medtrack.feature.medicines.attention
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlinx.coroutines.runBlocking

/** Moves through the real app, recording each change of screen to app/build/motion. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h800dp-240dpi")
class NavigationMotionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun film(scene: String, action: () -> Unit) {
        val folder = File("build/motion/$scene").apply { deleteRecursively(); mkdirs() }
        compose.mainClock.autoAdvance = false
        action()
        repeat(16) { i ->
            File(folder, "%03d.png".format(i)).outputStream().use {
                compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            compose.mainClock.advanceTimeBy(48)
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test fun everyChangeOfScreenArrives() {
        val repository = (compose.activity.application as MedTrackApplication).repository
        runBlocking { SampleData.meds.forEach { repository.saveMedication(it.copy(id = 0)) } }
        ViewModelProvider(compose.activity)[MainViewModel::class.java].finishIntro("Asha", false)
        compose.waitUntilAtLeastOneExists(hasText("Medicines"), 10_000)

        film("tabs") { compose.onNodeWithText("Medicines").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Omega-3"), 10_000)
        film("open-medicine") { compose.onNodeWithText("Omega-3").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Details"), 10_000)
        film("close-medicine") { compose.onNodeWithContentDescription("Back").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Needs attention"), 10_000)
        film("open-editor") { compose.onNodeWithText("Add").performClick() }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Back"), 10_000)
    }
}
