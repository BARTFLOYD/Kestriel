# Kestriel v1.0.0 — release notes

## Unreleased — Cobalt → on-device yt-dlp + UI themes

- **Themes:** CMYK 60/30/10 worlds — Egg, Lambo, Obsidian, Forest, Custom
- Taste polish: probe meta without middle-dot chains; plain empty states


- **Breaking (settings):** Cobalt URL / API key removed. Legacy DataStore keys stripped on next settings write.
- Browser **Extract** uses youtubedl-android (yt-dlp) on device; cookies from WebView jar for logged-in sites.
- Browser **Video Sniffer** via `shouldInterceptRequest` (`.mp4` / `.m3u8` / known CDN patterns); confirm before enqueue.
- Settings: **Update yt-dlp engine** (user-triggered only).
- APK ships native Python + FFmpeg (`extractNativeLibs=true`, abiFilters).
- SSRF: all extractor / sniffer media URLs still pass `UrlSafety.checkMediaUrl`.


## Shipped

### Library
- Import file, recursive SAF scan, MediaStore + runtime permissions
- Search box, favorites filter, sort name/added, Fav/Unfav, Seal to vault
- Human-readable sizes; Library/Vault/Downloads use LazyColumn where listed
- UI modules: screens per file; Theme→Color/Typography/Spacing; shell→KestrielAppShell; Room entities/DAOs per type; PlayerUiState; AppSettings; BrowserTab
- UI filters rememberSaveable (search, favorites, download status, playlist selection)
- Offline MediaProbe: duration + JPEG thumbnails + extras JSON (width/height/bitrate) after scan/import/download
- Room v2: media_items.thumbnailPath + extras; download_tasks.etag + lastModified
- observeRecent() for last-played list
- Library Recent section + thumbnails in MediaListRow; player chrome shows resolution / HDR / track counts from probe

### Player
- Media3 transport, seek slider, ±10s, speed, mute, repeat, shuffle
- Aspect / audio / subtitle cycles, PiP, keepScreenOn, position poll
- Resume position memory

### Downloads
- Queue pause/resume/cancel, status filter chips, Range, concurrency 2
- Clear finished tasks, human sizes, WorkManager resume
- SSRF policy + confirm-before-enqueue
- Destination library or vault (sealBytes on complete when unlocked)
- ETag / Last-Modified captured; If-Range on resume when available (stronger partial resume)
- Multi-connection Range downloads (up to 4) when Accept-Ranges + size ≥ 4 MiB; connection offsets table for resume

### Extraction
- On-device yt-dlp (youtubedl-android) + Browser video sniffer
- Confirm-before-enqueue; UrlSafety on all media URLs

### Vault
- KST2 AES-GCM with per-file nonce, AAD-bound frames (role + chunk index), trailer media-count
- PBKDF2 600k (auto-upgrade on unlock for legacy meta)
- Playback: memfd FD (API 30+) — no durable plaintext file; pre-30 uses random name under filesDir/vault-open
- wipeOrphanOpens() on Application.onCreate; lock() zero-wipes tracked opens
- sealBytes streams (no cacheDir plaintext); openSealFromFile frame-by-frame
- Wipe orphans on start; delete sealed items

### Playlists
- Create/delete, add/remove, reorder, multi-select, select-all, bulk remove

### Browser
- https-only WebView, history, bookmarks, clear from Settings

### App shell
- Theme system / dark-light-system, Fraunces + Source Sans 3
- 4-tab + More via **NavHost + Kotlin Serialization routes** (`@Serializable data object`), save/restore state, tablet-first CI APK
- Settings About (version), GPL-3.0

### Architecture & quality bar
- DownloadCoordinator is the single applyQueue gate (DownloadMachine pure rules)
- Domain packages; pure Kotlin unit-tested on JVM (machine, UrlSafety, Library sort/filter, VaultCrypto, VideoSniffer, routes)
- GitHub Actions: unit tests + assembleDebug (sideload APK artifact) + optional release
- Room v3: `exportSchema=true`, additive `MIGRATION_1_2` / `MIGRATION_2_3`; **no** `fallbackToDestructiveMigration` (user library/playlists/tasks preserved across upgrades)
- Multi-range download progress uses suspend callbacks only (no `runBlocking` on IO workers)

## Still thin / next

- Drag-and-drop playlist reorder (list reorder exists; gesture DnD still thin)
- True progressive decrypt DataSource (play while decrypting — currently full open to memfd/temp then play)
- Optional Rust/JNI seal path
- Instrumentation / device smoke tests (playback, SAF, permissions, PiP)

## Security notes (verified 2026-12-16)

- Non-public download destinations rejected (UrlSafety)
- - KST2 only; KST1 rejected closed
- Opens: memfd (API 30+) or wiped vault-open (tracked + orphan wipe)
- allowBackup=false, usesCleartextTraffic=false, network_security_config
- Password CharArray wiped after derive/unlock/create
- Residual (accepted for v1):
  - Pre-API-30: temporary plaintext under filesDir/vault-open while unlocked (wiped on lock / process start)
  - No progressive decrypt → large vault items materialize fully before play
  - Debug builds remain inspectable via adb/run-as (by design)

## Ship checklist (v1.0.0)

1. [x] Push local main (`b66df7c` RELEASE_NOTES + prior UUID fix)
2. [x] GitHub Actions green (run #54 Success — unit tests + assembleDebug, APK artifact 37.4 MB)
3. [ ] Tablet smoke — ดู `docs/SMOKE_CHECKLIST.md`
4. [ ] Tag `v1.0.0` (triggers GitHub Release + APK assets)

## Known process notes

- Author workflow is tablet-first / web-AI / CI APK (see DEV_WORKFLOW.md)
- Prefer small patches; Screens / UI modules are high-risk for import breakage
- CI is the compile gate — do not stack large untested batches
