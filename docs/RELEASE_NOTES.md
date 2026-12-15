# Kestriel v1.0.0 — release notes

## Shipped

- Media library: single-file import, recursive SAF tree scan (bounded), MediaStore import + runtime perms
- Favorites toggle on library rows
- Media3 player: seek, speed, mute, repeat, shuffle, resume, aspect ratio, audio/text tracks, PiP
- Background audio (MediaSession)
- Download queue + WorkManager resume after process death
- SSRF-hardened downloads; Cobalt + multi-quality picker + confirm
- Vault KST2 AES-GCM, PBKDF2 600k (upgrade on unlock for legacy meta)
- Vault seal from library; tap-to-play via **memfd FD (API 30+)** or wiped open file; frame-by-frame seal read
- Wipe orphan vault-open files on app start
- Playlists: create/delete, add/remove, reorder, **multi-select + select-all + bulk remove**
- Browser: https-only, history, bookmarks, clear from Settings
- UI: Fraunces + Source Sans 3, spacing tokens, 4+More nav
- License: GPL-3.0 (personal single-user, open source)
- Tablet-first workflow: CI debug APK artifact

## Still thin / next

- Drag-and-drop playlist reorder (touch)
- True on-the-fly decrypt DataSource (no full decrypt-before-play)
- Optional Rust/JNI seal path

## Security notes

- Download sink rejects non-public destinations
- Cobalt API key in EncryptedSharedPreferences
- KST2 frame binding; KST1 rejected
- Decrypted opens: memfd (API 30+) or wiped `filesDir/vault-open`
