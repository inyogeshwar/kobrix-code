---
name: godot-game
description: Godot 4 mobile/3D game creation workflow: project.godot setup, GDScript 4 typed nodes, scenes (.tscn), physics, input actions, and headless validation. Use when building a 2D or 3D Godot game on-device.
---

# Godot 4 Game Creation

1. **Inspect existing project first** (`list_files`, `read_file` on `project.godot`) before creating files.
2. **Create clean typed GDScript 4** (`extends CharacterBody3D`, `@export`, `class_name`, `move_and_slide()`).
3. **Verify Compatibility / Mobile renderer** (`rendering/renderer/rendering_method="mobile"` in `project.godot`) for Android hardware.
4. **Include all required assets & scenes:**
   - Main playable scene set as `run/main_scene`
   - Lighting (`DirectionalLight3D` + `WorldEnvironment`), ground collision, camera controller, HUD `CanvasLayer`, and clean game loop (`reset`, `score`, touch/keyboard inputs).
5. **Validate scripts:** Run syntax/headless checks via `run_shell` if `godot4` or `python3` checks are available.
