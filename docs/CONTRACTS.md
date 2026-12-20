# Kestriel contracts

> 2026-12-19: Cobalt fully removed. Extractor is on-device yt-dlp (youtubedl-android);
> media URLs still gated by `UrlSafety.checkMediaUrl`. Theme worlds use CMYK roles 60/30/10.

## Room

Database name: `kestriel.db` · exportSchema = true

| Table | Entity | PK |
|---|---|---|
| `media_items` | MediaEntity | `id` |
| `playlists` | PlaylistEntity | `id` |
| `playlist_entries` | PlaylistEntryEntity | `rowId` (auto) |
| `vault_items` | VaultEntity | `id` |
| `download_tasks` | TaskEntity | `id` |
| `download_connections` | ConnectionEntity | `(taskId, connectionIndex)` |

### Schema evolution

- **1 → 2:** `media_items.thumbnailPath`, `media_items.extras`; `download_tasks.etag`, `download_tasks.lastModified`
- **2 → 3:** `download_tasks.connectionCount` (default 1); table `download_connections`

## DataStore / prefs

Store name: `kestriel_settings`

| Key | Purpose |
|---|---|
| `theme` | `egg` / `lambo` / `obsidian` / `forest` / `custom` (legacy dark/light/system map to lambo/egg) |
| `color_60` / `color_30` / `color_10` | Custom CMYK `C,M,Y,K` or `#RRGGBB` when theme=custom |
| `destination` | download destination (`library` / `vault`) |
| `sort_key` / `sort_dir` | library sort |
| `filter` | library filter |
| `volume` / `muted` / `rate` / `repeat` / `shuffle` | player prefs |
| `browser_history` / `browser_bookmarks` | browser lists (newline-serialized) |

Legacy keys `cobalt_url` / `cobalt_key` are removed on next Settings patch write.

## Encrypted / sensitive storage

| Item | Location |
|---|---|
| Vault sealed files | app-private paths (`sealPath` in `vault_items`) |
| Vault open temps | memfd (API 30+) or tracked `filesDir/vault-open` (pre-30, wiped on lock/start) |

## Extractor

| Contract | Value |
|---|---|
| Interface | `com.kestriel.extract.Extractor` |
| Implementation | `YtDlpExtractor` (youtubedl-android 0.18.1 + FFmpeg) |
| Threading | suspend · IO dispatcher · lazy `ensureInit` |
| Cookies | optional per-call from WebView `CookieManager` |
| Returned media URL | must pass `UrlSafety.checkMediaUrl` |
| Engine update | user-triggered only (`updateEngine`) |

Browser-only: `VideoSniffer` via `shouldInterceptRequest` (mp4/m3u8/cdn hints); confirm before enqueue.

## Navigation routes

Bottom bar: Files (Library), Web (Browser), DL (Downloads), Vault  
More: Playlists, Settings  

`com.kestriel.ui.KestrielRoutes` — renaming breaks back-stack restore.

## Network / security

| Rule | Value |
|---|---|
| cleartext | forbidden |
| allowBackup | false |
| Media / extract / enqueue URL | https, no userinfo, global unicast (`UrlSafety.checkMediaUrl`) |
| WebView | https-only; no file/content access; `MIXED_CONTENT_NEVER_ALLOW` |
| Native libs | `extractNativeLibs=true`; abiFilters arm/x86 |

## Work / notifications

- Download: WorkManager resume + FGS `dataSync`
- Playback: MediaSession FGS `mediaPlayback`
- `POST_NOTIFICATIONS` runtime on 33+

## Change policy

1. Bump Room only with a new `Migration` + schema export.
2. Never reintroduce `fallbackToDestructiveMigration()` on release path.
3. DataStore key renames need one-shot migration.
4. applicationId change = new app on device.

## R8 / ProGuard

- Release minify is **on only when** `KEYSTORE_PATH` is set (CI signed release).
- Rules live in `app/proguard-rules.pro`.
- Must keep `com.yausername.**`, Apache Commons Compress zip, Jackson mapper for VideoInfo — otherwise yt-dlp extract works in debug and fails in release (upstream issue #284 pattern).
