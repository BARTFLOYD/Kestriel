# Kestriel v1.0.0 — release notes

## Shipped

- Media library with single-file import and SAF folder scan
- Media3 player with play/pause, seek ±10s, speed, volume/mute, repeat, shuffle, resume position
- Background audio via MediaSession service
- Download queue (pause/resume/cancel, Range resume, concurrency limit 2)
- SSRF-hardened downloads (https, public resolve, redirect re-check)
- Cobalt integration (LAN base allowed; media URLs public-checked; confirm before enqueue)
- Private vault (KST2 AES-GCM seals, PBKDF2 600k for new vaults, encrypted Cobalt API key)
- In-app browser (https-only navigations)
- Settings: theme, destination (library/vault), Cobalt, playback defaults

## Deferred (post-v1.0.0)

- Picture-in-Picture
- Subtitle track and audio track pickers
- Aspect ratio modes
- MediaStore device-wide scan
- Full browser bookmarks / history UI polish
- Playlist reorder / remove entries UI
- Vault streaming FD API for playback without temp file
- WorkManager re-drive of killed downloads (v1: partial files + user resume)
- Cobalt multi-quality picker sheet (v1: first safe option + confirm)
- Raising PBKDF2 on existing vaults created before iters field (new vaults use 600k)

## Security notes

- Download sink rejects non-public destinations
- Cobalt API key stored in EncryptedSharedPreferences
- Vault seals use KST2 frame binding; KST1 rejected
- Decrypted vault opens live under app-private `filesDir/vault-open` and are wiped on lock
