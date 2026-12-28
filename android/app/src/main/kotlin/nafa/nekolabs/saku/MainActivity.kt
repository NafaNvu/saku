package nafa.nekolabs.saku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import nafa.nekolabs.saku.capture.CaptureScreen
import nafa.nekolabs.saku.notes.NotesScreen
import nafa.nekolabs.saku.notes.TasksScreen
import nafa.nekolabs.saku.ui.LocalApp
import nafa.nekolabs.saku.ui.SakuTheme

/** The places in the bottom bar. */
enum class Destination(val title: String, @param:DrawableRes val icon: Int) {
    HOME("Beranda", R.drawable.ic_home),
    NOTES("Catatan", R.drawable.ic_note),
    TASKS("Tugas", R.drawable.ic_task),
    CAPTURE("Tangkap", R.drawable.ic_capture),
}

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

/** A bottom bar plus tools opened from the home screen. No navigation library needed. */
@Composable
private fun Root() {
    var place by rememberSaveable { mutableStateOf(Destination.HOME) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val tool = Tool.entries.firstOrNull { it.id == open }
    // Registered before the screens, so a screen's own back handling wins.
    BackHandler(enabled = tool != null || place != Destination.HOME) {
        if (tool != null) open = null else place = Destination.HOME
    }
    // The bar would only take space while typing.
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val bar = tool == null && !typing

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).then(if (bar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
            if (tool != null) {
                ToolScreen(tool) { open = null }
            } else {
                when (place) {
                    Destination.HOME -> Dashboard(onOpen = { open = it.id }, onNavigate = { place = it })
                    Destination.NOTES -> NotesScreen()
                    Destination.TASKS -> TasksScreen()
                    Destination.CAPTURE -> CaptureScreen()
                }
            }
        }
        if (bar) {
            NavigationBar {
                Destination.entries.forEach {
                    NavigationBarItem(
                        selected = place == it,
                        onClick = { place = it },
                        icon = { Icon(painterResource(it.icon), null) },
                        label = { Text(it.title) },
                        modifier = Modifier.testTag("nav-${it.name.lowercase()}"),
                    )
                }
            }
        }
    }
}
