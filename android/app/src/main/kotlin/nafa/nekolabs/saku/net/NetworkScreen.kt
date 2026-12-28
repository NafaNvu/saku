package nafa.nekolabs.saku.net

import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nafa.nekolabs.saku.ffi.netHttpCheck
import nafa.nekolabs.saku.ffi.netIsLocal
import nafa.nekolabs.saku.ffi.netProbe
import nafa.nekolabs.saku.ffi.netResolve
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.Screen
import nafa.nekolabs.saku.ui.userMessage

private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
private const val TIMEOUT_MS = 5_000u

private enum class Check(val title: String) { DNS("DNS"), PORT("Port / ping TCP"), HTTP("HTTP / TLS") }

@Composable
fun NetworkScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var check by rememberSaveable { mutableStateOf(Check.DNS) }
    var target by rememberSaveable { mutableStateOf("") }
    var port by rememberSaveable { mutableStateOf("443") }
    var result by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun url() = target.trim().let { if ("://" in it) it else "https://$it" }

    fun start() {
        scope.launch {
            busy = true
            result = null
            error = null
            val kind = check
            val host = target.trim()
            val number = port.toUShortOrNull() ?: 0u
            val address = url()
            withContext(Dispatchers.IO) { runCatching { run(kind, host, number, address) } }
                .onSuccess { result = it }
                .onFailure { error = it.userMessage() }
            busy = false
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else error = "Izin jaringan lokal ditolak"
    }

    fun startWithPermission() {
        if (Build.VERSION.SDK_INT < 37 || context.checkSelfPermission(LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) {
            start()
            return
        }
        val host = if (check == Check.HTTP) Uri.parse(url()).host.orEmpty() else target.trim()
        scope.launch {
            if (withContext(Dispatchers.IO) { netIsLocal(host) }) permission.launch(LOCAL_NETWORK) else start()
        }
    }

    Screen("Jaringan", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Check.entries.forEach {
                    FilterChip(it == check, { check = it; result = null; error = null }, label = { Text(it.title) })
                }
            }
            OutlinedTextField(
                target, { target = it },
                Modifier.fillMaxWidth().testTag("net-target"),
                label = { Text(if (check == Check.HTTP) "Alamat web" else "Nama host atau IP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
            )
            if (check == Check.PORT) {
                OutlinedTextField(
                    port, { port = it.filter(Char::isDigit).take(5) },
                    Modifier.fillMaxWidth().testTag("net-port"),
                    label = { Text("Port") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            }
            Button(enabled = !busy && target.isNotBlank(), onClick = { startWithPermission() }) {
                Text(if (busy) "Memeriksa…" else "Periksa")
            }
            ErrorText(error)
            result?.let { SelectionContainer { Text(it, style = MaterialTheme.typography.bodyLarge) } }
        }
    }
}

/** Blocking; returns the text to show. */
private fun run(check: Check, host: String, port: UShort, url: String): String = when (check) {
    Check.DNS -> netResolve(host).joinToString("\n")
    Check.PORT -> {
        val report = netProbe(host, port, 4u, TIMEOUT_MS)
        val times = report.timesMs.filterNotNull().map { it.toInt() }
        val summary = if (times.isEmpty()) {
            "Gagal: " + when (report.failure) {
                "refused" -> "koneksi ditolak"
                "timeout" -> "waktu habis"
                "permission" -> "izin ditolak"
                else -> "tidak terjangkau"
            }
        } else {
            "Terhubung ${times.size}/${report.timesMs.size}, rata-rata ${times.average().toInt()} ms"
        }
        "${report.address}:$port\n$summary"
    }
    Check.HTTP -> {
        val report = netHttpCheck(url, TIMEOUT_MS)
        listOfNotNull(
            "Status ${report.status} dalam ${report.millis} ms",
            if (report.tls) "Sertifikat TLS valid" else "Tanpa TLS (tidak terenkripsi)",
            report.server?.let { "Server: $it" },
            report.location?.let { "Dialihkan ke: $it" },
        ).joinToString("\n")
    }
}
