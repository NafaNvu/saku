package nafa.nekolabs.saku

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode

/** The dashboard is lazy: on small screens a tile does not exist until it is scrolled to. */
fun ComposeTestRule.openTool(title: String) {
    onNode(hasScrollAction()).performScrollToNode(hasText(title))
    onNodeWithText(title).performClick()
}
