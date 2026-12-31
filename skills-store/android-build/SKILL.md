---
name: android-build
description: Build, inspect, profile, sign, and verify Android Kotlin/Compose apps and Gradle builds.
---

# Android Kotlin & Compose Workflow

1. Read `settings.gradle.kts`, `app/build.gradle.kts`, and `AndroidManifest.xml` first.
2. Keep UI reactive with `StateFlow`, `remember`, and clean Compose state hoisting.
3. Respect Android 11+ scoped storage, foreground service types, and Play Store policy compliance.
4. Verify with `./gradlew testDebugUnitTest --no-daemon` and `./gradlew assembleRelease --no-daemon`.
