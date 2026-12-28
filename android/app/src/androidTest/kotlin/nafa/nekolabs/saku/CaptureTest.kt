package nafa.nekolabs.saku

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CaptureTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun typedTextIsStoredAndClassified() {
        ui.onNodeWithTag("nav-capture").performClick()
        ui.onNodeWithTag("capture-input").performTextInput("https://example.com/uji")
        ui.onNodeWithText("Simpan").performClick()
        ui.waitUntil(15_000) { ui.onAllNodesWithText("url").fetchSemanticsNodes().isNotEmpty() }
    }
}
