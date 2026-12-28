# Audit (2026-12-28)

CI run 52281034701 (branch `foundation`) passed. Emulators are x86_64, so timings and memory are
indicative only and say nothing exact about a real phone.

## Verified
- Rust: fmt, clippy with warnings as errors, 33 tests; Kotlin-Rust host test: 12 checks
- Instrumented tests on API 26 and 35 with wifi and mobile data off; again on API 35 at font scale 1.5
- Minified build: launches, 3000 random input events without a crash or ANR in the app
- Cold start: 772-880 ms (API 26), 980-1379 ms (API 35)
- Memory on the home screen: total PSS 28 MB (API 26), 36 MB (API 35)
- No running services; no measurable idle CPU
- No Google Play services or Firebase in the release dependencies
- Database, 5000 notes, x86_64 build host: list 200 in under 1 ms; search matching all, 18 ms
- No key or password found in the git history (pattern search)

## Open findings
| Priority | Finding |
| --- | --- |
| P1 | No release key configured in GitHub, so no signed APK or AAB |
| P1 | Never run on a physical ARM phone; ARMv7 builds but is not executed by any test |
| P1 | No backup or export; uninstalling loses all data |
| P2 | Database is not encrypted (protected by the app sandbox only); no app lock |
| P2 | Tasks that became due while the phone was off are not notified |
| P2 | Long file jobs have no foreground service and may be ended in the background |
| P2 | The file passphrase is lost if the screen is rebuilt while a file picker is open (fails safely) |
| P3 | `curve25519-dalek` 4.1.4 advisory RUSTSEC-2026-0620 (via `age`): affects the AVX-512 x86 backend only, not ARM |
| P3 | Unmaintained transitive crates: `basic-toml`, `chrono`, `proc-macro-error2` |
| P3 | TLS uses the deprecated `ring` provider (no post-quantum key exchange) |
| P3 | Newer AndroidX, Kotlin and JNA versions exist |

## Not applicable
There are no API credentials, cloud calls or plugins in the app, so credential handling and plugin
isolation have nothing to audit yet.

## Not verified
Camera scanning, system file pickers, reminders firing, the Quick Settings tile and share targets,
TLS against real servers, the Android 17 local network prompt, and the look of the new interface
(no screenshots were reviewed).
