package nafa.nekolabs.saku

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nafa.nekolabs.saku.ui.LocalApp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import nafa.nekolabs.saku.ffi.Tile
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.load
import nafa.nekolabs.saku.ui.rememberActions
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.userMessage

/** A tile per working tool. Tools are added here as their modules land. */
enum class Tool(val id: String, val title: String, val hint: String) {
    CAPTURE("capture", "Tangkap Cepat", "Simpan teks dan tautan"),
    NOTES("notes", "Catatan & Tugas", "Tulis, cari, ingatkan"),
    FILES("files", "Perkakas Berkas", "Hash, ZIP, enkripsi"),
    QR("qr", "Kode QR", "Buat dan pindai"),
    CONVERT("convert", "Konverter", "Satuan, basis, Base64"),
    NETWORK("network", "Jaringan", "DNS, port, HTTP/TLS"),
}

@Composable
fun Dashboard(onOpen: (Tool) -> Unit) {
    val app = LocalApp.current
    val status by produceState("Memuat…") {
        value = app.core { it.info() }.fold(
            { "Rust core ${it.version} · ${it.arch} · skema v${it.schemaVersion}" },
            { it.userMessage() },
        )
    }
    val actions = rememberActions()
    var editing by rememberSaveable { mutableStateOf(false) }
    val layout by actions.load { it.dashboardLayout(Tool.entries.map(Tool::id)) }
    // Until the saved arrangement is read, or if reading fails, show everything.
    val tiles = layout ?: Tool.entries.map { Tile(it.id, true) }

    fun save(next: List<Tile>) = actions.run({ it.dashboardSave(next) })

    Screen("SAKU") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (editing) TextButton(onClick = { save(emptyList()) }) { Text("Bawaan") }
            TextButton(onClick = { editing = !editing }) { Text(if (editing) "Selesai" else "Atur") }
        }
        ErrorText(actions.error)
        if (editing) {
            LazyColumn(Modifier.weight(1f, fill = false)) {
                listItems(tiles, key = { it.id }) { tile ->
                    val index = tiles.indexOf(tile)
                    fun move(to: Int) = save(tiles.toMutableList().apply { add(to, removeAt(index)) })
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(Tool.entries.first { it.id == tile.id }.title, Modifier.weight(1f))
                        TextButton(
                            enabled = !actions.busy && index > 0,
                            onClick = { move(index - 1) },
                            modifier = Modifier.testTag("up-${tile.id}"),
                        ) { Text("↑") }
                        TextButton(
                            enabled = !actions.busy && index < tiles.lastIndex,
                            onClick = { move(index + 1) },
                            modifier = Modifier.testTag("down-${tile.id}"),
                        ) { Text("↓") }
                        Switch(
                            checked = tile.visible,
                            enabled = !actions.busy,
                            onCheckedChange = { on ->
                                save(tiles.map { if (it.id == tile.id) Tile(it.id, on) else it })
                            },
                            modifier = Modifier.testTag("show-${tile.id}"),
                        )
                    }
                }
            }
        } else {
            val shown = tiles.filter { it.visible }.mapNotNull { tile -> Tool.entries.firstOrNull { it.id == tile.id } }
            LazyVerticalGrid(
                GridCells.Adaptive(150.dp),
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.id }) { tool ->
                    Card(onClick = { onOpen(tool) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tool.title, Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp), style = MaterialTheme.typography.titleMedium)
                        Text(tool.hint, Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Text(status, style = MaterialTheme.typography.labelSmall)
    }
}
