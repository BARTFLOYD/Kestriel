# Kestriel v1.0.0 — release notes

## Shipped

- Media library: single-file import, **recursive SAF tree scan** (depth/count bounded), **MediaStore** audio/video import
- Media3 player: play/pause, seek ±10s, speed, volume/mute, repeat, shuffle, resume position
- **Aspect ratio cycle** (fit / zoom / fill), **audio track cycle**, **subtitle track cycle**
- **Picture-in-Picture** entry from player chrome (O+)
- Background audio via MediaSession service
- Download queue (pause/resume/cancel, Range resume, concurrency limit 2)
- **WorkManager** unique resume work after process death (re-pumps active queue)
- SSRF-hardened downloads (https, public resolve, redirect re-check)
- Cobalt integration (LAN base allowed; media URLs public-checked; confirm before enqueue)
- **Cobalt multi-quality picker** (list options, then confirm URL)
- Private vault (KST2 AES-GCM seals, PBKDF2 600k for new vaults, encrypted Cobalt API key)
- Vault **openReadableFd** for playback handoff (still backed by wiped private open file)
- Playlists: create, **delete**, **add/remove entries**, **reorder** up/down
- In-app browser (https-only navigations) + **recent history** (DataStore, 30 URLs)
- Vault item **tap-to-play** via openToTemp / openReadableFd (wiped on lock)
- Vault **stream-decrypt** media frames to open file (no full plaintext byte[] in RAM)
- **PBKDF2 upgrade on unlock** when meta iters < 600k (rewraps data key, rewrites vault.meta)
- Library **Seal** action → vault when unlocked
- Browser **bookmarks** (star/unstar) + history panel
- MediaStore scan **runtime permission** gate (READ_MEDIA_* / READ_EXTERNAL_STORAGE)
- Settings: theme, destination (library/vault), Cobalt, playback defaults
- UI craft: Fraunces + **Source Sans 3** (Regular/Medium/Semibold real TTFs), spacing tokens, 4+More nav
- License: **GPL-3.0** (personal single-user project, open source)

## Still thin / next

- Vault open: **memfd FD on API 30+** (no durable plaintext file); older API wiped open file; seal read frame-by-frame via openSealFromFile

## Security notes

- Download sink rejects non-public destinations
- Cobalt API key stored in EncryptedSharedPreferences
- Vault seals use KST2 frame binding; KST1 rejected
- Decrypted vault opens live under app-private `filesDir/vault-open` and are wiped on lock
