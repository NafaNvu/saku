package nafa.nekolabs.saku

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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

    private fun openEditor() {
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Atur"))
        ui.onNodeWithText("Atur").performClick()
        ui.onNode(hasScrollAction()).performScrollToNode(hasTestTag("show-files"))
    }

    @Test
    fun hidingATileRemovesItUntilDefaultsAreRestored() {
        openEditor()
        ui.onNodeWithTag("show-files").performClick()
        ui.waitForIdle()
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Selesai"))
        ui.onNodeWithText("Selesai").performClick()
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Kode QR"))
        ui.waitUntil(5_000) { count("Perkakas Berkas") == 0 }
        // Restore, so other tests find every tile.
        openEditor()
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Bawaan"))
        ui.onNodeWithText("Bawaan").performClick()
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Selesai"))
        ui.onNodeWithText("Selesai").performClick()
        ui.waitUntil(5_000) { count("Perkakas Berkas") == 1 }
    }
}
