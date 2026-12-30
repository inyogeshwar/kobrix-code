---
name: godot-cli-testing-and-export
description: >-
  Runs Godot 4.x headlessly via CLI for GDScript syntax checking, GUT and
  GdUnit4 automated test suites, export preset builds, and CI/CD pipelines. Use
  when validating a Godot project from the terminal, running unit/integration
  tests, or exporting Windows/Linux/macOS/Web/Android builds.
---

# Godot CLI Testing, Validation & Export

Use Godot's `--headless` mode for fast terminal verification, automated test suites, and CI/CD exports without opening the GUI editor.

## 1. Quick Project & Script Validation

Use the bundled helper script [godot_check.py](./scripts/godot_check.py) to locate the Godot executable and run `--check-only` across `.gd` files:

```powershell
python "<plugin_dir>/skills/godot-cli-testing-and-export/scripts/godot_check.py" --project .
```

Or run Godot CLI directly:

```powershell
# Validate a single GDScript file
godot --headless --path . --check-only --script res://scripts/player.gd

# Import resources & verify project startup/teardown
godot --headless --path . --import --quit

# Execute a custom SceneTree automation script
godot --headless --path . --script res://tools/build_check.gd
```

## 2. Running Automated Test Frameworks

### GUT (Godot Unit Test)
When `addons/gut/` is installed:
```powershell
godot --headless --path . -s addons/gut/gut_cmdln.gd -gdir=res://tests -gexit
```
- Useful flags: `-gtest=res://tests/test_player.gd` (single test), `-gjunit_xml_file=reports/junit.xml`.

### GdUnit4
When `addons/gdUnit4/` is installed:
```powershell
godot --headless --path . -s addons/gdUnit4/runtest.gd -a res://tests -c
```

## 3. Exporting Builds (`export_presets.cfg`)

1. Ensure `export_presets.cfg` defines the target preset name (e.g., `"Windows Desktop"`, `"Linux"`, `"Web"`, `"Android"`).
2. Ensure export templates for the exact Godot version are installed (or `export_templates` path configured).
3. Run headless export:
   ```powershell
   # Release build
   godot --headless --path . --export-release "Windows Desktop" builds/windows/game.exe

   # Debug build (keeps debug symbols & remote debugger)
   godot --headless --path . --export-debug "Linux" builds/linux/game.x86_64

   # PCK-only patch
   godot --headless --path . --export-pack "Windows Desktop" builds/patch.pck
   ```

## 4. CI/CD Tips (GitHub Actions)

- Run `--import --quit` once before `--export-release` or tests in clean CI containers so `.godot/imported/` cache exists.
- Pass `--verbose` when diagnosing missing export templates, shader compilation errors, or plugin load failures.
- Never commit `export_credentials.cfg` or signing keystores/passwords.
