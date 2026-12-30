---
name: godot-engine-source
description: >-
  Navigates, builds, extends, and tests the Godot Engine C++ source repository
  (https://github.com/godotengine/godot). Use when compiling Godot with SCons,
  modifying core/servers/scene/editor, authoring built-in C++ modules, running
  doctest unit tests (--test), syncing XML docs (--doctool), or preparing PRs.
---

# `godotengine/godot` Engine Source Development

Follow this workflow when working directly inside a checkout of `https://github.com/godotengine/godot`.

## 1. Repository Architecture

Explore subsystem boundaries in [the engine repo map](./references/engine-repo-map.md). In brief:
- `core/` — Foundation types (`Variant`, `String`, `Vector3`, `Object`, `ClassDB`, `RefCounted`, `RID`)
- `servers/` — Low-level servers (`RenderingServer`, `PhysicsServer3D/2D`, `AudioServer`, `NavigationServer3D`)
- `scene/` — SceneTree, `Node`, `Node2D`/`Node3D`, `Control`, `Resource` types
- `modules/` — Optional C++ engine modules (`gdscript`, `mono`, `jolt_physics`, `openxr`, etc.)
- `drivers/` — Hardware/API backends (Vulkan, D3D12, Metal, OpenGL3, WASAPI, ALSA)
- `editor/` — Godot Editor UI, Inspector, Docks, Importers (compiled only when `target=editor`)
- `tests/` — C++ unit tests (`doctest`)
- `doc/classes/` — XML class reference synced via `--doctool`

## 2. Building with SCons

```powershell
# Standard local editor build with debug symbols + unit tests + compile_commands.json for clangd
scons platform=windows target=editor dev_build=yes tests=yes compiledb=yes -j8

# Faster incremental dev build (Linux example)
scons platform=linuxbsd target=editor dev_build=yes tests=yes use_lld=yes compiledb=yes

# Export template (release)
scons platform=windows target=template_release production=yes
```

- Output binaries land in `bin/` (e.g., `bin/godot.windows.editor.dev.x86_64.exe`).
- Keep `target=editor` builds separated from `target=template_release`; use `compiledb=yes` so IDEs/LSP (`clangd`) resolve all `#include`s and defines accurately.

## 3. Authoring a Custom Engine Module (`modules/<name>/`)

A built-in module requires four files:
1. `config.py`: `can_build(env, platform)` and `configure(env)` (plus `get_doc_classes()` / `get_doc_path()` if documenting classes).
2. `SCsub`: `Import("env")`, clones `env_module = env.Clone()`, appends `.cpp` sources via `env_module.add_source_files(env.modules_sources, "*.cpp")`.
3. `register_types.h` / `register_types.cpp`: `initialize_<name>_module(ModuleInitializationLevel p_level)` and `uninitialize_<name>_module(...)`.
4. `doc_classes/*.xml` (optional): generated/updated via `--doctool`.

## 4. Testing, Docs & PR Quality Gates

1. **Run C++ doctest unit tests**:
   ```powershell
   # Run all unit tests
   ./bin/<godot_binary> --headless --test

   # Filter by test suite / case
   ./bin/<godot_binary> --headless --test --tc="*String*"
   ```
2. **Sync API documentation XML** whenever adding/changing `ClassDB` methods, properties, signals, or constants:
   ```powershell
   ./bin/<godot_binary> --headless --doctool .
   ```
   Then fill in `<description>` / `<brief_description>` tags and validate XMLs.
3. **Formatting & static checks before committing**:
   - C++ / Objective-C++ / GLSL: run `clang-format` matching `.clang-format` at repo root (or `misc/scripts/clang_format.sh`).
   - Python (`SConstruct`, `SCsub`, `methods.py`): check with `ruff` / `mypy` / `black` if configured in `.github/workflows/static_checks.yml`.
   - Guard editor-only code inside `#ifdef TOOLS_ENABLED` so `target=template_release` builds do not break!
