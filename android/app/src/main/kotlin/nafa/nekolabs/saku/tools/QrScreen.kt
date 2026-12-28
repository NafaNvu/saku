package nafa.nekolabs.saku.tools

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nafa.nekolabs.saku.capture.copyToClipboard
import nafa.nekolabs.saku.ffi.Matrix
import nafa.nekolabs.saku.ffi.qrEncode
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.userMessage

@Composable
fun QrScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var draft by rememberSaveable { mutableStateOf("") }
    var scanned by rememberSaveable { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var matrix by remember { mutableStateOf<Matrix?>(null) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scanning = granted
        if (!granted) error = "Izin kamera ditolak. Pindai dari gambar masih bisa dipakai."
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching { loadScaled(context.contentResolver, uri)?.let(::decodeBitmap) }
            }
            scanned = result.getOrNull()
            error = if (scanned == null) "Kode QR tidak ditemukan di gambar" else null
        }
    }

    Screen("Kode QR", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasCamera) Button(onClick = {
                    error = null
                    scanned = null
                    if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        scanning = !scanning
                    } else {
                        permission.launch(Manifest.permission.CAMERA)
                    }
                }) { Text(if (scanning) "Tutup kamera" else "Pindai kamera") }
                OutlinedButton(onClick = { scanning = false; picker.launch("image/*") }) { Text("Dari gambar") }
            }
            if (scanning) CameraScanner { scanned = it; scanning = false }
            scanned?.let { text ->
                // Scanned content is only shown; nothing is opened automatically.
                SelectionContainer { Text(text) }
                TextButton(onClick = { copyToClipboard(context, text, false) }) { Text("Salin hasil") }
            }
            ErrorText(error)
            OutlinedTextField(
                draft, { draft = it.take(1500); matrix = null },
                Modifier.fillMaxWidth().testTag("qr-input"),
                label = { Text("Isi kode QR") }, maxLines = 4,
            )
            Button(
                enabled = draft.isNotEmpty(),
                onClick = {
                    runCatching { qrEncode(draft) }
                        .onSuccess { matrix = it; error = null }
                        .onFailure { error = it.userMessage() }
                },
            ) { Text("Buat kode") }
            matrix?.let { QrCode(it, Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f).testTag("qr-code")) }
        }
    }
}

/** Always dark on white, whatever the theme, so scanners can read it. */
@Composable
private fun QrCode(matrix: Matrix, modifier: Modifier) {
    Canvas(modifier) {
        val side = matrix.size.toInt()
        // Whole pixels per module avoid seams between squares.
        val cell = floor(size.minDimension / side)
        drawRect(Color.White, size = Size(cell * side, cell * side))
        matrix.dark.forEachIndexed { i, dark ->
            if (dark) drawRect(Color.Black, Offset(i % side * cell, i / side * cell), Size(cell, cell))
        }
    }
}
