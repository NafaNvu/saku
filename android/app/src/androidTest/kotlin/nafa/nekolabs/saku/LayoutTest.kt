package nafa.nekolabs.saku

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LayoutTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun count(text: String) = ui.onAllNodesWithText(text).fetchSemanticsNodes().size

    @Test
    fun hidingATileRemovesItUntilDefaultsAreRestored() {
        ui.onNodeWithText("Atur").performClick()
        ui.onNodeWithTag("show-capture").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Selesai").performClick()
        ui.waitUntil(5_000) { count("Tangkap Cepat") == 0 }
        // Restore, so other tests find every tile.
        ui.onNodeWithText("Atur").performClick()
        ui.onNodeWithText("Bawaan").performClick()
        ui.onNodeWithText("Selesai").performClick()
        ui.waitUntil(5_000) { count("Tangkap Cepat") == 1 }
    }
}
