package nafa.nekolabs.saku.tools

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import nafa.nekolabs.saku.ffi.qrDecode

/** Camera preview that reports the first QR code it sees. The camera stops when this leaves the screen. */
@Composable
fun CameraScanner(onFound: (String) -> Unit) {
    val activity = LocalActivity.current as ComponentActivity
    val found by rememberUpdatedState(onFound)
    val controller = remember { LifecycleCameraController(activity) }

    DisposableEffect(controller) {
        val executor = Executors.newSingleThreadExecutor()
        val done = AtomicBoolean(false)
        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        controller.imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
        controller.setImageAnalysisAnalyzer(executor) { image ->
            image.use {
                if (done.get()) return@use
                // Plane 0 of a YUV frame is already the grayscale image.
                val plane = it.planes[0]
                val luma = ByteArray(plane.buffer.remaining()).also(plane.buffer::get)
                val text = runCatching {
                    qrDecode(luma, it.width.toUInt(), it.height.toUInt(), plane.rowStride.toUInt())
                }.getOrNull()
                if (text != null && done.compareAndSet(false, true)) activity.runOnUiThread { found(text) }
            }
        }
        controller.bindToLifecycle(activity)
        onDispose {
            done.set(true)
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            executor.shutdown()
        }
    }
    AndroidView(
        factory = { PreviewView(it).apply { this.controller = controller } },
        modifier = Modifier.fillMaxWidth().height(320.dp),
    )
}
