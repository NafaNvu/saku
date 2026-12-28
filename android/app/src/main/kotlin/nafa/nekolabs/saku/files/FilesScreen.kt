package nafa.nekolabs.saku.files

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nafa.nekolabs.saku.ffi.FileJob
import nafa.nekolabs.saku.ffi.NamedFd
import nafa.nekolabs.saku.ffi.SakuException
import nafa.nekolabs.saku.ffi.fileDecrypt
import nafa.nekolabs.saku.ffi.fileEncrypt
import nafa.nekolabs.saku.ffi.fileSha256
import nafa.nekolabs.saku.ffi.fileUnzip
import nafa.nekolabs.saku.ffi.fileZip
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.userMessage

/**
 * File work outlives the screen: leaving it or rotating must not skip the cleanup of a failed
 * output. There is no foreground service, so Android may still end a long job in the background.
 */
private object FileRunner {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    var job by mutableStateOf<FileJob?>(null)
    var bytes by mutableStateOf(0L)
    var message by mutableStateOf<String?>(null)

    fun start(onFail: () -> Unit = {}, block: (FileJob) -> String) {
        if (job != null) return
        val current = FileJob()
        job = current
        bytes = 0
        message = null
        scope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching { block(current) }.getOrElse {
                    onFail()
                    if (it is SakuException.Cancelled) "Dibatalkan" else it.userMessage()
                }
            }
            job = null
        }
    }
}

@Composable
fun FilesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.applicationContext.contentResolver
    var passphrase by remember { mutableStateOf("") } // deliberately never saved
    var expected by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf<Uri?>(null) }
    val zipInputs = remember { mutableStateListOf<Uri>() }
    val running = FileRunner.job

    LaunchedEffect(running) {
        while (running != null) {
            FileRunner.bytes = running.bytesDone().toLong()
            delay(200)
        }
    }

    val hash = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) FileRunner.start { job ->
            val digest = fileSha256(resolver.detach(uri, "r"), job)
            val wanted = expected.trim().lowercase()
            val verdict = when {
                wanted.isEmpty() -> ""
                wanted == digest -> "\nCocok ✓"
                else -> "\nTIDAK cocok ✗"
            }
            "SHA-256:\n$digest$verdict"
        }
    }

    val zipOutput = rememberLauncherForActivityResult(CreateDocument("application/zip")) { target ->
        val inputs = zipInputs.toList()
        if (target != null && inputs.isNotEmpty()) FileRunner.start({ resolver.discard(target) }) { job ->
            val opened = inputs.map { NamedFd(resolver.displayName(it), resolver.detach(it, "r")) }
            val count = fileZip(opened, resolver.detach(target, "rwt"), job)
            "$count berkas dikompres"
        }
    }
    val zipPick = rememberLauncherForActivityResult(OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            zipInputs.clear()
            zipInputs.addAll(uris)
            zipOutput.launch("arsip.zip")
        }
    }

    val unzipTarget = rememberLauncherForActivityResult(OpenDocumentTree()) { tree ->
        val archive = source
        if (tree != null && archive != null) FileRunner.start { job ->
            val count = fileUnzip(resolver.detach(archive, "r"), TreeSink(resolver, tree), job)
            "$count berkas diekstrak"
        }
    }
    val unzipPick = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) {
            source = uri
            unzipTarget.launch(null)
        }
    }

    val encryptOutput = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { target ->
        val input = source
        val secret = passphrase
        if (target != null && input != null) FileRunner.start({ resolver.discard(target) }) { job ->
            fileEncrypt(resolver.detach(input, "r"), resolver.detach(target, "wt"), secret, job)
            "Berkas terenkripsi dibuat. Berkas asli tidak dihapus."
        }
    }
    val encryptPick = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) {
            source = uri
            encryptOutput.launch(resolver.displayName(uri) + ".age")
        }
    }
    val decryptOutput = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { target ->
        val input = source
        val secret = passphrase
        if (target != null && input != null) FileRunner.start({ resolver.discard(target) }) { job ->
            fileDecrypt(resolver.detach(input, "r"), resolver.detach(target, "wt"), secret, job)
            "Berkas didekripsi"
        }
    }
    val decryptPick = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) {
            source = uri
            decryptOutput.launch(resolver.displayName(uri).removeSuffix(".age"))
        }
    }

    Screen("Perkakas Berkas", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (running != null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Memproses… ${FileRunner.bytes / 1024} KB")
                TextButton(onClick = { running.cancel() }) { Text("Batalkan") }
            }
            FileRunner.message?.let { SelectionContainer { Text(it) } }

            Text("Periksa hash", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(expected, { expected = it }, Modifier.fillMaxWidth(), label = { Text("Hash pembanding (opsional)") }, singleLine = true)
            Button(enabled = running == null, onClick = { hash.launch(arrayOf("*/*")) }) { Text("Pilih berkas untuk SHA-256") }

            Text("Arsip ZIP", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = running == null, onClick = { zipPick.launch(arrayOf("*/*")) }) { Text("Kompres") }
                Button(enabled = running == null, onClick = { unzipPick.launch(arrayOf("application/zip")) }) { Text("Ekstrak") }
            }

            Text("Enkripsi (format age)", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                passphrase, { passphrase = it }, Modifier.fillMaxWidth(),
                label = { Text("Kata sandi (min. 8 karakter)") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            Text("Kata sandi yang lupa tidak bisa dipulihkan.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ready = running == null && passphrase.length >= 8
                Button(enabled = ready, onClick = { encryptPick.launch(arrayOf("*/*")) }) { Text("Enkripsi") }
                Button(enabled = ready, onClick = { decryptPick.launch(arrayOf("*/*")) }) { Text("Dekripsi") }
            }
        }
    }
}
