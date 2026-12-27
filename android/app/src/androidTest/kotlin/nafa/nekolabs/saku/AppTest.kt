package nafa.nekolabs.saku

import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
        ui.waitUntil(15_000) {
            ui.onAllNodesWithText("skema v1", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
