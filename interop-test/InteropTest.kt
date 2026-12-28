import nafa.nekolabs.saku.ffi.*

private var passed = 0

private fun check(name: String, ok: Boolean) {
    if (!ok) { System.err.println("FAIL $name"); kotlin.system.exitProcess(1) }
    passed++
    println("ok   $name")
}

fun main() {
    val tmp = System.getProperty("java.io.tmpdir")

    SakuCore.open(CoreConfig(dataDir = tmp, cacheDir = tmp)).use { core ->
        val info = core.info()
        check("record crosses the boundary", info.version == "0.1.0" && info.arch.isNotEmpty())
        check("database is migrated", info.schemaVersion == 1u)
    }

    val error = runCatching { SakuCore.open(CoreConfig("relative", tmp)) }.exceptionOrNull()
    check("typed error reaches Kotlin", error is SakuException.Validation && error.field == "data_dir")

    val closed = SakuCore.open(CoreConfig(tmp, tmp)).also { it.close() }
    check("use after close is rejected", runCatching { closed.info() }.exceptionOrNull() is IllegalStateException)

    val panic = runCatching { testPanic() }.exceptionOrNull()
    check("Rust panic becomes an exception", panic != null && panic.javaClass.simpleName == "InternalException")
    check("library still works after a panic", SakuCore.open(CoreConfig(tmp, tmp)).use { it.info().version == "0.1.0" })

    val dir = java.nio.file.Files.createTempDirectory("saku").toFile()
    SakuCore.open(CoreConfig(dir.path, dir.path)).use { core ->
        core.captureAdd("https://example.com", "paste", false)
        check("capture is classified", core.captureList(10u).single().kind == "url")
        val note = core.noteCreate("Belanja", "kopi \u2615 \ud83d\ude00")
        check("unicode text round trips", core.noteGet(note.id).body == "kopi \u2615 \ud83d\ude00")
        check("search finds the note", core.noteList("kop", false, 10u).single().id == note.id)
        core.noteUpdate(note.id, note.revision, "Belanja", "teh")
        val stale = runCatching { core.noteUpdate(note.id, note.revision, "a", "b") }.exceptionOrNull()
        check("stale update is a conflict", stale is SakuException.Conflict)
        val task = core.taskCreate("minum", "", System.currentTimeMillis() + 60_000, "daily")
        check("repeat creates the next task", core.taskComplete(task.id, 420) != null)
    }
    dir.deleteRecursively()

    val qr = qrEncode("uji")
    val side = qr.size.toInt() * 4
    val luma = ByteArray(side * side) { i ->
        val module = (i / side / 4) * qr.size.toInt() + (i % side) / 4
        if (qr.dark[module]) 0 else -1
    }
    check("QR survives a byte array round trip", qrDecode(luma, side.toUInt(), side.toUInt(), side.toUInt()) == "uji")

    println("$passed checks passed")
}
