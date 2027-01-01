# Kobrix Code — Agent Engineering Guide (`AGENTS.md`)

This guide helps any AI coding agent (Antigravity, Claude Code, Codex, OpenCode, Cursor, Gemini CLI) work safely and ship reliable updates on any machine.

## Repository Map (Ecosystem)
- **Main Android App:** `inyogeshwar/kobrix-code` (`com.kobrix.code`, Kotlin + Jetpack Compose + Material 3, R8 release builds)
- **Language Packs (13 + RTL):** `inyogeshwar/kobrix-languages` (`index.json` + `languages/<code>/<code>.json`)
- **Plugin Registry (5 plugins):** `inyogeshwar/kobrix-plugins` (`plugins.json` + `plugins/<id>/plugin.json` & `SKILL.md`)
- **Analytics Hub (Cloudflare Worker + D1):** `inyogeshwar/kobrix-analytics` (`https://kobrix-analytics.yogeshwar853202.workers.dev`)
- **PC Browser Bridge (MV3 Chrome Extension + Node Server):** `inyogeshwar/kobrix-browser-extension` (`bridge/server.mjs`)

## Key Source Files
- `app/build.gradle.kts` — `versionCode` & `versionName` (current: `v1.8.1`, `versionCode = 37`)
- `app/src/main/java/com/kobrix/code/engine/AgentHarness.kt` — Autonomous loop, tools (`web_search`, `web_fetch`, `browser_read`, `generate_image`, `get_current_time`, `todo_read`, `update_steps`, `invoke_subagent`), adaptive streaming throttle (`140ms` / `220ms` > 4k chars), live clock injection
- `app/src/main/java/com/kobrix/code/engine/core/KobrixPromptProfiles.kt` — Compiled system prompts (kept in bytecode, not plaintext assets)
- `app/src/main/java/com/kobrix/code/engine/core/KobrixWebEngine.kt` — Multi-engine search (BYOK Tavily/Exa/Firecrawl/Brave + free DDG/Bing/Wikipedia fallback) + SSRF-hardened `safeFetch`
- `app/src/main/java/com/kobrix/code/engine/core/KobrixImageEngine.kt` — OpenAI-compatible `POST /v1/images/generations` saving PNGs to `<workspace>/generated/`
- `app/src/main/java/com/kobrix/code/engine/core/KobrixI18n.kt` — Runtime language loader (`trState(...)` reactive Compose helper + RTL detection)
- `app/src/main/java/com/kobrix/code/engine/core/KobrixAnalytics.kt` — Anonymous daily heartbeat + `trackEvent(...)` (`app_open`, `chat_sent`, `mcp_call`, `image_gen`, `web_search`, `skill_installed`)
- `app/src/main/java/com/kobrix/code/engine/sandbox/PRootSandboxManager.kt` — Ubuntu PRoot setup (refreshes `/etc/resolv.conf` from active `ConnectivityManager` DNS, fixes `nsswitch.conf`, sets `Acquire::ForceIPv4 "true"`)
- `app/src/main/java/com/kobrix/code/core/storage/ProviderCatalogRepository.kt` — `EncryptedSharedPreferences` vault for provider keys, search keys, image API, language, analytics
- `app/src/main/java/com/kobrix/code/ui/components/MarkdownRenderer.kt` — Recursive inline Markdown parser (`**[label](url)**` clickable bold links)
- `app/src/main/java/com/kobrix/code/ui/theme/KobrixTheme.kt` — Light/Dark theme + `LocalRippleConfiguration provides null` + `isAppearanceLightStatusBars = !darkTheme`
- `app/src/main/java/com/kobrix/code/ui/screens/SettingsScreen.kt` — Scrollable modal sheets (`verticalScroll` + `imePadding` + `navigationBarsPadding`), `FlowRow` chips, MCP Edit + live `Test`, Language Packs, Image Gen toggle
- `app/src/main/java/com/kobrix/code/ui/screens/ChatScreen.kt` — Live Todo checklist with progress bar, queued messages (`Edit` / `Send Now` / `Delete`), DeepSeek-style attachment cards (NO quick prompt chips under attachments)

## Non-Negotiable Rules
1. **Branding:** 100% **Kobrix Code** — zero third-party competitor names and no Play Store-risky wording (`modding`, `apkmod`).
2. **Git Privacy:** Use your GitHub noreply email when committing (never commit personal emails).
3. **Never Commit Secrets:** Never commit API keys, `ADMIN_TOKEN`, `.wrangler/`, or personal screenshots.
4. **Sequential Gradle Builds:** Always run `testDebugUnitTest` and `assembleRelease` in **separate** sequential calls to avoid Gradle memory contention:
   ```powershell
   .\gradlew.bat testDebugUnitTest --no-daemon
   .\gradlew.bat assembleRelease --no-daemon
   ```
5. **UI Guardrails:**
   - Every `ModalBottomSheet` form MUST use `verticalScroll(rememberScrollState())` + `imePadding()` + `navigationBarsPadding()`.
   - Use `FlowRow` for chip groups so chips never clip off-screen.
   - Keep `LocalRippleConfiguration provides null` (no grey tap shadow).
   - Keep status bar icons matched to theme (`isAppearanceLightStatusBars = !darkTheme`).

## Release Workflow
1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run `.\gradlew.bat testDebugUnitTest --no-daemon`.
3. Run `.\gradlew.bat assembleRelease --no-daemon`.
4. Update version strings in `README.md`, `docs/index.html`, and `docs/docs.html`.
5. Commit & push to `main`.
6. Copy `app/build/outputs/apk/release/app-release.apk` to `KobrixCode-v<X.Y.Z>-universal.apk`, run:
   ```powershell
   gh release create v<X.Y.Z> KobrixCode-v<X.Y.Z>-universal.apk --title "Kobrix Code v<X.Y.Z>" --notes "..." --latest
   ```
   and delete the temporary copied APK.
