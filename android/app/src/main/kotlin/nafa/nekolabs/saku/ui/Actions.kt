package nafa.nekolabs.saku.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import nafa.nekolabs.saku.SakuApp
import nafa.nekolabs.saku.ffi.SakuCore

/** Runs core calls for one screen, keeping the last error and a reload counter. */
class Actions(private val app: SakuApp, private val scope: CoroutineScope) {
    var error by mutableStateOf<String?>(null)
    var version by mutableIntStateOf(0)
        private set
    var busy by mutableStateOf(false)
        private set

    fun <T> run(block: (SakuCore) -> T, onDone: (T) -> Unit = {}) {
        scope.launch {
            busy = true
            app.core(block)
                .onSuccess { error = null; version++; onDone(it) }
                .onFailure { error = it.userMessage() }
            busy = false
        }
    }
}

@Composable
fun rememberActions(): Actions {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    return remember { Actions(app, scope) }
}

/** Reads from the core again whenever a key changes. Null while loading or on failure. */
@Composable
fun <T> Actions.load(vararg keys: Any?, block: (SakuCore) -> T): State<T?> {
    val app = LocalApp.current
    return produceState<T?>(null, version, *keys) {
        app.core(block).onSuccess { value = it }.onFailure { error = it.userMessage() }
    }
}

@Composable
fun ErrorText(message: String?) {
    if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
}
