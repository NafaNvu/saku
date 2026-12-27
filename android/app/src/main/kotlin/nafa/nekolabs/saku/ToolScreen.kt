package nafa.nekolabs.saku

import androidx.compose.runtime.Composable
import nafa.nekolabs.saku.capture.CaptureScreen

/** Routes a tile to its screen. */
@Composable
fun ToolScreen(tool: Tool, onBack: () -> Unit) {
    when (tool) {
        Tool.CAPTURE -> CaptureScreen(onBack)
    }
}
