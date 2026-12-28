#!/usr/bin/env bash
# Host test of the real Kotlin <-> Rust boundary (no Android needed).
# Needs: cargo, a JDK, a Gradle install (for its Kotlin compiler jars) and the JNA jar.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
gradle_lib="${GRADLE_LIB:-/opt/gradle/lib}"
jna="${JNA_JAR:-/usr/share/java/jna.jar}"
[ -f "$jna" ] || { echo "JNA jar not found, set JNA_JAR" >&2; exit 1; }
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT

cd "$root/rust"
cargo build --quiet -p saku-ffi --features test-hooks --target-dir target/interop
lib="$PWD/target/interop/debug/libsaku.so"
cargo run --quiet -p uniffi-bindgen -- generate --library "$lib" --language kotlin --no-format --out-dir "$out/gen"

jar() { find "$gradle_lib" -maxdepth 1 -name "$1" | head -1; }
compiler_cp="$(jar 'kotlin-compiler-embeddable-*.jar'):$(jar 'kotlin-stdlib-[0-9]*.jar'):$(jar 'kotlin-reflect-*.jar'):$(jar 'kotlin-script-runtime-*.jar'):$(jar 'trove4j-*.jar'):$(jar 'kotlinx-coroutines-core-jvm-*.jar'):$(jar 'annotations-*.jar')"
stdlib="$(jar 'kotlin-stdlib-[0-9]*.jar')"

java -cp "$compiler_cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -classpath "$stdlib:$jna" -d "$out/classes" \
  $(find "$out/gen" -name '*.kt') "$root/interop-test/InteropTest.kt"

java -Djna.library.path="$(dirname "$lib")" -cp "$out/classes:$stdlib:$jna" InteropTestKt
