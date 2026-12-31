<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/banner-dark.svg">
    <img alt="Kobrix Code — Autonomous AI Coding Agent for Android" src="docs/banner-light.svg" width="100%">
  </picture>

  <h3>An autonomous AI coding agent, multi-tab code editor, inline media player, and mobile dev studio — right on your phone.</h3>

  <p>
    <a href="https://github.com/inyogeshwar/kobrix-code/releases/latest">
      <img alt="Download Latest APK" src="https://img.shields.io/badge/Download_APK-v1.5.3-C81E3D?style=for-the-badge&logo=android&logoColor=white">
    </a>
    <a href="https://github.com/inyogeshwar/kobrix-code/releases/tag/bootstrap-v1">
      <img alt="Kobrix Bootstrap Slim" src="https://img.shields.io/badge/Bootstrap_Slim-158_MB-10B981?style=for-the-badge&logo=linux&logoColor=white">
    </a>
  </p>

  <p>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
    <img alt="Kotlin & Compose" src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white">
    <img alt="R8 Hardened" src="https://img.shields.io/badge/Build-R8_Hardened-18181B?style=flat-square">
    <a href="https://github.com/inyogeshwar/kobrix-code/releases">
      <img alt="GitHub Releases" src="https://img.shields.io/github/v/release/inyogeshwar/kobrix-code?style=flat-square&color=C81E3D">
    </a>
    <a href="DESIGN.md">
      <img alt="DESIGN.md" src="https://img.shields.io/badge/Spec-DESIGN.md-FB4D6D?style=flat-square">
    </a>
  </p>

  <p>
    <a href="#features">Features</a> ·
    <a href="#universal-plugins-skills--mcp">Universal Plugins &amp; MCP</a> ·
    <a href="#skill-store">Skill Store</a> ·
    <a href="#build-from-source">Build</a> ·
    <a href="DESIGN.md">DESIGN.md</a>
  </p>
</div>

---

## Why Kobrix Code?

Most mobile coding tools are either basic text editors or thin chat wrappers. **Kobrix Code** brings a complete autonomous agent runtime, real phone folder binding, multi-tab editing, inline image/video playback, and optional Linux/SSH execution into a fast **~2.8 MB** Android APK.

- **Bring Your Own Keys (BYOK):** Zero pre-added clutter. Search the provider catalog or add any custom OpenAI/Anthropic-compatible endpoint, then fetch live models with real context windows.
- **Work in Your Real Folders:** Pick any project folder on your phone (`/storage/emulated/0/...`) — every read, edit, terminal command, and diff checkpoint stays scoped to that folder.
- **Slim & Hardened:** No heavy plaintext prompt playbooks or bundled skill packs inside the APK. Prompts are compiled into Kotlin bytecode and R8-obfuscated; skills load dynamically from the remote Skill Store or GitHub.

---

## Features

| Area | Highlights |
| :--- | :--- |
| **Autonomous Agent Loop** | Parallel tool calls, surgical patch/edit checkpoints with 1-tap revert, live focus/steps strip, subagent orchestration, and permission controls |
| **Multi-Tab Code Editor** | Open-file tabs bar, quick filter search, line-numbered Edit/Preview toggle, syntax highlighting, Save with undo checkpoints, and Delete |
| **Full Markdown Support** | Crisp rendered preview ↔ raw edit for `AGENTS.md`, `DESIGN.md`, `SKILL.md`, `MEMORY.md`, `README.md`, and `.mdx`/`.mdc` files |
| **Inline Chat Media** | Preview generated `.png`/`.jpg`/`.webp` fullscreen and play `.mp4`/`.webm` motion graphics directly inside chat |
| **Focused Composer & Mascot** | Clean idle bar (`+` attach & Send); Model/Mode pills appear on focus/typing; mascot patrols smoothly above the composer while running |
| **Interactive AI Browser** | Multi-tab Chrome-style WebView with dark/light sync, hardware rendering (no white flash), ad-shield, bookmarks, history, downloads & DOM tools |
| **Optional Linux & SSH** | Standalone **Kobrix Bootstrap Slim (158 MB)**, optional Ubuntu PRoot container, Android/Godot tooling, and multi-host SSH VPS manager |
| **Themes & Polish** | Rose Light, Dark Studio, Espresso, Indigo, Material You dynamic color, and custom monochrome notification icon |

---

## Universal Plugins, Skills & MCP

Drop any repository into Kobrix Code — it automatically understands conventions from major AI coding ecosystems:

| Ecosystem | Rules / Context | Skills (`SKILL.md`) | Plugins | MCP Config |
| :--- | :--- | :--- | :--- | :--- |
| **Kobrix Code** | `AGENTS.md`, `DESIGN.md`, `MEMORY.md`, `.kobrix/` | `.kobrix/skills/` | `.kobrix/plugins/` | `mcp_config.json`, `kobrix.json(c)` |
| **Claude Code** | `CLAUDE.md`, `.claude/` | `.claude/skills/` | `.claude-plugin/plugin.json` | `.mcp.json`, `.claude.json` |
| **OpenAI Codex** | `AGENTS.md` | `.agents/skills/`, `.codex/skills/` | `.codex/plugins/` | Inline `mcp_servers` |
| **Google Antigravity / Gemini** | `GEMINI.md`, `AGENTS.md` | `.gemini/skills/`, `.agents/skills/` | `.gemini/plugins/`, `.agents/plugins/` | `mcp_config.json` |
| **Cursor / Windsurf** | `.cursorrules`, `.windsurfrules`, `.cursor/rules/` | — | — | `.cursor/mcp.json` |
| **Cline / Roo / Kilo** | `.clinerules`, `.roorules`, `.kilocoderules` | `.cline/skills/` | — | `.roo/mcp.json`, `.kilocode/mcp.json` |
| **GitHub Copilot / Goose** | `.github/copilot-instructions.md`, `.goosehints` | `.github/skills/` | — | `.vscode/mcp.json` |
| **OpenCode** | `opencode.json(c)` | `.opencode/skills/` | — | `opencode.json(c)` |

---

## Skill Store

Install curated playbooks directly inside **Settings → Plugins, skills & MCP → + Skill → Store** (powered by [`skills-store/index.json`](skills-store/index.json)), create your own Markdown skill, or paste any GitHub repo/URL:

- `android-build` — Kotlin/Compose architecture, Gradle builds & verification
- `godot-mobile` — Godot 4.x GDScript 2.0, mobile performance & headless checks
- `web-fullstack` — React/Next.js, REST/SQL design & mobile-first UI
- `motion-graphics` — Choreography, easing curves, kinetic typography & H.264 MP4 rendering
- `design-md` — Visual design tokens (`DESIGN.md`) companion to `AGENTS.md`
- `security-audit` — OWASP, workspace boundaries & secret-redaction checks
- `systematic-debugging` — Evidence-first root-cause debugging
- `code-review` — Severity-ranked reviews with lifecycle & test checks

---

## Build from Source

```bash
git clone https://github.com/inyogeshwar/kobrix-code.git
cd kobrix-code
./gradlew testDebugUnitTest assembleRelease --no-daemon
```

Release APK output: `app/build/outputs/apk/release/app-release.apk`

---

<div align="center">
  <sub>Built for developers who want a real autonomous coding studio in their pocket.</sub>
</div>
