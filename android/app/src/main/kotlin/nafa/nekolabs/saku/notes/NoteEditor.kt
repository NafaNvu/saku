package nafa.nekolabs.saku.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.rememberActions

/** [id] is empty for a new note. Leaving saves; a failed save keeps the editor open. */
@Composable
fun NoteEditor(id: String, onClose: () -> Unit) {
    val actions = rememberActions()
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var revision by rememberSaveable { mutableLongStateOf(0) }
    var loaded by rememberSaveable { mutableStateOf(id.isEmpty()) }
    var dirty by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (!loaded) actions.run({ it.noteGet(id) }) {
            title = it.title
            body = it.body
            revision = it.revision
            loaded = true
        }
    }

    fun save() {
        if (actions.busy) return
        if (!dirty || (id.isEmpty() && title.isBlank() && body.isBlank())) {
            onClose()
        } else {
            actions.run({
                if (id.isEmpty()) it.noteCreate(title, body) else it.noteUpdate(id, revision, title, body)
            }) { onClose() }
        }
    }
    BackHandler { save() }

    Screen(if (id.isEmpty()) "Catatan baru" else "Ubah catatan", ::save) {
        OutlinedTextField(title, { title = it; dirty = true }, Modifier.fillMaxWidth().testTag("note-title"), enabled = loaded, label = { Text("Judul") }, singleLine = true)
        OutlinedTextField(body, { body = it; dirty = true }, Modifier.fillMaxWidth().weight(1f).testTag("note-body"), enabled = loaded, label = { Text("Isi (Markdown)") })
        ErrorText(actions.error)
        Button(onClick = ::save, enabled = loaded) { Text("Simpan") }
        if (actions.error != null) TextButton(onClick = onClose) { Text("Tutup tanpa menyimpan") }
    }
}
