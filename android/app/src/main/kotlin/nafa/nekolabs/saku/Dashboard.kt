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
    Screen("SAKU") {
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Tool.entries, key = { it.id }) { tool ->
                Card(onClick = { onOpen(tool) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tool.title, Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp), style = MaterialTheme.typography.titleMedium)
                    Text(tool.hint, Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(status, style = MaterialTheme.typography.labelSmall)
    }
}
