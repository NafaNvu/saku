# SAKU

Offline-first Android utility hub. Kotlin + Jetpack Compose UI, Rust core, UniFFI between them.

Features: quick capture, notes and tasks, file tools (SHA-256, ZIP, age encryption), QR codes,
converters, network diagnostics, and a dashboard you can reorder. See `docs/AUDIT.md` for what is
and is not verified, and `CHANGELOG.md` for changes.

## Layout
- `rust/crates/saku-core`, `saku-store` — shared types and SQLite
- `rust/crates/saku-notes`, `saku-files`, `saku-codec`, `saku-net` — feature logic
- `rust/crates/saku-ffi` — the only crate Kotlin sees (`libsaku.so`)
- `android/app` — `nafa.nekolabs.saku`
- `android/core/ffi` — builds Rust and generates Kotlin bindings

## Build
Requirements: JDK 21, Gradle 9.6.1, Android SDK platform 37.1, NDK 28.2.13676358,
Rust with `aarch64-linux-android`, `armv7-linux-androideabi` and `x86_64-linux-android`, `cargo-ndk`.

    cd rust && cargo test --workspace
    scripts/test-interop.sh          # host Kotlin <-> Rust test
    cd android && gradle :app:assembleDebug

GitHub Actions (`.github/workflows/android.yml`) runs all of this and uploads the debug APK, plus a signed release APK when the signing secrets
are set.
