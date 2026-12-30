---
name: godot-game
description: Godot 4 mobile/3D/2D game creation workflow: project.godot setup, typed GDScript 2.0, scene composition (.tscn), responsive Control UI, physics, shaders, and headless validation. Use when building or debugging any Godot game in Kobrix Code.
---

# Godot 4 Game Creation (Mobile & Cross-Platform)

1. **Inspect existing project first**: Read `project.godot` and list scenes/scripts before creating or editing files.
2. **Use Godot 4.x APIs strictly** (never Godot 3.x `KinematicBody`, `Spatial`, `yield`, `emit_signal("x")`, `.instance()`, or `export var`):
   - Annotations: `@export`, `@onready`, `@rpc`
   - Nodes: `CharacterBody2D`/`3D`, `Node3D`, `Marker2D`/`3D`
   - Signals: declare `signal health_changed(current: int, max: int)`, emit `health_changed.emit(...)`, connect `node.sig.connect(_handler)`
   - Tweens: `var tw := create_tween()`
3. **Mobile & Android Renderer Settings** in `project.godot`:
   - Set `rendering/renderer/rendering_method="mobile"` (or `"gl_compatibility"` for wide compatibility on low-end GPUs).
   - Enable `input_devices/pointing/emulate_touch_from_mouse=true` when testing touch HUDs.
4. **Architecture & Scene Checklist**:
   - Main playable scene set in `application/run/main_scene`
   - Separate tunable stats into custom `Resource` classes (`class_name PlayerStats extends Resource`)
   - Use `CanvasLayer` + `Control` containers (`MarginContainer`, `VBoxContainer`, `%UniqueName`) for HUDs and touch joysticks/buttons
   - Include lighting (`DirectionalLight3D` + `WorldEnvironment`), collision shapes, camera controller, and clean game loop (`reset`, `score`, `game_over`)
5. **Load Deeper Godot Skills**: For specialized tasks, load `godot-gdscript-architecture`, `godot-scene-and-ui`, `godot-shaders-and-rendering`, `godot-cli-testing-and-export`, `godot-gdextension`, or `godot-engine-source`.
6. **Validate**: Run `godot --headless --path . --check-only --script res://...` or `godot --headless --path . --quit` via `run_shell` if `godot`/`godot4` is installed.
