package nafa.nekolabs.saku.capture

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nafa.nekolabs.saku.SakuApp
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.LocalApp
import nafa.nekolabs.saku.ui.SakuTheme
import nafa.nekolabs.saku.ui.rememberActions

/**
 * Small dialog for text arriving from the share sheet, the selection menu, the Quick Settings tile
 * or the app shortcut. Nothing is saved until the user taps Simpan.
 */
class CaptureActivity : ComponentActivity() {
    private var text by mutableStateOf("")
    private var source = "clipboard"
    private var sensitive by mutableStateOf(false)
    private var fromClipboard = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = when (intent.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT).also { source = "share" }
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT).also { source = "selection" }
            else -> null.also { fromClipboard = savedInstanceState == null }
        }
        text = savedInstanceState?.getString("text") ?: shared?.toString()?.take(MAX_INPUT).orEmpty()
        sensitive = savedInstanceState?.getBoolean("sensitive") ?: false
        setContent {
            CompositionLocalProvider(LocalApp provides application as SakuApp) {
                SakuTheme { Dialog() }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("text", text)
        outState.putBoolean("sensitive", sensitive)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && fromClipboard) {
            fromClipboard = false
            readClipboard(this)?.let { text = it.text; sensitive = it.sensitive }
        }
    }

    @Composable
    private fun Dialog() {
        val actions = rememberActions()
        AlertDialog(
            onDismissRequest = ::finish,
            title = { Text("Tangkap ke SAKU") },
            text = {
                androidx.compose.foundation.layout.Column {
                    OutlinedTextField(text, { text = it.take(MAX_INPUT) }, Modifier.heightIn(max = 240.dp))
                    if (sensitive) Text("Ditandai sensitif: dihapus otomatis setelah 1 jam.")
                    ErrorText(actions.error)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank() && !actions.busy,
                    onClick = {
                        actions.run({ it.captureAdd(text, source, sensitive) }) {
                            Toast.makeText(this, "Tersimpan", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    },
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = ::finish) { Text("Batal") } },
        )
    }
}
