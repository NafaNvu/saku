package nafa.nekolabs.saku

import android.app.Application
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nafa.nekolabs.saku.ffi.CoreConfig
import nafa.nekolabs.saku.ffi.SakuCore

/** Holds the single Rust core for the process. */
class SakuApp : Application() {
    /** Opening runs migrations, so first access must be off the main thread: use [core]. */
    val lazyCore: SakuCore by lazy {
        SakuCore.open(CoreConfig(dataDir = filesDir.absolutePath, cacheDir = cacheDir.absolutePath))
    }

    suspend fun <T> core(block: (SakuCore) -> T): Result<T> =
        withContext(Dispatchers.IO) {
            // Core errors carry codes only, never user content, so they are safe to log.
            runCatching { block(lazyCore) }.onFailure { Log.e("SAKU", "core call failed", it) }
        }
}
