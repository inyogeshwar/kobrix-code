---
name: godot-mobile
description: Godot 4.x GDScript 2.0 architecture, mobile performance, scenes, UI, and headless validation.
---

# Godot 4.x Mobile Development

1. Always target Godot 4.x APIs (`@export`, `@onready`, `CharacterBody2D/3D`, `create_tween()`, `await`, typed signals).
2. Keep movement/physics inside `_physics_process(delta)` and UI/camera visuals inside `_process(delta)`.
3. Optimize draw calls, textures, and particle budgets for mobile GPUs.
4. Validate scripts and scenes with `godot --headless --check-only` whenever available.
