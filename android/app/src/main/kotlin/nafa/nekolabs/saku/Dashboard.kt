package nafa.nekolabs.saku

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import nafa.nekolabs.saku.ffi.Tile
import nafa.nekolabs.saku.ui.Accents
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.HeroEnd
import nafa.nekolabs.saku.ui.LocalApp
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.load
import nafa.nekolabs.saku.ui.rememberActions
import nafa.nekolabs.saku.ui.userMessage

/** A tile per tool that is not already in the bottom bar. */
enum class Tool(val id: String, val title: String, val hint: String, @param:DrawableRes val icon: Int) {
    FILES("files", "Perkakas Berkas", "Hash, ZIP, enkripsi", R.drawable.ic_files),
    QR("qr", "Kode QR", "Buat dan pindai", R.drawable.ic_qr),
    CONVERT("convert", "Konverter", "Satuan, basis, Base64", R.drawable.ic_convert),
    NETWORK("network", "Jaringan", "DNS, port, HTTP/TLS", R.drawable.ic_network),
}

/** First millisecond of tomorrow, local time. */
private fun endOfToday(): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun greeting(hour: Int) = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

@Composable
fun Dashboard(onOpen: (Tool) -> Unit, onNavigate: (Destination) -> Unit) {
    val app = LocalApp.current
    val status by produceState("Memuat…") {
        value = app.core { it.info() }.fold(
            { "Rust core ${it.version} · ${it.arch} · skema v${it.schemaVersion}" },
            { it.userMessage() },
        )
    }
    val actions = rememberActions()
    var editing by rememberSaveable { mutableStateOf(false) }
    val overview by actions.load { it.overview(endOfToday()) }
    val upcoming by actions.load { core -> core.taskList(3u).filter { !it.done } }
    val layout by actions.load { it.dashboardLayout(Tool.entries.map(Tool::id)) }
    // Until the saved arrangement is read, or if reading fails, show everything.
    val tiles = layout ?: Tool.entries.map { Tile(it.id, true) }
    val now = remember { Date() }
    val locale = remember { Locale.forLanguageTag("id-ID") }

    fun save(next: List<Tile>) = actions.run({ it.dashboardSave(next) })

    Screen(greeting(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Text(SimpleDateFormat("EEEE, d MMMM", locale).format(now), color = MaterialTheme.colorScheme.onSurfaceVariant)
                ErrorText(actions.error)
            }
            item { Hero(overview?.dueToday?.toInt()) { onNavigate(Destination.CAPTURE) } }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Catatan", overview?.notes, Accents[1], Modifier.weight(1f).testTag("stat-notes")) { onNavigate(Destination.NOTES) }
                    Stat("Tugas aktif", overview?.openTasks, Accents[2], Modifier.weight(1f)) { onNavigate(Destination.TASKS) }
                    Stat("Tangkapan", overview?.captures, Accents[3], Modifier.weight(1f)) { onNavigate(Destination.CAPTURE) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Alat", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (editing) TextButton(onClick = { save(emptyList()) }) { Text("Bawaan") }
                    TextButton(onClick = { editing = !editing }) { Text(if (editing) "Selesai" else "Atur") }
                }
            }
            if (editing) {
                items(tiles, key = { it.id }) { tile ->
                    val index = tiles.indexOf(tile)
                    val title = Tool.entries.first { it.id == tile.id }.title
                    fun move(to: Int) = save(tiles.toMutableList().apply { add(to, removeAt(index)) })
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f))
                        TextButton(
                            enabled = !actions.busy && index > 0,
                            onClick = { move(index - 1) },
                            modifier = Modifier.testTag("up-${tile.id}").semantics { contentDescription = "Naikkan $title" },
                        ) { Text("↑") }
                        TextButton(
                            enabled = !actions.busy && index < tiles.lastIndex,
                            onClick = { move(index + 1) },
                            modifier = Modifier.testTag("down-${tile.id}").semantics { contentDescription = "Turunkan $title" },
                        ) { Text("↓") }
                        Switch(
                            checked = tile.visible,
                            enabled = !actions.busy,
                            onCheckedChange = { on -> save(tiles.map { if (it.id == tile.id) Tile(it.id, on) else it }) },
                            modifier = Modifier.testTag("show-${tile.id}").semantics { contentDescription = "Tampilkan $title" },
                        )
                    }
                }
            } else {
                val shown = tiles.filter { it.visible }.mapNotNull { tile -> Tool.entries.firstOrNull { it.id == tile.id } }
                items(shown.chunked(2), key = { row -> row.first().id }) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { tool -> ToolCard(tool, Modifier.weight(1f)) { onOpen(tool) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (!upcoming.isNullOrEmpty()) {
                item { Text("Tugas berikutnya", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(upcoming.orEmpty(), key = { "task-${it.id}" }) { task ->
                    Card(onClick = { onNavigate(Destination.TASKS) }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(R.drawable.ic_task, Accents[0])
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(task.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    task.dueAt?.let { SimpleDateFormat("d MMM, HH:mm", locale).format(Date(it)) } ?: "Tanpa tenggat",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            item { Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline) }
        }
    }
}

@Composable
private fun Hero(dueToday: Int?, onCapture: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onPrimary
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, HeroEnd)))
            .padding(20.dp),
    ) {
        Text("SAKU", style = MaterialTheme.typography.labelLarge, color = ink, fontWeight = FontWeight.Bold)
        Text(
            when (dueToday) {
                null -> "…"
                0 -> "Tidak ada tenggat hari ini"
                else -> "$dueToday tugas jatuh tempo"
            },
            style = MaterialTheme.typography.headlineSmall, color = ink, fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onCapture, colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = Color.White)) {
            Icon(painterResource(R.drawable.ic_capture), null, Modifier.size(18.dp))
            Text("Tangkap cepat", Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun Stat(label: String, value: UInt?, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value?.toString() ?: "–", style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun IconBubble(@DrawableRes icon: Int, accent: Color) {
    Box(Modifier.size(40.dp).background(accent.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = accent)
    }
}

@Composable
private fun ToolCard(tool: Tool, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(14.dp)) {
            IconBubble(tool.icon, Accents[tool.ordinal % Accents.size])
            Text(tool.title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(tool.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 2)
        }
    }
}
