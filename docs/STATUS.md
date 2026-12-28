# Status (2026-12-28)

All ten modules are in place (version 0.2.0). Verification results, open findings and known
limitations are in [AUDIT.md](AUDIT.md). Changes are in [CHANGELOG.md](../CHANGELOG.md).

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
