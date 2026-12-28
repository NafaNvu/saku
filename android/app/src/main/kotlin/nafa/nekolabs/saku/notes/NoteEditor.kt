package nafa.nekolabs.saku.notes

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import nafa.nekolabs.saku.ffi.Note
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.LocalApp
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.rememberActions
import nafa.nekolabs.saku.ui.userMessage

/**
 * [id] is empty for a new note. Leaving the editor or the app saves; a failed save keeps the editor
 * open. The text itself is not put in the saved instance state: a long note exceeds Android's limit
 * for it and crashes the app. It is written to the database instead and read back.
 */
@Composable
fun NoteEditor(id: String, onClose: () -> Unit) {
    val app = LocalApp.current
    val activity = LocalActivity.current as ComponentActivity
    val actions = rememberActions()
    var noteId by rememberSaveable { mutableStateOf(id) }
    var revision by rememberSaveable { mutableLongStateOf(0) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (noteId.isEmpty()) {
            loaded = true
        } else {
            actions.run({ it.noteGet(noteId) }) {
                title = it.title
                body = it.body
                revision = it.revision
                loaded = true
            }
        }
    }

    fun nothingToSave() = !dirty || (noteId.isEmpty() && title.isBlank() && body.isBlank())

    fun saved(note: Note) {
        noteId = note.id
        revision = note.revision
        dirty = false
    }

    // Runs on the main thread on purpose: it must finish before Android may end the process.
    // Writing one note takes milliseconds.
    val saveNow by rememberUpdatedState {
        if (!nothingToSave() && !actions.busy) {
            runCatching {
                if (noteId.isEmpty()) app.lazyCore.noteCreate(title, body)
                else app.lazyCore.noteUpdate(noteId, revision, title, body)
            }.onSuccess(::saved).onFailure { actions.error = it.userMessage() }
        }
    }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) saveNow() }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    fun save() {
        if (actions.busy) return
        if (nothingToSave()) {
            onClose()
        } else {
            actions.run({
                if (noteId.isEmpty()) it.noteCreate(title, body) else it.noteUpdate(noteId, revision, title, body)
            }) { saved(it); onClose() }
        }
    }
    BackHandler { save() }

    Screen(if (id.isEmpty()) "Catatan baru" else "Ubah catatan", ::save) {
        OutlinedTextField(title, { title = it; dirty = true }, Modifier.fillMaxWidth().testTag("note-title"), enabled = loaded, label = { Text("Judul") }, singleLine = true)
        OutlinedTextField(body, { body = it; dirty = true }, Modifier.fillMaxWidth().weight(1f).testTag("note-body"), enabled = loaded, label = { Text("Isi") })
        ErrorText(actions.error)
        Button(onClick = ::save, enabled = loaded, modifier = Modifier.fillMaxWidth()) { Text("Simpan") }
        if (actions.error != null) TextButton(onClick = onClose) { Text("Tutup tanpa menyimpan") }
    }
}
