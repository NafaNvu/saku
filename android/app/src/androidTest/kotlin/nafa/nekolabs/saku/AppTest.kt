package nafa.nekolabs.saku

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun rustCoreLoadsAndDatabaseMigrates() {
        // The status line is the last item of a lazy list.
        ui.waitUntil(15_000) {
            runCatching { ui.onNode(hasScrollAction()).performScrollToNode(hasText("skema v1", substring = true)) }
            ui.onAllNodesWithText("skema v1", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
