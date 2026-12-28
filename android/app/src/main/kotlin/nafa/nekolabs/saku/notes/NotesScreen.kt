package nafa.nekolabs.saku.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nafa.nekolabs.saku.R
import nafa.nekolabs.saku.ui.Accents
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.load
import nafa.nekolabs.saku.ui.rememberActions

@Composable
fun NotesScreen() {
    // null = list, "" = new note, otherwise the id being edited
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var trashed by rememberSaveable { mutableStateOf(false) }

    val id = editing
    if (id != null) {
        NoteEditor(id) { editing = null }
        return
    }
    BackHandler(enabled = trashed) { trashed = false }
    Box(Modifier.fillMaxSize()) {
        Screen("Catatan") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !trashed, onClick = { trashed = false }, label = { Text("Semua") })
                FilterChip(selected = trashed, onClick = { trashed = true }, label = { Text("Sampah") })
            }
            NoteGrid(trashed) { editing = it }
        }
        if (!trashed) {
            FloatingActionButton(onClick = { editing = "" }, Modifier.align(Alignment.BottomEnd).padding(20.dp)) {
                Icon(painterResource(R.drawable.ic_add), "Catatan baru")
            }
        }
    }
}

@Composable
private fun NoteGrid(trashed: Boolean, onEdit: (String) -> Unit) {
    val actions = rememberActions()
    var query by rememberSaveable { mutableStateOf("") }
    var doomed by remember { mutableStateOf<String?>(null) }
    val notes by actions.load(query, trashed) { it.noteList(query, trashed, 200u) }

    OutlinedTextField(
        query, { query = it }, Modifier.fillMaxWidth().testTag("note-search"),
        placeholder = { Text("Cari catatan") }, singleLine = true, shape = CircleShape,
    )
    ErrorText(actions.error)
    if (notes?.isEmpty() == true) {
        Text(
            if (query.isNotBlank()) "Tidak ada yang cocok." else if (trashed) "Sampah kosong." else "Belum ada catatan. Ketuk + untuk menulis.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    LazyVerticalStaggeredGrid(
        StaggeredGridCells.Adaptive(150.dp),
        verticalItemSpacing = 10.dp,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        itemsIndexed(notes.orEmpty(), key = { _, note -> note.id }) { index, note ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.clickable(enabled = !trashed) { onEdit(note.id) }.fillMaxWidth().padding(14.dp)) {
                    Surface(Modifier.width(28.dp).height(4.dp), CircleShape, Accents[index % Accents.size]) {}
                    Text(
                        note.title.ifBlank { "Tanpa judul" }, Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    )
                    if (note.body.isNotBlank()) {
                        Text(
                            note.body, Modifier.padding(top = 4.dp), maxLines = 6, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (trashed) {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        TextButton(onClick = { actions.run({ it.noteSetTrashed(note.id, false) }) }) { Text("Pulihkan") }
                        TextButton(onClick = { doomed = note.id }) { Text("Hapus permanen") }
                    }
                } else {
                    Row(Modifier.align(Alignment.End)) {
                        IconButton(onClick = { actions.run({ it.noteSetPinned(note.id, !note.pinned) }) }) {
                            Icon(
                                painterResource(R.drawable.ic_pin), if (note.pinned) "Lepas sematan" else "Sematkan",
                                tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            )
                        }
                        IconButton(onClick = { actions.run({ it.noteSetTrashed(note.id, true) }) }) {
                            Icon(painterResource(R.drawable.ic_delete), "Buang", tint = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    doomed?.let { id ->
        AlertDialog(
            onDismissRequest = { doomed = null },
            title = { Text("Hapus permanen?") },
            text = { Text("Catatan ini tidak bisa dikembalikan.") },
            confirmButton = { TextButton(onClick = { doomed = null; actions.run({ it.noteDeleteForever(id) }) }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { doomed = null }) { Text("Batal") } },
        )
    }
}
