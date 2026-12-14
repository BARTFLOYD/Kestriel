<div align="center">

```
     ▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄
     █                                            █
     █   ██╗  ██╗███████╗███████╗████████╗        █
     █   ██║ ██╔╝██╔════╝██╔════╝╚══██╔══╝        █
     █   █████╔╝ █████╗  ███████╗   ██║           █
     █   ██╔═██╗ ██╔══╝  ╚════██║   ██║           █
     █   ██║  ██╗███████╗███████║   ██║           █
     █   ╚═╝  ╚═╝╚══════╝╚══════╝   ╚═╝           █
     █                                            █
     █      ██████╗ ██╗███████╗██╗                █
     █      ██╔══██╗██║██╔════╝██║                █
     █      ██████╔╝██║█████╗  ██║                █
     █      ██╔══██╗██║██╔══╝  ██║                █
     █      ██║  ██║██║███████╗███████╗           █
     █      ╚═╝  ╚═╝╚═╝╚══════╝╚══════╝           █
     █                                            █
     █         one seat  ·  one phone             █
     ▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀
```

### ✦ &nbsp; your library &nbsp;·&nbsp; your queue &nbsp;·&nbsp; your vault &nbsp; ✦

**Native Android** media player & downloader — offline-first, single-user, security-minded.

` v1.0.0 ` &nbsp;·&nbsp; ` GPL-3.0 ` &nbsp;·&nbsp; ` Kotlin ` &nbsp;·&nbsp; ` Compose ` &nbsp;·&nbsp; ` Media3 ` &nbsp;·&nbsp; ` AES-GCM `

---

> *Not a PWA. Not a cloud locker. Not “AI-powered.”*  
> *A sharp app that plays, fetches, and locks media on **your** phone.*

</div>

```
═╤══════════════════════════════════════════════════════════╤═
 │                     W H Y   I T   E X I S T S              │
═╧══════════════════════════════════════════════════════════╧═
```

Most “all-in-one” media apps are either bloated scrapers or thin skins over someone else’s CDN.  
Kestriel is built for **one person** who wants control without the circus.

| You want… | Kestriel does… |
|:----------|:---------------|
| 🎬 Play audio & video seriously | Media3 / ExoPlayer + background MediaSession |
| 📥 Pull files without drama | Queue · pause/resume · HTTP Range · concurrency 2 |
| 🔗 Optional self-hosted fetch | Cobalt instance URL + encrypted API key |
| 🔐 A real private shelf | Password vault · **KST2** AES-GCM seals |
| 🌐 Browse without leaving | In-app https WebView tabs |

```
          ╭──────────╮     ╭──────────╮     ╭──────────╮
          │ LIBRARY  │────▶│ DOWNLOAD │────▶│  VAULT   │
          │ play/scan│     │queue/rsm │     │ seal/lock│
          ╰────┬─────╯     ╰────┬─────╯     ╰────┬─────╯
               │                │                │
               │         ╭──────┴──────╮         │
               └────────▶│   BROWSER   │◀────────┘
                         │  tabs/https │
                         ╰─────────────╯
                              │
                         one device
                         one user
                              ◆
```

```
═╤══════════════════════════════════════════════════════════╤═
 │                   W H A T ' S   I N   v 1                │
═╧══════════════════════════════════════════════════════════╧═
```

```
  ┌─────────────────────────────────────────────────────────┐
  │  ◆  LIBRARY     import a file · scan a folder (SAF)     │
  │  ◆  PLAYER      seek · speed · vol · mute · repeat      │
  │                 shuffle · resume position               │
  │  ◆  DOWNLOADS   pause / resume / cancel                 │
  │                 → library  or  → vault                  │
  │  ◆  COBALT      self-hosted base (LAN ok)               │
  │                 confirm URL before enqueue              │
  │  ◆  VAULT       KST2 seals · PBKDF2 600k                │
  │                 wipe-on-lock opens                      │
  │  ◆  BROWSER     https navigations · direct / Cobalt     │
  │  ◆  CRAFT UI    Fraunces + Source Sans 3                │
  │                 dark / light / system                   │
  └─────────────────────────────────────────────────────────┘
```

<details>
<summary><b>◐ deferred (post-v1) — click to expand</b></summary>

<br/>

PiP · subtitle/audio track pickers · aspect ratio · MediaStore scan ·  
playlist reorder · vault streaming FD · WorkManager re-drive · richer Cobalt picker  

Full list → [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md)

</details>

```
═╤══════════════════════════════════════════════════════════╤═
 │              S E C U R I T Y   ·   N O T   S L O G A N S   │
═╧══════════════════════════════════════════════════════════╧═
```

