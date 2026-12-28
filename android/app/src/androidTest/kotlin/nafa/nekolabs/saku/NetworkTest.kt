package nafa.nekolabs.saku

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.net.InetAddress
import java.net.ServerSocket
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Uses a loopback server, so it does not depend on the internet. */
@RunWith(AndroidJUnit4::class)
class NetworkTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun portCheckConnectsToALocalServer() {
        ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { server ->
            ui.onNodeWithText("Jaringan").performScrollTo().performClick()
            ui.onNodeWithText("Port / ping TCP").performClick()
            ui.onNodeWithTag("net-target").performTextInput("127.0.0.1")
            ui.onNodeWithTag("net-port").performTextClearance()
            ui.onNodeWithTag("net-port").performTextInput(server.localPort.toString())
            ui.onNodeWithText("Periksa").performClick()
            ui.waitUntil(15_000) {
                ui.onAllNodesWithText("Terhubung 4/4", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
