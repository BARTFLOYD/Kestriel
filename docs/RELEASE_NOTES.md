# Kestriel v1.0.0 — release notes

## Shipped

### Library
- Import file, recursive SAF scan, MediaStore + runtime permissions
- Search box, favorites filter, sort name/added, Fav/Unfav, Seal to vault
- Human-readable sizes; Library/Vault/Downloads use LazyColumn where listed
- UI modules: screens per file; Theme→Color/Typography/Spacing; shell→KestrielAppShell; Room entities/DAOs per type; PlayerUiState; AppSettings; BrowserTab
- UI filters rememberSaveable (search, favorites, download status, playlist selection)

### Player
- Media3 transport, seek slider, ±10s, speed, mute, repeat, shuffle
- Aspect / audio / subtitle cycles, PiP, keepScreenOn, position poll
- Resume position memory

### Downloads
- Queue pause/resume/cancel, status filter chips, Range, concurrency 2
- Clear finished tasks, human sizes, WorkManager resume
- SSRF policy + confirm-before-enqueue

### Cobalt
- Self-hosted base, encrypted API key, multi-quality picker

### Vault
- KST2 AES-GCM, PBKDF2 600k (+ upgrade on unlock)
- memfd FD play (API 30+), frame-by-frame openSealFromFile
- Wipe orphans on start; delete sealed items

### Playlists
- Create/delete, add/remove, reorder, multi-select, select-all, bulk remove

### Browser
- https-only WebView, history, bookmarks, clear from Settings

### App shell
- Theme system / dark-light-system, Fraunces + Source Sans 3
- 4-tab + More via **NavHost + Kotlin Serialization routes** (`@Serializable data object`), save/restore state, tablet-first CI APK
- Settings About (version), GPL-3.0

## Still thin / next

- Drag-and-drop playlist reorder
- True progressive decrypt DataSource (play while decrypting)
- Optional Rust/JNI seal path

## Security notes

- Non-public download destinations rejected
- Cobalt key in EncryptedSharedPreferences
- KST2 only; KST1 rejected
- Opens: memfd or wiped vault-open
