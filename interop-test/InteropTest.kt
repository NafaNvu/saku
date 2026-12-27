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

    println("$passed checks passed")
}
