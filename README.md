# SAKU

Offline-first Android utility hub. Kotlin + Jetpack Compose UI, Rust core, UniFFI between them.

## Layout
- `rust/crates/saku-core` — platform-independent logic
- `rust/crates/saku-ffi` — the only crate Kotlin sees (`libsaku.so`)
- `android/app` — `nafa.nekolabs.saku`
- `android/core/ffi` — builds Rust and generates Kotlin bindings

## Build
Requirements: JDK 21, Gradle 9.6.1, Android SDK platform 37.1, NDK 28.2.13676358,
Rust with `aarch64-linux-android` and `x86_64-linux-android`, `cargo-ndk`.

    cd rust && cargo test --workspace
    scripts/test-interop.sh          # host Kotlin <-> Rust test
    cd android && gradle :app:assembleDebug

GitHub Actions (`.github/workflows/android.yml`) runs all of this and uploads the debug APK.
