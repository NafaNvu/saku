package nafa.nekolabs.saku.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.load
import nafa.nekolabs.saku.ui.rememberActions

@Composable
fun CaptureScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val actions = rememberActions()
    var draft by rememberSaveable { mutableStateOf("") }
    val items by actions.load { it.captureList(200u) }

    Screen("Tangkap Cepat", onBack) {
        OutlinedTextField(
            draft, { draft = it.take(MAX_INPUT) },
            Modifier.fillMaxWidth().testTag("capture-input"),
            label = { Text("Teks, tautan, nomor…") }, maxLines = 4,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = draft.isNotBlank(),
                onClick = { actions.run({ it.captureAdd(draft, "typed", false) }) { draft = "" } },
            ) { Text("Simpan") }
            TextButton(onClick = {
                val clip = readClipboard(context)
                if (clip == null) actions.error = "Clipboard kosong"
                else actions.run({ it.captureAdd(clip.text, "paste", clip.sensitive) })
            }) { Text("Tempel dari clipboard") }
        }
        ErrorText(actions.error)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items.orEmpty(), key = { it.id }) { item ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp)) {
                        Text(if (item.sensitive) "••••••" else item.content, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(item.kind, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Row {
                            // The list holds only a preview, so copying reads the whole text.
                            TextButton(onClick = {
                                actions.run({ it.captureGet(item.id) }) { full -> copyToClipboard(context, full.content, full.sensitive) }
                            }) { Text("Salin") }
                            if (!item.sensitive) {
                                TextButton(onClick = { actions.run({ it.capturePromote(item.id, false) }) }) { Text("Jadi catatan") }
                                TextButton(onClick = { actions.run({ it.capturePromote(item.id, true) }) }) { Text("Jadi tugas") }
                            }
                            TextButton(onClick = { actions.run({ it.captureDelete(item.id) }) }) { Text("Hapus") }
                        }
                    }
                }
            }
        }
    }
}
