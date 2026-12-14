# Development workflow — tablet-first / web-AI

## Who this is for

Primary developer works from **Android tablet(s)** and directs work through a **web AI agent** (this chat).  
There is **no assumption** of a desktop, Android Studio, or local SDK.

## What “done” means here

1. Agent edits the repo in the cloud workspace.
2. Changes land on `main` (GitHub).
3. **GitHub Actions** builds an installable **APK**.
4. Developer downloads the APK on the tablet and sideloads.

Local `./gradlew` on a PC is **optional**, never required.

## Loop

```
you (tablet browser)  →  web AI agent  →  code + commit/push
                              ↓
                     GitHub Actions (CI)
                              ↓
                     Artifact / Release APK
                              ↓
                     install on tablet → feedback → next order
```

## How to install a build (tablet)

1. Open the repo on GitHub → **Actions**.
2. Open the latest green **Build APK** run.
3. Download the artifact (debug preferred for day-to-day).
4. Install (allow unknown apps for the browser/files app).
5. Report what broke or what to do next in chat.

## What the agent must prefer

| Prefer | Avoid as a blocker |
|--------|--------------------|
| CI-built APK | “Run Android Studio locally” |
| Unit tests in CI | Device farm as a gate for every change |
| In-repo docs + README | Tools only available on desktop OS |
| SAF / tablet-friendly UX | Mouse-only desktop assumptions |
| Features testable on one tablet | Multi-device lab requirements |

## Signing

- **Debug APK** from CI: everyday sideload, no secrets.
- **Release APK**: only when GitHub Actions secrets for the keystore are set (`KEYSTORE_*`). Otherwise CI still ships a release-signed-with-debug (or debug artifact) so the tablet is never blocked.

## Commands the agent may ask of you

Only tablet-reachable actions, for example:

- Open a GitHub URL and download an artifact
- Install an APK and describe behavior
- Paste a log snippet from a crash dialog
- Approve a direction in chat

Never: install JDK, Android Studio, or a desktop emulator as a hard requirement.
