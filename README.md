<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/banner-dark.svg">
    <img alt="Kobrix Code — Autonomous AI Coding Agent for Android" src="docs/banner-light.svg" width="100%">
  </picture>

  <h3>An autonomous AI coding agent, multi-tab code editor, inline media player, and mobile dev studio — right on your phone.</h3>

  <p>
    <a href="https://inyogeshwar.github.io/kobrix-code/">
      <img alt="Visit Website" src="https://img.shields.io/badge/Website-Live_Now-C81E3D?style=for-the-badge&logo=googlechrome&logoColor=white">
    </a>
    <a href="https://inyogeshwar.github.io/kobrix-code/docs.html">
      <img alt="Read Documentation" src="https://img.shields.io/badge/Docs-Read_Guide-7F52FF?style=for-the-badge&logo=readthedocs&logoColor=white">
    </a>
    <a href="https://github.com/inyogeshwar/kobrix-code/releases/latest">
      <img alt="Download Latest APK" src="https://img.shields.io/badge/Download_APK-v1.8.4-18181B?style=for-the-badge&logo=android&logoColor=white">
    </a>
    <a href="https://github.com/inyogeshwar/kobrix-code/releases/tag/bootstrap-v1">
      <img alt="Kobrix Bootstrap Slim" src="https://img.shields.io/badge/Bootstrap_Slim-158_MB-10B981?style=for-the-badge&logo=linux&logoColor=white">
    </a>
  </p>

  <p>
    <a href="LICENSE">
      <img alt="License Apache-2.0" src="https://img.shields.io/badge/License-Apache_2.0-blue.svg?style=flat-square">
    </a>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
    <img alt="Universal APK" src="https://img.shields.io/badge/ABI-Universal_(arm64%20|%20v7a%20|%20x86)-0F172A?style=flat-square">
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
    <a href="https://inyogeshwar.github.io/kobrix-code/">Website</a> ·
    <a href="https://inyogeshwar.github.io/kobrix-code/docs.html">Docs</a> ·
    <a href="#features">Features</a> ·
    <a href="#universal-plugins-skills--mcp">Ecosystem</a> ·
    <a href="#skill-store">Skill Store</a> ·
    <a href="#build-from-source">Build</a> ·
    <a href="#contributing">Contributing</a> ·
    <a href="#license">License</a>
  </p>
</div>

---

## Website & Documentation

