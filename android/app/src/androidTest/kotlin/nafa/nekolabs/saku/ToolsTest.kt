package nafa.nekolabs.saku

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import nafa.nekolabs.saku.ffi.qrEncode
import nafa.nekolabs.saku.tools.decodeBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ToolsTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun qrSurvivesABitmapRoundTrip() {
        val matrix = qrEncode("halo ☕")
        val side = matrix.size.toInt()
        val scale = 6
        val bitmap = Bitmap.createBitmap(side * scale, side * scale, Bitmap.Config.ARGB_8888)
        for (y in 0 until side * scale) {
            for (x in 0 until side * scale) {
                val dark = matrix.dark[y / scale * side + x / scale]
                bitmap.setPixel(x, y, if (dark) Color.BLACK else Color.WHITE)
            }
        }
        assertEquals("halo ☕", decodeBitmap(bitmap))
        bitmap.eraseColor(Color.WHITE)
        assertNull(decodeBitmap(bitmap))
    }

    @Test
    fun qrScreenDrawsACode() {
        ui.onNodeWithText("Kode QR").performScrollTo().performClick()
        ui.onNodeWithTag("qr-input").performTextInput("uji")
        ui.onNodeWithText("Buat kode").performClick()
        ui.onNodeWithTag("qr-code").assertExists()
    }

    @Test
    fun converterShowsAResult() {
        ui.onNodeWithText("Konverter").performScrollTo().performClick()
        ui.onNodeWithTag("convert-input").performTextInput("2,5")
        // Defaults are mm to cm.
        ui.onNodeWithText("0.25 cm").assertExists()
    }
}
