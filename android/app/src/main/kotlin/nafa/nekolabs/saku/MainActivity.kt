package nafa.nekolabs.saku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import nafa.nekolabs.saku.ui.LocalApp
import nafa.nekolabs.saku.ui.SakuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalApp provides application as SakuApp) {
                SakuTheme { Surface(Modifier.fillMaxSize()) { Root() } }
            }
        }
    }
}

/** Two-level navigation: the dashboard and one tool. No navigation library needed. */
@Composable
private fun Root() {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val tool = Tool.entries.firstOrNull { it.id == open }
    BackHandler(enabled = tool != null) { open = null }
    if (tool == null) Dashboard(onOpen = { open = it.id }) else ToolScreen(tool) { open = null }
}
