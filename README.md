<div align="center">

# ⚡ KOBRIX CODE

**Phone-First Autonomous AI Coding Agent, On-Device Linux Sandbox & Chrome-Style AI Browser for Android**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9335)-10B981?style=for-the-badge&logo=android&logoColor=white)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1%20%C2%B7%20Jetpack%20Compose-C81E3D?style=for-the-badge&logo=kotlin&logoColor=white)](app/build.gradle.kts)
[![Release](https://img.shields.io/badge/Release-v1.5.0%20R8%20Signed-191A1F?style=for-the-badge)](https://github.com/inyogeshwar/kobrix-code/releases/tag/v1.5.0)
[![Bootstrap](https://img.shields.io/badge/Bootstrap-158%20MB%20Slim%20ARM64-3B82F6?style=for-the-badge)](https://github.com/inyogeshwar/kobrix-code/releases/tag/bootstrap-v1)
[![License](https://img.shields.io/badge/License-MIT-3B82F6?style=for-the-badge)](#)

*Write, edit, debug, build apps, run autonomous coding workflows, browse the web with extensions, and execute portable Linux toolchains — directly on your phone.*

</div>

---

## ✨ Highlights (v1.5.0)

- **Autonomous Kotlin Runtime Ecosystem** — Clean, extensible, model-agnostic architecture:
  - **`ToolRegistry`** — Centralized catalog with 14 tool categories, alias resolution, strict JSON Schema argument validation, permission levels, dependency checks, and availability filtering (never exposes unavailable tools).
  - **`ErrorRecovery`** — 13 structured error categories, exponential backoff retry policy, and consecutive-failure loop breakers.
  - **`AgentObservability`** — Secret-redacted execution ring buffer (`sk-`, `ghp_`, `gho_`, `AIza`, `Bearer`) with live call/duration/token snapshots.
  - **`SecretGuard`** — Auto-detects API keys/tokens pasted in chat, stores them AES-256 encrypted behind `{{secret:name}}` placeholders, and redacts them from logs/outputs.
  - **`EditHistoryManager`** — Turn-level checkpoint stack for instant `/undo`, `/redo`, and per-diff revert across multi-file edits.
  - **`PermissionEngine`** — Exact + wildcard glob matching with strict shell chaining/redirect/subshell inspection (`;`, `&&`, `||`, `|`, `>`, `$(...)`).
  - **`DoneVoice`** — Hands-free Android TTS voice alert when long autonomous coding runs complete.
- **Native Session & Bridge Engine** — In-process Kotlin session/message/event bus with JSONC config parsing, tool routing onto local workspace/bootstrap/PRoot layers, and optional `:4096` remote HTTP/SSE Bridge support.
- **Kobrix Bootstrap Slim (`bootstrap-v1`, 158 MB)** — Fast, privacy-clean ARM64 runtime archive (`bash`, `zsh`, `node`, `pnpm`, `python3.14`, `git`, `curl`, `apt`, `dpkg`, `tree-sitter`, minimal ARM64 `glibc` overlay) with:
  - 1-tap Settings download, `>= 10 MB` check, and **SHA-256 integrity verification**
  - Automatic sandbox prefix relocation & symlink/permission restoration
  - Dynamic latest-release fetching (`fetchLatestReleaseAssetUrl`) with zero hardcoded stale version pins
  - Secret-safe ZIP export packaging
- **Material You AI Browser** — Multi-tab `[N]` switcher, Incognito mode, Speed Dial, History, Bookmarks, Downloads, Find in Page, AES-256 Password Vault, and extension + MV3 request-blocking support.
- **On-Device Linux & Toolchains** — Native ARM64 **PRoot Ubuntu 24.04** sandbox with `/proc` compatibility shims, automatic `libuproot.so` fallback, optional **APK BuildKit** (OpenJDK 17, Gradle 8.9, SDK 35, ARM64 `aapt2`), and **SSH VPS** bridges.
- **335+ Providers & 12,000+ Models** — Unlimited BYOK keys, custom endpoints, live `/models` discovery, and automatic fallback switching on 429/quota limits.
- **Offline Skills, Plugins & ZIP Backups** — Built-in `SKILL.md` workflows, plugin packs (`coding-engine`, `godot`, `mcp-connectors-pack`, `mobile-android`, `web-fullstack`), and 1-tap portable ZIP export/restore.

---

## 🏗️ Architecture

```text
kobrix-code/
├── app/src/main/assets/
│   ├── providers.json                 # Providers & models catalog
│   ├── prompts/                       # Lean system prompt profiles
│   ├── skills/                        # Built-in offline SKILL.md workflows
│   ├── plugins/                       # Bundled agent, rule, skill & MCP plugins
│   └── toolchains/                    # On-device toolchain installers
├── app/src/main/jniLibs/arm64-v8a/    # ARM64 PRoot, uProot & talloc native binaries
├── app/src/main/java/com/kobrix/code/
│   ├── core/
│   │   ├── model/                     # Chat, Tool, Provider, Browser & Session models
│   │   ├── network/                   # OpenAI & Anthropic SSE streaming clients
│   │   └── storage/                   # AES-256 EncryptedSharedPreferences vault & catalog
│   ├── engine/
│   │   ├── runtime/                   # ToolRegistry, ErrorRecovery, AgentObservability
│   │   ├── opencode/                  # In-process session engine, JSONC config parser & models
│   │   ├── core/                      # SecretGuard, EditHistory, PermissionEngine, PatchApplier, MemoryEngine, PromptBudget, DoneVoice, ApkBuildKit
│   │   ├── browser/                   # Multi-tab WebView engine, NetRequestBlocker, ChromeExtInstaller
│   │   ├── workspace/                 # Workspace loader, plugins, rules, agents & Bridge :4096 client
│   │   ├── sandbox/                   # BootstrapManager (158 MB slim ARM64) & PRootSandboxManager
│   │   ├── ssh/                       # Remote VPS / PC SSH client
│   │   ├── backup/                    # Portable ZIP chats & projects backup manager
│   │   └── service/                   # Foreground agent & toolchain runner services
│   └── ui/
│       ├── theme/                     # Dynamic Light/Dark & accent palettes
│       ├── components/                # Brand emblem, splash, mascot, Markdown & syntax highlighting
│       └── screens/                   # ChatsHome, Chat, Preview/Browser, SelectModel, Settings, Providers, Files, Shell
└── app/src/test/                      # JUnit unit tests (ToolRegistry, ErrorRecovery, Observability, Config, Permissions)
```

---

## 🛠️ Build & Test

```bash
# Run automated unit tests
./gradlew testDebugUnitTest --no-daemon

# Build signed, R8-optimized release APK
./gradlew assembleRelease --no-daemon
```

Signed APK output: `app/build/outputs/apk/release/app-release.apk`

---

## 📦 Releases

- **App (`v1.5.0`):** [Kobrix Code v1.5.0](https://github.com/inyogeshwar/kobrix-code/releases/tag/v1.5.0)
- **Bootstrap (`bootstrap-v1`):** [Kobrix Bootstrap Slim ARM64 v1 (157.98 MB)](https://github.com/inyogeshwar/kobrix-code/releases/tag/bootstrap-v1)

---

## 🙏 Credits

Built with Kotlin, Jetpack Compose Material 3, OkHttp, Kotlinx Serialization, JSch, Apache Commons Compress, and ARM64 PRoot.
