package nafa.nekolabs.saku

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import nafa.nekolabs.saku.ffi.FileJob
import nafa.nekolabs.saku.ffi.NamedFd
import nafa.nekolabs.saku.ffi.OutputSink
import nafa.nekolabs.saku.ffi.fileDecrypt
import nafa.nekolabs.saku.ffi.fileEncrypt
import nafa.nekolabs.saku.ffi.fileUnzip
import nafa.nekolabs.saku.ffi.fileZip
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android file descriptors handed to Rust. The system file pickers are not driven here. */
@RunWith(AndroidJUnit4::class)
class FilesTest {
    private val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "files-test")
        .apply { deleteRecursively(); mkdirs() }

    private fun read(file: File) = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).detachFd()

    private fun write(file: File) = ParcelFileDescriptor.open(
        file,
        ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE,
    ).detachFd()

    @Test
    fun zipThenExtractThroughCallback() {
        val input = File(dir, "a.txt").apply { writeText("isi arsip") }
        val archive = File(dir, "a.zip")
        fileZip(listOf(NamedFd("folder.txt", read(input))), write(archive), FileJob())

        val out = File(dir, "out.txt")
        val sink = object : OutputSink {
            override fun create(path: String) = write(out)
        }
        assertEquals(1u, fileUnzip(read(archive), sink, FileJob()))
        assertEquals("isi arsip", out.readText())
    }

    @Test
    fun encryptThenDecrypt() {
        val input = File(dir, "p.txt").apply { writeText("rahasia") }
        val sealed = File(dir, "p.age")
        val opened = File(dir, "p.out")
        fileEncrypt(read(input), write(sealed), "kata-sandi-uji", FileJob())
        fileDecrypt(read(sealed), write(opened), "kata-sandi-uji", FileJob())
        assertEquals("rahasia", opened.readText())
    }
}
