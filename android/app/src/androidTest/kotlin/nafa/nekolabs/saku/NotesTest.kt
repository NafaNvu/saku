package nafa.nekolabs.saku

import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
class NotesTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) =
        ui.waitUntil(15_000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun writesNoteAndAddsTask() {
        ui.openTool("Catatan & Tugas")
        ui.onNodeWithText("Catatan baru").performClick()
        ui.onNodeWithTag("note-title").performTextInput("Judul uji")
        ui.onNodeWithTag("note-body").performTextInput("isi catatan")
        ui.onNodeWithText("Simpan").performClick()
        // The editor also shows the title, so first wait until the list is back.
        waitFor("Catatan baru")
        waitFor("Judul uji")
        waitFor("Tugas")

        ui.onNodeWithText("Tugas").performClick()
        ui.onNodeWithTag("task-title").performTextInput("Tugas uji")
        ui.onNodeWithText("Tambah").performClick()
        waitFor("Hapus")
    }
}