| Resource | Link | What's inside |
| :--- | :--- | :--- |
| **Official Website** | **[inyogeshwar.github.io/kobrix-code](https://inyogeshwar.github.io/kobrix-code/)** | Product showcase, dark/light theme switcher, universal APK downloads, and feature overview |
| **Documentation Hub** | **[inyogeshwar.github.io/kobrix-code/docs.html](https://inyogeshwar.github.io/kobrix-code/docs.html)** | Searchable guides covering setup, BYOK providers, skills, MCP servers, SSH, and Linux bootstrap |
| **Design Spec** | **[`DESIGN.md`](DESIGN.md)** | Visual tokens, palette roles, typography hierarchy, and UI guardrails |
| **PC Companion & VS Code** | **[`inyogeshwar/kobrix-for-pc`](https://github.com/inyogeshwar/kobrix-for-pc)** | Lightweight Node 20+ browser studio & VS Code extension |
| **Browser Bridge (MV3)** | **[`inyogeshwar/kobrix-browser-extension`](https://github.com/inyogeshwar/kobrix-browser-extension)** | Chrome/Edge/Brave extension & PC bridge (`ws://127.0.0.1:4097/browser`) |
| **Language Packs (13 + RTL)** | **[`inyogeshwar/kobrix-languages`](https://github.com/inyogeshwar/kobrix-languages)** | Runtime translation packs (`en`, `hi`, `bn`, `es`, `ar` RTL, `fr`, `de`, `ja`, etc.) |
| **Plugin Registry** | **[`inyogeshwar/kobrix-plugins`](https://github.com/inyogeshwar/kobrix-plugins)** | Official plugin manifests & `SKILL.md` bundles |
| **Analytics Console** | **[`inyogeshwar/kobrix-analytics`](https://github.com/inyogeshwar/kobrix-analytics)** | Cloudflare Worker + D1 telemetry & crash reporting console |

---

## Why Kobrix Code?

Most mobile coding tools are either basic text editors or thin chat wrappers. **Kobrix Code** brings a complete autonomous agent runtime, real phone folder binding, multi-tab editing, inline image/video playback, and optional Linux/SSH execution into a fast **~2.8 MB Universal APK** (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).

- **Bring Your Own Keys (BYOK):** Zero pre-added clutter. Search the provider catalog or add any custom OpenAI/Anthropic-compatible endpoint, then fetch live models with real context windows.
- **Work in Your Real Folders:** Pick any project folder on your phone (`/storage/emulated/0/...`) — every read, edit, terminal command, and diff checkpoint stays scoped strictly to that folder.
- **Slim & Hardened:** No heavy plaintext prompt playbooks or bundled skill packs inside the APK. Core prompts are compiled into Kotlin bytecode and R8-obfuscated; skills load dynamically from the remote Skill Store or GitHub.

---

## Screenshots

<p align="center">
  <img src="docs/assets/screenshots/03-chat-todo-live.jpg" width="19%" alt="Live Todo Checklist">
  <img src="docs/assets/screenshots/04-chat-build-diff.jpg" width="19%" alt="Tool Diff & Watch Live">
  <img src="docs/assets/screenshots/08-code-editor.jpg" width="19%" alt="Multi-Tab Code Editor">
  <img src="docs/assets/screenshots/09-linux-terminal.jpg" width="19%" alt="Ubuntu PRoot Terminal">
  <img src="docs/assets/screenshots/14-dark-settings.jpg" width="19%" alt="Dark Mode Settings">
</p>

---

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h4>Autonomous Agent Loop</h4>
      Parallel tool calls, surgical patch/edit checkpoints with 1-tap revert, live focus/steps strip, subagent orchestration, and granular permission controls.
    </td>
    <td width="50%" valign="top">
      <h4>Multi-Tab Code Editor</h4>
      Open-file tabs bar (up to 8 tabs), quick filter search, line-numbered Edit/Preview toggle, syntax highlighting, Save with undo checkpoints, and Delete.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h4>Full Markdown &amp; Inline Media</h4>
      Rendered preview ↔ raw edit for <code>AGENTS.md</code>, <code>DESIGN.md</code>, <code>SKILL.md</code>, <code>MEMORY.md</code>, and <code>.mdx/.mdc</code>. View images fullscreen and play <code>.mp4/.webm</code> videos right inside chat.
    </td>
    <td width="50%" valign="top">
      <h4>Interactive AI Browser</h4>
      Multi-tab WebView with dark/light sync, hardware rendering (zero white blink), ad-shield, bookmarks, history, downloads, and DOM tools.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h4>Focused Composer &amp; Live Mascot</h4>
      Clean idle bar (<code>+</code> attach &amp; Send); Model/Effort and Mode pills appear smoothly when focused or typing. A live mascot patrols above the composer while the agent runs.
    </td>
    <td width="50%" valign="top">
      <h4>Optional Linux &amp; SSH</h4>
      Standalone <strong>Kobrix Bootstrap Slim (158 MB)</strong>, optional Ubuntu PRoot container, Android/Godot 4 support, and multi-host SSH VPS workspace manager.
    </td>
  </tr>
</table>

---

## Universal Plugins, Skills & MCP

Drop any repository into Kobrix Code — it automatically discovers rules, skills, plugins, and MCP configurations from major AI coding ecosystems:

| Ecosystem | Rules / Context | Skills (`SKILL.md`) | Plugins | MCP Config |
| :--- | :--- | :--- | :--- | :--- |
| **Kobrix Code** | `AGENTS.md`, `DESIGN.md`, `MEMORY.md`, `.kobrix/` | `.kobrix/skills/` | `.kobrix/plugins/` | `mcp_config.json`, `kobrix.json(c)` |
| **Claude Code** | `CLAUDE.md`, `.claude/` | `.claude/skills/` | `.claude-plugin/plugin.json` | `.mcp.json`, `.claude.json` |
| **OpenAI Codex** | `AGENTS.md` | `.agents/skills/`, `.codex/skills/` | `.codex/plugins/` | Inline `mcp_servers` |
| **Gemini / Antigravity** | `GEMINI.md`, `AGENTS.md` | `.gemini/skills/`, `.agents/skills/` | `.gemini/plugins/`, `.agents/plugins/` | `mcp_config.json` |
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

## Downloads

| Package | Size | Description |
| :--- | :--- | :--- |
| **[Kobrix Code Universal APK](https://github.com/inyogeshwar/kobrix-code/releases/latest)** | **~2.8 MB** | All ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`), Android 8.0+ |
| **[Kobrix Bootstrap Slim](https://github.com/inyogeshwar/kobrix-code/releases/tag/bootstrap-v1)** | **158 MB** | Optional fast on-device Linux toolchain (download only if needed) |

---

## Build from Source

```bash
git clone https://github.com/inyogeshwar/kobrix-code.git
cd kobrix-code
./gradlew testDebugUnitTest assembleRelease --no-daemon
```

Release APK output: `app/build/outputs/apk/release/app-release.apk`

---

## Contributing & Community

Contributions, bug reports, remote skills, and documentation improvements are always welcome!

- **[Contributing Guide](CONTRIBUTING.md)** — Setup, branching, PR checklist, and coding standards
- **[Code of Conduct](CODE_OF_CONDUCT.md)** — Community standards (Contributor Covenant v2.1)
- **[Security Policy](SECURITY.md)** — Responsible vulnerability disclosure guidelines
- **[Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml)** & **[Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml)** templates

---

## License

Licensed under the **[Apache License 2.0](LICENSE)** — Copyright &copy; 2026 **Kobrix Code** ([@inyogeshwar](https://github.com/inyogeshwar)).

You are free to use, modify, and distribute this software under the terms of the Apache 2.0 license, with explicit copyright and patent grants.

---

<div align="center">
  <p>
    <a href="https://inyogeshwar.github.io/kobrix-code/">Website</a> ·
    <a href="https://inyogeshwar.github.io/kobrix-code/docs.html">Documentation</a> ·
    <a href="https://github.com/inyogeshwar/kobrix-code/releases/latest">Releases</a> ·
    <a href="CONTRIBUTING.md">Contribute</a>
  </p>
  <sub>Built for developers who want a real autonomous coding studio in their pocket.</sub>
</div>
