---
name: tdd-and-verification
description: Test-driven development and end-to-end verification workflow across Python, Node/TS, Kotlin/Gradle, Rust, Go, and Godot. Use when adding features, writing tests, or verifying fixes before completion.
---

# TDD & Verification Workflow

1. **Discover existing test runner** (`find_files` for `pytest.ini`, `package.json`, `build.gradle*`, `Cargo.toml`, `go.mod`).
2. **Write failing test first** when adding new behavior or fixing a bug (reproducing the exact failure).
3. **Implement minimal passing code**, reusing existing repository helpers and types.
4. **Verify completely**: Run `verify_workspace` or the project's test/lint/build command via `run_shell` after the last edit. Report exact command, pass/fail counts, and any skipped scopes.