```
  ╔════════════════ DOWNLOADS ════════════════╗
  ║  ✓  https only                            ║
  ║  ✓  public DNS resolve                    ║
  ║  ✓  redirect re-check each hop            ║
  ║  ✓  non-public peers rejected             ║
  ║  ·  Cobalt *base* may still be your LAN   ║
  ╚═══════════════════════════════════════════╝

  ╔══════════════════ VAULT ══════════════════╗
  ║  ✓  KST2 file-nonce                       ║
  ║  ✓  AAD-bound frames + trailer count      ║
  ║  ✓  no durable plaintext in cacheDir      ║
  ║  ✓  opens wiped on lock                   ║
  ╚═══════════════════════════════════════════╝

  ╔═════════════════ SECRETS ═════════════════╗
  ║  ✓  Cobalt key → EncryptedSharedPrefs     ║
  ╚═══════════════════════════════════════════╝
```

```
═╤══════════════════════════════════════════════════════════╤═
 │                         S T A C K                          │
═╧══════════════════════════════════════════════════════════╧═
```

| Layer | Choice |
|:------|:-------|
| **Language / UI** | Kotlin · Jetpack Compose · Material 3 |
| **Playback** | Media3 ExoPlayer · MediaSession |
| **Data** | Room · DataStore |
| **Network** | OkHttp (download + Cobalt) |
| **Crypto** | AES-GCM vault · AndroidX Security Crypto |
| **Work** | Foreground service · partials + user resume |

```
  post-v1 ──▶  Rust / JNI vault path
```

```
═╤══════════════════════════════════════════════════════════╤═
 │           T A B L E T - F I R S T   W O R K F L O W        │
═╧══════════════════════════════════════════════════════════╧═
```

Built and directed from **Android tablet + web AI** — no desktop IDE required.

1. Agent pushes to `main`
2. GitHub **Actions → Build APK** produces `Kestriel-debug.apk`
3. Download the artifact on the tablet → install → send feedback in chat

Details → [docs/DEV_WORKFLOW.md](docs/DEV_WORKFLOW.md)

```
═╤══════════════════════════════════════════════════════════╤═
 │                         B U I L D                          │
═╧══════════════════════════════════════════════════════════╧═
```

**Need:** Android SDK · JDK **17**

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

CI → [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml)

```
  RELEASE PATH
  ────────────
  ①  keystore secrets   KEYSTORE_PATH · PASSWORD · ALIAS
  ②  ./gradlew :app:assembleRelease
  ③  git tag  v1.0.0
```

```
═╤══════════════════════════════════════════════════════════╤═
 │                    D O C S  &  S H A P E                   │
═╧══════════════════════════════════════════════════════════╧═
```

| Doc | Role |
|:----|:-----|
| [docs/SPEC.md](docs/SPEC.md) | Product source of truth |
| [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md) | Shipped · deferred · security notes |

```
                    ┌─────────────────────┐
                    │   AppContainer      │  composition root
                    └──────────┬──────────┘
           ┌───────────────────┼───────────────────┐
           ▼                   ▼                   ▼
   ┌───────────────┐  ┌────────────────┐  ┌───────────────┐
   │ DownloadMachine│  │  Coordinator  │  │  VaultCrypto  │
   │  (pure logic) │  │  (I/O gate)    │  │  (KST2 frames)│
   └───────────────┘  └────────────────┘  └───────┬───────┘
                                                   ▼
                                          ┌───────────────┐
                                          │ VaultRepository│
                                          │ session·files │
                                          └───────────────┘
```

Screens stay thin. Pure logic is unit-tested on the JVM.

```
═╤══════════════════════════════════════════════════════════╤═
 │              L I C E N S E  ·  P O S T U R E               │
═╧══════════════════════════════════════════════════════════╧═
```

Kestriel is a **personal, single-user** project that is also **open source**.

| | |
|:--|:--|
| **Primary user** | The author |
| **License** | [GPL-3.0](LICENSE) |
| **Support** | None guaranteed — issues may be ignored |
| **Contributions** | Not expected; PRs are optional and may not be reviewed |

You may run, study, change, and share the software under the terms of the GNU General Public License v3.  
This does not mean the author owes anyone features, reviews, or support.

```
═╤══════════════════════════════════════════════════════════╤═
 │                         L E G A L                          │
═╧══════════════════════════════════════════════════════════╧═
```

Copyright (C) 2026 the Kestriel authors

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

See the [LICENSE](LICENSE) file for the full text.

---

<div align="center">

```
  ·  ·  ·  built for one  ·  open source  ·  ships as native  ·  ·  ·
```

**Kestriel** · GPL-3.0 · one seat · one phone

```
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
```

</div>
