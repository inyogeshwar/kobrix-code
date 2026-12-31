---
name: kobrix-release
description: Build, verify, bump version, sync docs, and publish a signed Universal R8 APK release of Kobrix Code.
---

# Kobrix Code Release Procedure
1. Read `AGENTS.md` at the repo root before making edits.
2. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`.
3. Run unit tests FIRST: `.\gradlew.bat testDebugUnitTest --no-daemon`.
4. Run release build SECOND (never combined): `.\gradlew.bat assembleRelease --no-daemon`.
5. Sync version references in `README.md`, `docs/index.html`, and `docs/docs.html`.
6. Commit using your GitHub noreply email and push to `origin main`.
7. Publish `app/build/outputs/apk/release/app-release.apk` as `KobrixCode-v<version>-universal.apk` via `gh release create --latest`, then remove the temporary APK copy.
