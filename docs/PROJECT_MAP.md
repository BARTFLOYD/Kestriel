# Project map

_Generated 2026-12-18 22:12 UTC by analyze_project.py from files only (no build was run). Treat every statement as a lead to verify, not a fact about runtime behaviour._

## 1. Identity and toolchain
- root project name: `Kestriel`, build DSL: kotlin-dsl, Gradle wrapper: 8.11.1, version catalog: no
- UI toolkit: **Compose**; Kotlin files: 65, Java files: 0; LOC (non-blank): {'kotlin:main': 5781, 'kotlin:test': 370}
- git: branch `main`, 38 commits, working tree DIRTY (uncommitted changes)
  - 2242230 2026-12-18 feat: usable media library + multi-conn downloads
  - 225df7b 2026-12-16 docs: ship checklist update + tablet smoke guide
  - b66df7c 2026-12-16 docs: finalize RELEASE_NOTES for v1.0.0 ship checklist
  - 0c941dd 2026-12-15 fix(ci): import java.util.UUID in LibraryScreen
  - ac37904 2026-12-15 polish(ui): reduce control density on library, browser, player

## 2. Modules
| module | kind | namespace / applicationId | min / target / compile | version | compose | minify | notes |
|---|---|---|---|---|---|---|---|
| :app | app | com.kestriel / com.kestriel | 26 / 35 / 35 | 1.0.0 (1) | yes | no | ksp, signingConfigs |

## 3. Manifest surface
- application attrs: {'name': '.KestrielApp', 'allowBackup': 'false', 'networkSecurityConfig': '@xml/network_security_config', 'theme': '@style/Theme.Kestriel', 'usesCleartextTraffic': 'false'}
- permissions (9): FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, FOREGROUND_SERVICE_MEDIA_PLAYBACK, INTERNET, POST_NOTIFICATIONS, READ_EXTERNAL_STORAGE, READ_MEDIA_AUDIO, READ_MEDIA_VIDEO, WAKE_LOCK
  - activity `com.kestriel.ui.MainActivity` exported=true  **LAUNCHER**
  - service `com.kestriel.player.PlaybackService` exported=false
  - service `com.kestriel.download.DownloadForegroundService` exported=false

## 4. Architecture signals (counts across main sources)
| signal | occurrences | files |
|---|---|---|
| coroutines | 85 | 20 |
| camera_media | 28 | 4 |
| flow | 23 | 11 |
| compose | 14 | 12 |
| room | 12 | 12 |
| notifications | 9 | 3 |
| okhttp | 9 | 4 |
| webview | 9 | 1 |
| workmanager | 7 | 1 |
| foreground_service | 4 | 2 |
| navigation_compose | 3 | 1 |
| navigation_xml | 2 | 1 |
| datastore | 2 | 1 |
| activity | 1 | 1 |

Top packages (files): `com.kestriel.data.db` (12), `com.kestriel.download` (7), `com.kestriel.ui.screens` (7), `com.kestriel.library` (4), `com.kestriel.ui.theme` (4), `com.kestriel.player` (3), `com.kestriel.ui` (3), `com.kestriel.ui.components` (3), `com.kestriel.vault` (2), `com.kestriel.data.settings` (2), `com.kestriel` (1), `com.kestriel.extract` (3)

Largest main files (hot spots; read these early): `app/src/main/java/com/kestriel/ui/screens/BrowserScreen.kt` (504), `app/src/main/java/com/kestriel/download/DownloadEngine.kt` (438), `app/src/main/java/com/kestriel/ui/screens/LibraryScreen.kt` (384), `app/src/main/java/com/kestriel/vault/VaultCrypto.kt` (306), `app/src/main/java/com/kestriel/player/PlayerController.kt` (278), `app/src/main/java/com/kestriel/download/DownloadCoordinator.kt` (256), `app/src/main/java/com/kestriel/ui/components/PlayerChrome.kt` (228), `app/src/main/java/com/kestriel/ui/KestrielAppShell.kt` (227)

## 5. Tests, CI, hygiene
- unit tests: 32, instrumented tests: 0; CI: ['.github/workflows/build-apk.yml']; lint baseline: False; Room schemas dir: none
- TODO/FIXME/HACK markers: 0; TODO()/NotImplementedError stubs: 0

## 6. Persistent contracts (already on user devices - do not change without a migration plan)
| kind | value | defined at |
|---|---|---|
| app_link | `https://` | app/src/main/AndroidManifest.xml |
| component_activity | `.ui.MainActivity` | app/src/main/AndroidManifest.xml |
| component_service | `.download.DownloadForegroundService` | app/src/main/AndroidManifest.xml |
| component_service | `.player.PlaybackService` | app/src/main/AndroidManifest.xml |
| prefs_key | `browser_bookmarks` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:31 |
| prefs_key | `browser_history` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:30 |
| prefs_key | `destination` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:21 |
| prefs_key | `filter` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:24 |
| prefs_key | `muted` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:26 |
| prefs_key | `rate` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:27 |
| prefs_key | `repeat` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:28 |
| prefs_key | `shuffle` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:29 |
| prefs_key | `sort_dir` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:23 |
| prefs_key | `sort_key` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:22 |
| prefs_key | `theme` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:19 |
| prefs_key | `volume` | app/src/main/java/com/kestriel/data/settings/SettingsRepository.kt:25 |
| room_db_version | `3` | app/src/main/java/com/kestriel/data/db/KestrielDatabase.kt:10 |
| room_table | `download_connections` | app/src/main/java/com/kestriel/data/db/ConnectionEntity.kt:9 |
| room_table | `download_tasks` | app/src/main/java/com/kestriel/data/db/TaskEntity.kt:6 |
| room_table | `media_items` | app/src/main/java/com/kestriel/data/db/MediaEntity.kt:6 |
| room_table | `playlist_entries` | app/src/main/java/com/kestriel/data/db/PlaylistEntryEntity.kt:6 |
| room_table | `playlists` | app/src/main/java/com/kestriel/data/db/PlaylistEntity.kt:6 |
| room_table | `vault_items` | app/src/main/java/com/kestriel/data/db/VaultEntity.kt:6 |
| permissions | FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, FOREGROUND_SERVICE_MEDIA_PLAYBACK, INTERNET, POST_NOTIFICATIONS, READ_EXTERNAL_STORAGE, READ_MEDIA_AUDIO, READ_MEDIA_VIDEO, WAKE_LOCK | manifest |

## 7. Baseline static check (Level 0)
- errors: 0, warnings: 0
  - INFO WRAP-003 x1

## 8. Risk register (from files only)
- **HIGH** Room in use but no exported schemas found: migrations cannot be verified
- **MED** no gradlew: build depends on whatever Gradle is installed
- **LOW** release minify is off (smaller risk of R8 breakage, larger APK)

## 9. Blind spots (things this tool could not determine)
- runtime behaviour, threading bugs, memory leaks, UI correctness
- whether the project builds today (only a CI run answers this)
- dependency versions behind dynamic/computed declarations
- server-side contracts (API schemas) the app depends on

## 10. Suggested reading order
1. AndroidManifest.xml -> 2. app/build.gradle(.kts) + gradle/libs.versions.toml -> 3. Application class -> 4. DI/container -> 5. navigation root -> 6. data layer (DB/network) -> 7. the largest files above -> 8. tests (they document intended behaviour).
