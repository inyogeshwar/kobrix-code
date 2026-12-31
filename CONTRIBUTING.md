# Contributing to Kobrix Code

Thank you for your interest in contributing to **Kobrix Code**! Every bug report, skill contribution, docs improvement, and pull request helps make mobile AI-assisted engineering better.

Please read our [Code of Conduct](CODE_OF_CONDUCT.md) before participating.

---

## Ways to Contribute

- **Report bugs** using the [Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml) template with Android version, device ABI, and repro steps.
- **Request features** using the [Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml) template.
- **Contribute Skills** by adding a clean `SKILL.md` package under `skills-store/` and updating `skills-store/index.json`.
- **Improve Docs & Website** by editing files under `docs/` or `README.md`.
- **Submit Code Fixes / Features** via pull requests against `main`.

---

## Development Setup

### Prerequisites

- **JDK 17+**
- **Android SDK** (API 35+)
- **Gradle Wrapper** (`./gradlew` included in repo)

### Clone & Build

```bash
git clone https://github.com/inyogeshwar/kobrix-code.git
cd kobrix-code
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

To build a minified release APK:

```bash
./gradlew testDebugUnitTest assembleRelease --no-daemon
```

---

## Pull Request Workflow

1. Fork the repository and create a feature branch from `main`:
   ```bash
   git checkout -b feat/short-description
   ```
2. Keep changes **focused and minimal** — avoid unrelated refactors.
3. Follow existing **Kotlin + Jetpack Compose** conventions and the visual rules in [`DESIGN.md`](DESIGN.md).
4. Ensure all unit tests pass locally before opening a PR:
   ```bash
   ./gradlew testDebugUnitTest --no-daemon
   ```
5. Use clear, conventional commit messages (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`).
6. Open a Pull Request and complete the checklist in `.github/PULL_REQUEST_TEMPLATE.md`.

---

## Important Project Standards

- **100% Kobrix Code Branding:** Do not commit third-party competitor names or proprietary assets.
- **Google Play Safe:** Do not add features, prompts, or skills that violate Play Store developer policies.
- **Zero Hardcoded Secrets:** Never commit API keys, signing keystores, tokens, or personal credentials.
- **Keep APK Slim:** New skills or large prompt playbooks belong in the remote `skills-store/`, not bundled inside `app/src/main/assets/`.
- **Licensing:** By submitting a pull request, you agree that your contribution will be licensed under the **Apache License 2.0** (`LICENSE`).
