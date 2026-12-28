package nafa.nekolabs.saku

import androidx.compose.runtime.Composable
import nafa.nekolabs.saku.capture.CaptureScreen
import nafa.nekolabs.saku.files.FilesScreen
import nafa.nekolabs.saku.net.NetworkScreen
import nafa.nekolabs.saku.notes.NotesScreen
import nafa.nekolabs.saku.tools.ConvertScreen
import nafa.nekolabs.saku.tools.QrScreen

/** Routes a tile to its screen. */
@Composable
fun ToolScreen(tool: Tool, onBack: () -> Unit) {
    when (tool) {
        Tool.CAPTURE -> CaptureScreen(onBack)
        Tool.NOTES -> NotesScreen(onBack)
        Tool.FILES -> FilesScreen(onBack)
        Tool.QR -> QrScreen(onBack)
        Tool.CONVERT -> ConvertScreen(onBack)
        Tool.NETWORK -> NetworkScreen(onBack)
    }
}
