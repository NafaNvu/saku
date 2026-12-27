package nafa.nekolabs.saku.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.load
import nafa.nekolabs.saku.ui.rememberActions

private enum class Tab(val title: String) { NOTES("Catatan"), TASKS("Tugas"), TRASH("Sampah") }

@Composable
fun NotesScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.NOTES) }
    // null = list, "" = new note, otherwise the id being edited
    var editing by rememberSaveable { mutableStateOf<String?>(null) }

    val id = editing
    if (id != null) {
        NoteEditor(id) { editing = null }
        return
    }
    Screen("Catatan & Tugas", onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tab.entries.forEach { FilterChip(selected = tab == it, onClick = { tab = it }, label = { Text(it.title) }) }
        }
        when (tab) {
            Tab.NOTES -> NoteList(trashed = false) { editing = it }
            Tab.TASKS -> TaskList()
            Tab.TRASH -> NoteList(trashed = true) {}
        }
    }
}

@Composable
private fun NoteList(trashed: Boolean, onEdit: (String) -> Unit) {
    val actions = rememberActions()
    var query by rememberSaveable { mutableStateOf("") }
    val notes by actions.load(query, trashed) { it.noteList(query, trashed, 200u) }

    if (!trashed) {
        Button(onClick = { onEdit("") }) { Text("Catatan baru") }
    }
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("note-search"), label = { Text("Cari") }, singleLine = true)
    ErrorText(actions.error)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(notes.orEmpty(), key = { it.id }) { note ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.clickable(enabled = !trashed) { onEdit(note.id) }.fillMaxWidth().padding(12.dp)) {
                    Text((if (note.pinned) "★ " else "") + note.title.ifBlank { "Tanpa judul" }, style = MaterialTheme.typography.titleMedium)
                    Text(note.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row {
                        if (trashed) {
                            TextButton(onClick = { actions.run({ it.noteSetTrashed(note.id, false) }) }) { Text("Pulihkan") }
                            TextButton(onClick = { actions.run({ it.noteDeleteForever(note.id) }) }) { Text("Hapus permanen") }
                        } else {
                            TextButton(onClick = { actions.run({ it.noteSetPinned(note.id, !note.pinned) }) }) {
                                Text(if (note.pinned) "Lepas sematan" else "Sematkan")
                            }
                            TextButton(onClick = { actions.run({ it.noteSetTrashed(note.id, true) }) }) { Text("Buang") }
                        }
                    }
                }
            }
        }
    }
}
