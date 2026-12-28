# Changelog

## 0.2.0 (2026-12-28)

### Changed
- New interface: home screen with an overview, bottom navigation (Home, Notes, Tasks, Capture),
  card grid for notes, card list for tasks.
- ARMv7 phones are supported alongside ARM64.

### Fixed
- An unsaved note draft is written to the database when the app is left, instead of being kept in
  Android's size-limited instance state.
- Expired sensitive captures are removed when the app starts; deleted data is overwritten.
- Lists load previews, not whole notes.
- A failed multi-file operation no longer leaks file descriptors.
- Reminders are set again after an app update.
- Deleting a task or permanently deleting a note asks first.

### Security
- `zip` 2.6.1 to 9.10.1 and bundled SQLite (`rusqlite` 0.37 to 0.44) to clear published advisories.

## 0.1.0

First version: capture, notes, tasks, file tools, QR, converters, network checks, dashboard.
