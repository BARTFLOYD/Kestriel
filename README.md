```
    ╔═══════════════════════════════════════════════════════════╗
    ║                                                           ║
    ║     ██╗  ██╗███████╗███████╗████████╗██████╗ ██╗███████╗  ║
    ║     ██║ ██╔╝██╔════╝██╔════╝╚══██╔══╝██╔══██╗██║██╔════╝  ║
    ║     █████╔╝ █████╗  ███████╗   ██║   ██████╔╝██║█████╗    ║
    ║     ██╔═██╗ ██╔══╝  ╚════██║   ██║   ██╔══██╗██║██╔══╝    ║
    ║     ██║  ██╗███████╗███████║   ██║   ██║  ██║██║███████╗  ║
    ║     ╚═╝  ╚═╝╚══════╝╚══════╝   ╚═╝   ╚═╝  ╚═╝╚═╝╚══════╝  ║
    ║                                                           ║
    ║         media · download · vault · one device             ║
    ╚═══════════════════════════════════════════════════════════╝
```

# Kestriel

**Your library. Your queue. Your vault.**  
A single-user, premium **Android** media player and downloader — native, offline-first, and deliberate about security.

> Not a PWA. Not a cloud locker. Not “AI-powered.”  
> Just a sharp Compose app that plays, fetches, and locks media on *your* phone.

---

## Why it exists

Most “all-in-one” media apps are either bloated scrapers or thin skins over someone else’s CDN.  
Kestriel is built for **one person** who wants:

| You want…                         | Kestriel does…                                      |
|-----------------------------------|-----------------------------------------------------|
| Play audio & video seriously      | Media3 / ExoPlayer + background MediaSession        |
| Pull files without drama          | Queue, pause/resume, HTTP Range, concurrency limit  |
| Optional self-hosted fetch        | Cobalt instance URL + encrypted API key             |
| A real private shelf              | Password vault, **KST2** AES-GCM seals              |
| Browse without leaving the app    | In-app https WebView tabs                           |

```
   ┌──────────┐   ┌──────────┐   ┌──────────┐   ┌──────────┐
   │ LIBRARY  │   │ DOWNLOAD │   │  VAULT   │   │ BROWSER  │
   │  play ·  │──▶│  queue ·  │──▶│  seal ·  │   │  tabs ·  │
   │  scan    │   │  resume  │   │  lock    │   │  https   │
   └──────────┘   └──────────┘   └──────────┘   └──────────┘
         │               │              │
         └───────────────┴──────────────┘
                    one device
                    one user
```

---

## What’s in v1.0.0

```
  ◆  Library     import a file or scan a folder (SAF)
  ◆  Player      seek · speed · volume · mute · repeat · shuffle · resume
  ◆  Downloads   pause / resume / cancel · library or vault destination
  ◆  Cobalt      self-hosted base (LAN ok) · confirm URL before enqueue
  ◆  Vault       KST2 seals · PBKDF2 600k · wipe-on-lock opens
  ◆  Browser     https navigations · direct or Cobalt download
  ◆  Craft UI    Fraunces + Source Sans 3 · dark / light / system
```

Deferred (honest list): PiP, track pickers, MediaStore scan, playlist reorder, vault streaming FD — see [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md).

---

## Security, not slogans

```
  ┌─ downloads ─────────────────────────────────────────────┐
  │  https only · public DNS · redirect re-check · no LAN    │
  │  media sink (Cobalt base may still be your LAN box)      │
  └──────────────────────────────────────────────────────────┘
  ┌─ vault ─────────────────────────────────────────────────┐
  │  KST2 file-nonce + AAD-bound frames + trailer count      │
  │  no durable plaintext in cacheDir · opens wiped on lock  │
  └──────────────────────────────────────────────────────────┘
  ┌─ secrets ───────────────────────────────────────────────┐
  │  Cobalt API key → EncryptedSharedPreferences             │
  └──────────────────────────────────────────────────────────┘
```

---

## Stack

| Layer        | Choice                                      |
|--------------|---------------------------------------------|
| Language UI  | Kotlin · Jetpack Compose · Material 3       |
| Playback     | Media3 ExoPlayer · MediaSession             |
| Data         | Room · DataStore                            |
| Network      | OkHttp (download + Cobalt)                  |
| Crypto       | AES-GCM vault · AndroidX Security Crypto    |
| Work         | Foreground service · partials + user resume |

Rust/JNI vault path is **post-v1**.

---

## Build

**Need:** Android SDK · JDK 17

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

CI ships debug APKs from [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml).

**Release**

```text
  1.  keystore secrets → KEYSTORE_PATH / PASSWORD / ALIAS
  2.  ./gradlew :app:assembleRelease
  3.  tag  v1.0.0
```

---

## Docs & shape of the code

| Doc | Role |
|-----|------|
| [docs/SPEC.md](docs/SPEC.md) | Product source of truth |
| [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md) | Shipped · deferred · security notes |

```
  AppContainer          ← one composition root
  DownloadMachine       ← pure queue logic
  DownloadCoordinator   ← single I/O gate
  VaultCrypto           ← frames / KST2
  VaultRepository       ← session · files · Room
```

Screens stay thin. Pure logic is unit-tested on the JVM.

---

## License

All rights reserved by the author unless a license file says otherwise.

```
            ·  built for one  ·  ships as native  ·
```
