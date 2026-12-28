package nafa.nekolabs.saku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nafa.nekolabs.saku.R
import nafa.nekolabs.saku.SakuApp
import nafa.nekolabs.saku.ffi.SakuException

val LocalApp = staticCompositionLocalOf<SakuApp> { error("SakuApp not provided") }

/** Title bar with an optional back button, then the screen content. */
@Composable
fun Screen(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Kembali") }
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** Short message for the user. Error details never contain their data. */
fun Throwable.userMessage(): String = when (this) {
    is SakuException.Validation -> "Input tidak valid: $field"
    is SakuException.NotFound -> "Data tidak ditemukan"
    is SakuException.Conflict -> "Data sudah berubah, buka lagi"
    is SakuException.LimitExceeded -> "Melebihi batas: $limit"
    is SakuException.Io -> "Gagal membaca atau menulis berkas ($detail)"
    is SakuException.Network -> "Jaringan gagal ($detail)"
    is SakuException.Storage -> "Database gagal ($detail)"
    is SakuException.Cancelled -> "Dibatalkan"
    else -> "Gagal: ${javaClass.simpleName}"
}
