package nafa.nekolabs.saku.files

import android.content.ContentResolver
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.FileNotFoundException
import nafa.nekolabs.saku.ffi.OutputSink

fun ContentResolver.displayName(uri: Uri): String =
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: "berkas"

/** Returns a descriptor that Rust owns and closes. */
fun ContentResolver.detach(uri: Uri, mode: String): Int =
    (openFileDescriptor(uri, mode) ?: throw FileNotFoundException()).detachFd()

/**
 * Opens several files and only then hands their descriptors to Rust. If one of them cannot be
 * opened, the ones already open are closed instead of leaking.
 */
fun ContentResolver.detachAll(requests: List<Pair<Uri, String>>): List<Int> {
    val opened = ArrayList<ParcelFileDescriptor>(requests.size)
    try {
        requests.forEach { (uri, mode) -> opened.add(openFileDescriptor(uri, mode) ?: throw FileNotFoundException()) }
        return opened.map { it.detachFd() }
    } finally {
        // Closing a detached descriptor does nothing.
        opened.forEach { it.close() }
    }
}

/** Removes a half-written result. Best effort: not every provider allows it. */
fun ContentResolver.discard(uri: Uri) {
    runCatching { DocumentsContract.deleteDocument(this, uri) }
}

/**
 * Creates extracted files inside a folder the user picked. Paths are already validated by Rust.
 * Existing files are never overwritten: the provider picks a new name.
 */
class TreeSink(private val resolver: ContentResolver, private val tree: Uri) : OutputSink {
    private val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    private val folders = HashMap<String, Uri>()

    override fun create(path: String): Int = runCatching {
        var parent = root
        val parts = path.split('/')
        val walked = StringBuilder()
        for (folder in parts.dropLast(1)) {
            walked.append(folder).append('/')
            parent = folders.getOrPut(walked.toString()) {
                DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, folder)!!
            }
        }
        val file = DocumentsContract.createDocument(resolver, parent, "application/octet-stream", parts.last())!!
        resolver.detach(file, "w")
    }.getOrDefault(-1)
}
