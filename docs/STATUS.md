# Status (2026-12-27)

| Module | State |
| --- | --- |
| 1. Foundation | Built in CI. **Not yet run on a device** |
| 2. Kotlin-Rust interop | Tested on Linux x86_64 (local and CI). **Not yet run on Android** |
| 3-10 | Not started |

## Verified in GitHub Actions (run 52097341797, branch `foundation`)
- `cargo fmt --check`, `cargo clippy -D warnings`
- `cargo test --workspace`: 3 passed
- `scripts/test-interop.sh`: 5 checks passed
- `gradle :app:lintDebug :app:assembleDebug`: successful
- 16 KB zip and ELF alignment check of the debug APK: passed
- APK holds `libsaku.so` for arm64-v8a and x86_64

## Not verified
- Installing and launching the APK on a phone or emulator
- Release build (R8 and the keep rules)

## Known housekeeping
- The workflow's actions run on a deprecated Node 20 runtime (warning only).
- Debug APKs are signed with a key generated on each CI machine, so a newer build
  may need the old one uninstalled first. Fix before the app stores real data.
