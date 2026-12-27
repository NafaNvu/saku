package nafa.nekolabs.saku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nafa.nekolabs.saku.ffi.CoreConfig
import nafa.nekolabs.saku.ffi.SakuCore

private val Colors = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    background = Color(0xFF0E1112),
    surface = Color(0xFF0E1112),
)

/** Foundation screen: proves on a device that the Rust library loads and answers. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val config = CoreConfig(dataDir = filesDir.absolutePath, cacheDir = cacheDir.absolutePath)
        setContent {
            val status by produceState("Loading core…") {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        SakuCore.open(config).use { core ->
                            val info = core.info()
                            "Rust core ${info.version} · ${info.arch}"
                        }
                    }.getOrElse { "Core failed to load: ${it.javaClass.simpleName}" }
                }
            }
            MaterialTheme(colorScheme = Colors) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("SAKU", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                        Text(status)
                    }
                }
            }
        }
    }
}
