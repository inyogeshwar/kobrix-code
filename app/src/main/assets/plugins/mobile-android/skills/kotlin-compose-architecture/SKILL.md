---
name: kotlin-compose-architecture
description: Idiomatic Kotlin coroutines, StateFlow MVVM, Jetpack Compose Material 3, and Android lifecycle safety. Use when building or debugging Android apps.
---

# Kotlin & Jetpack Compose Architecture

1. Keep UI state immutable in `StateFlow` exposed from `ViewModel`; perform network/disk I/O on `Dispatchers.IO`.
2. Always provide stable `key` lambdas in `LazyColumn` / `LazyRow` `items(...)`.
3. Never block the main thread or store `Context` references longer than component lifecycle.
4. Verify with `./gradlew compileDebugKotlin` or `./gradlew assembleDebug` via `run_shell`.
