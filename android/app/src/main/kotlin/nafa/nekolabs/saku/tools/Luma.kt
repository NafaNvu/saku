package nafa.nekolabs.saku.tools

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import nafa.nekolabs.saku.ffi.qrDecode

/** Longest side of a picked image after downscaling; enough for a QR code in a photo. */
private const val MAX_SIDE = 2048

/** Decodes a QR code from a bitmap, or null when there is none. */
fun decodeBitmap(bitmap: Bitmap): String? {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val luma = ByteArray(pixels.size) { i ->
        val p = pixels[i]
        // Transparent pixels count as white, so codes on a clear background still read.
        if (p ushr 24 < 128) {
            (-1).toByte()
        } else {
            (((p shr 16 and 0xFF) * 77 + (p shr 8 and 0xFF) * 150 + (p and 0xFF) * 29) shr 8).toByte()
        }
    }
    return qrDecode(luma, width.toUInt(), height.toUInt(), width.toUInt())
}

/** Loads a picked image no larger than needed. Null when it is not a readable image. */
fun loadScaled(resolver: ContentResolver, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inSampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > MAX_SIDE) inSampleSize *= 2
    }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
