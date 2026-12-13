# Kestriel

Single-user premium all-in-one **media player & downloader** for Android.

Native app only — not a PWA. Web prototypes from earlier work are abandoned.

## Features (v1.0.0)

| Area | What ships |
|------|------------|
| **Library** | Import file or scan a SAF folder; playlists; favorites; sort/filter |
| **Player** | Media3 / ExoPlayer — play/pause, seek, speed, volume, mute, repeat, shuffle, resume position; background audio via MediaSession |
| **Downloads** | Queue with concurrency limit (2), pause/resume/cancel, HTTP Range resume, destination library or vault |
| **Cobalt** | Self-hosted instance URL + optional API key; confirm media URL before enqueue |
| **Vault** | Password-gated AES-GCM seals (KST2), app-private storage |
| **Browser** | In-app WebView tabs (https navigations) |
| **Settings** | Theme, default download destination, Cobalt, playback defaults |

Deferred items (PiP, track pickers, MediaStore scan, etc.) are listed in [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md).

## Stack

- Kotlin + Jetpack Compose
- Media3 / ExoPlayer + MediaSession
- Room + DataStore
- Foreground service for downloads (partial files + user resume)
- AndroidX Security Crypto (AES-GCM vault, EncryptedSharedPreferences for Cobalt key)
- OkHttp (HTTP download + Cobalt)
- Optional Rust/JNI for vault seal — **post-v1**

## Security highlights

- Download / Cobalt media URLs: **https only**, reject non-public resolved addresses, re-check redirects
- Cobalt **base** URL may be LAN; returned media URLs still use the public check
- Vault seals: **KST2** (file nonce + AAD-bound frames + trailer); KST1 rejected
- Cobalt API key in **EncryptedSharedPreferences** (not plaintext DataStore)
- Vault opens under app-private storage; wiped on lock

## Build

**Requirements:** Android SDK, JDK 17.

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

CI: [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) builds debug APK artifacts on push to `main`.

**Release**

1. Configure keystore secrets (`KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`)
2. `./gradlew :app:assembleRelease`
3. Tag `v1.0.0`

## Docs

| Doc | Purpose |
|-----|---------|
| [docs/SPEC.md](docs/SPEC.md) | Product requirements (source of truth) |
| [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md) | v1.0.0 shipped / deferred / security notes |

## Architecture (short)

- One composition root: `DefaultAppContainer`
- Downloads: pure `DownloadMachine` + single `DownloadCoordinator` I/O owner
- Vault: `VaultCrypto` (frames) vs `VaultRepository` (session + files + Room)
- Screens stay thin; pure logic unit-tested on the JVM

## License

See repository license file if present; otherwise all rights reserved by the author.
