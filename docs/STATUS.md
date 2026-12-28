# Status (2026-12-28)

All ten modules of the implementation order are in place.

| Module | State |
| --- | --- |
| 1. Foundation | Built in CI |
| 2. Kotlin-Rust interop | Host test and emulator tests |
| 3. SQLite database | Rust tests and emulator tests |
| 4. Dark dashboard | Emulator tests |
| 5. Quick Capture | Rust and emulator tests |
| 6. Notes and Tasks | Rust and emulator tests |
| 7. File Toolkit | Rust and emulator tests; system file pickers are not driven by tests |
| 8. QR and Converter | Rust and emulator tests; **camera scanning is untested** |
| 9. Network Diagnostics | Rust and emulator tests against loopback; real hosts and TLS untested |
| 10. Customizable dashboard | Rust and emulator tests (hide and restore; reorder buttons not driven) |

## Verified in GitHub Actions (run 52209333994, branch `foundation`)
- `cargo fmt --check`, `cargo clippy -D warnings`, `cargo test --workspace`
- Kotlin-Rust host test
- `lintDebug`, `assembleDebug`, 16 KB alignment check
- Instrumented tests on x86_64 emulators, API 26 and 35
- Minified (R8) build launches and loads the Rust core on both

## Not verified
- Any physical ARM64 device
- A release APK signed with the release key (needs the repository secrets below)
- Android 17 local network permission prompt (emulators stop at API 35)

## Release signing
Add the Actions secrets `SAKU_KEYSTORE_BASE64` and `SAKU_KEYSTORE_PASSWORD`. The next run then
uploads `saku-release-apk`. Never commit the keystore or password.

## Planned in the design, not implemented
- File Toolkit: batch rename, duplicate finder, split/join, image metadata removal
- Foreground service for long file jobs
- Encrypted backup export/import, app lock
- AI and plugin architecture
- Separate feature Gradle modules (features are packages in `:app`)
- Monthly task recurrence ignores daylight saving changes
