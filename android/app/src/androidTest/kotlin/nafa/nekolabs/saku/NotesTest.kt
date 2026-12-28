package nafa.nekolabs.saku

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) =
        ui.waitUntil(15_000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForIcon(description: String) =
        ui.waitUntil(15_000) { ui.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun writesANote() {
        ui.onNodeWithTag("nav-notes").performClick()
        ui.onNodeWithContentDescription("Catatan baru").performClick()
        ui.onNodeWithTag("note-title").performTextInput("Judul uji")
        ui.onNodeWithTag("note-body").performTextInput("isi catatan")
        ui.onNodeWithText("Simpan").performClick()
        // The editor also shows the title, so first wait until the list is back.
        waitForIcon("Catatan baru")
        waitFor("Judul uji")
    }

    /** Typed but never saved: the draft must come back from the database. */
    @Test
    fun anUnsavedDraftSurvivesTheActivityBeingRebuilt() {
        ui.onNodeWithTag("nav-notes").performClick()
        ui.onNodeWithContentDescription("Catatan baru").performClick()
        ui.onNodeWithTag("note-title").performTextInput("Draf panjang")
        ui.onNodeWithTag("note-body").performTextInput("x".repeat(20_000))
        ui.activityRule.scenario.recreate()
        waitFor("Draf panjang")
    }

    @Test
    fun addsATask() {
        ui.onNodeWithTag("nav-tasks").performClick()
        ui.onNodeWithTag("task-title").performTextInput("Tugas uji")
        ui.onNodeWithText("Tambah").performScrollTo().performClick()
        // With large text the new task can be below the form, where a lazy list has not built it yet.
        ui.waitUntil(15_000) {
            runCatching { ui.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Hapus tugas")) }.isSuccess
        }
    }
}
