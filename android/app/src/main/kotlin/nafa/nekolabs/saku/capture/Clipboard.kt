package nafa.nekolabs.saku.capture

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

/** Largest text accepted from another app or the clipboard. */
const val MAX_INPUT = 100_000

data class Clip(val text: String, val sensitive: Boolean)

/** Android only allows this while the app has focus. */
fun readClipboard(context: Context): Clip? {
    val clip = context.getSystemService(ClipboardManager::class.java).primaryClip ?: return null
    val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.take(MAX_INPUT)
    if (text.isNullOrBlank()) return null
    val sensitive = Build.VERSION.SDK_INT >= 24 &&
        clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true
    return Clip(text, sensitive)
}

fun copyToClipboard(context: Context, text: String, sensitive: Boolean) {
    val clip = ClipData.newPlainText("SAKU", text)
    if (sensitive) {
        clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
