<div align="center">

# ⚡ KOBRIX CODE

**Phone-First Autonomous AI Coding Agent, On-Device Linux Sandbox & Chrome-Style AI Browser for Android**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9335)-10B981?style=for-the-badge&logo=android&logoColor=white)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1%20%C2%B7%20Jetpack%20Compose-C81E3D?style=for-the-badge&logo=kotlin&logoColor=white)](app/build.gradle.kts)
[![Release](https://img.shields.io/badge/Release-v1.1.0%20R8%20Signed-191A1F?style=for-the-badge)](https://github.com/inyogeshwar/kobrix-code/releases)
[![License](https://img.shields.io/badge/License-MIT-3B82F6?style=for-the-badge)](#)

*Write, edit, debug, mod APKs, build 3D Godot games, browse the web with MV3 Chrome extensions, and run Ubuntu 24.04 toolchains — directly on your phone.*

</div>

---

## ✨ Highlights

- **Signature Editorial Mobile UI** — Warm blush-to-white (`Crimson Rose`), classic `Warm Terracotta` + dark espresso, and `Ocean Indigo` dynamic palettes, animated spring splash, collapsible timeline trace cards (`Thinking`, `Skill`, `Read files ✓`, live `Terminal command`, `Browser`), and an optional multi-state vector **Kobrix Chibi Mascot**.
- **AgentMT Core Engine Integration** — Powered by battle-tested core engines adapted from `AgentMT`:
  - **`SecretGuard`** — Auto-detects API keys/tokens pasted in chat, stores them AES-256 encrypted on-device behind `{{secret:name}}` placeholders, resolves them only inside local tool runs, and redacts secrets from all outputs/logs.
  - **`EditHistoryManager`** — Turn-level file checkpoint stack supporting instant `/undo`, `/redo`, and per-diff revert across multi-file edits.
  - **`PermissionEngine`** — Exact + wildcard glob matching with strict shell chaining/redirect/subshell inspection (`;`, `&&`, `||`, `|`, `>`, `$(...)`).
  - **`DoneVoice`** — Hands-free Android TTS voice alert when long autonomous coding runs complete.
  - **Smart Provider Fallback** — Unlimited BYOK keys across **212+ providers & 5,824+ models**, custom endpoints, live `/models` discovery, and automatic fallback switching on 429/quota limits.
- **Google Chrome Material You AI Browser** — Multi-tab `[N]` grid switcher, **Incognito** mode, New Tab Speed Dial, History, Bookmarks, real WebView **Downloads**, Find in Page, AES-256 **Password Vault (`{{saved_password}}`)**, and real **Chrome Web Store `.crx` / `.zip` / `.user.js` Extensions + MV3 `declarative_net_request` Ad-Shield**.
- **On-Device Linux & RE Toolchains** — Native Termux ARM64 **PRoot Ubuntu** sandbox with `/proc` compatibility shims, optional **`ApkBuildKit`** (OpenJDK 17, Gradle 8.9, SDK 35, ARM64 `aapt2`), **`Craft Anything`**, **`REA`**, plus optional **OpenCode `:4096`** and **SSH VPS** bridges.
- **Offline Skills & ZIP Backups** — 7 bundled `SKILL.md` skills (`code-review`, `systematic-debugging`, `port-from-project`, `skill-creator`, `spike`, `godot-game`, `apk-mod`), model-aware prompt profiles, and 1-tap portable ZIP export/restore for all chats & workspaces.

---

## 🏗️ Architecture

```text
kobrix-code/
├── app/src/main/assets/
│   ├── providers.json                 # 212+ providers, 5,824+ models catalog
│   ├── prompts/                       # Model-aware system prompt profiles
│   ├── skills/                        # 7 built-in offline SKILL.md workflows
│   └── toolchains/                    # On-device Craft Anything & REA installers
├── app/src/main/jniLibs/arm64-v8a/    # Termux PRoot + talloc ARM64 native binaries
└── app/src/main/java/com/kobrix/code/
    ├── core/
    │   ├── model/                     # Chat, Tool, Provider, Browser & Session models
    │   ├── network/                   # OpenAI & Anthropic SSE streaming clients
    │   └── storage/                   # AES-256 EncryptedSharedPreferences vault & catalog
    ├── engine/
    │   ├── core/                      # SecretGuard, EditHistory, PermissionEngine, DoneVoice, PromptBudget, ApkBuildKit
    │   ├── browser/                   # Chrome multi-tab WebView engine, NetRequestBlocker (MV3), ChromeExtInstaller
    │   ├── opencode/                  # OpenCode :4096 HTTP/SSE client & workspace loader
    │   ├── sandbox/                   # Ubuntu PRoot manager & Android /proc shims
    │   ├── ssh/                       # Remote VPS / PC SSH client
    │   ├── backup/                    # Portable ZIP chats & projects backup manager
    │   └── service/                   # Foreground agent & toolchain runner services
    └── ui/
        ├── theme/                     # Crimson Rose, Warm Terracotta & Ocean Indigo palettes
        ├── components/                # Brand emblem, Splash animation, Chibi Mascot, Markdown
        └── screens/                   # ChatsHome, Chat, Chrome Browser, SelectModel, Settings, Providers, Files, Shell
```

---

## 🛠️ Build Release APK

```bash
./gradlew assembleRelease
```

The signed, R8-optimized APK is generated at:
`app/build/outputs/apk/release/app-release.apk`

---

## 🙏 Credits

- **Kobrix Code** integrates core security, checkpointing, permission, APK build-kit, and Chrome extension runtime components from **[AgentMT](https://github.com/inyogeshwar/AgentMT)**.
- Built with Kotlin, Jetpack Compose Material 3, OkHttp, JSch, Apache Commons Compress, and Termux PRoot.
