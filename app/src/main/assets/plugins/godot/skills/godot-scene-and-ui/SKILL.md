---
name: godot-scene-and-ui
description: >-
  Builds Godot 4.x scene trees (.tscn), responsive Control UI hierarchies,
  Themes, StyleBoxFlat styling, Tweens, and SubViewport/CanvasLayer setups.
  Use when designing game scenes, HUDs, menus, inventory grids, or fixing UI
  anchoring, sizing, and focus navigation issues.
---

# Godot 4 Scene Composition & UI Design

Follow these rules to design clean, resolution-independent Godot 4 scenes and `Control` UIs.

## 1. Scene Structure & `.tscn` Best Practices

- **One responsibility per scene**: Make reusable entities (`player.tscn`, `enemy.tscn`, `hud.tscn`, `pause_menu.tscn`) self-contained so they run standalone when testing with `F6`.
- **Use `%UniqueName` for internal UI/node wiring**: Instead of fragile paths like `$MarginContainer/VBox/HBox/HealthBar`, mark key nodes as Scene Unique Names (`unique_name_in_owner = true`) and reference them via `%HealthBar`.
- **Keep `.tscn` edits valid**:
  - When authoring `.tscn` text directly, ensure `load_steps` equals `1 + count(ext_resource) + count(sub_resource)` (or omit `uid` rather than inventing fake `uid://` values—Godot assigns valid UIDs on import/save).
  - Better yet, for complex scenes, write a short `@tool` or `--headless --script` builder using `PackedScene.pack(root)` + `ResourceSaver.save(packed, "res://...")` so Godot serializes exact UIDs and resource headers.

## 2. Responsive `Control` Layout Rules

Never position `Control` children manually inside a `Container`—let containers drive layout:

- **Full-screen root**: Set root `Control` `layout_mode = 1` (`anchors_preset = 15` / Full Rect).
- **Padding**: Wrap inner layouts in `MarginContainer` using `theme_override_constants/margin_*`.
- **Flex sizing**: Set `size_flags_horizontal` / `size_flags_vertical` (`SIZE_EXPAND_FILL`, `SIZE_SHRINK_CENTER`) and `custom_minimum_size` instead of raw `size` overrides on container children.
- **Aspect & scaling**: Configure `display/window/stretch/mode = "canvas_items"` and `aspect = "expand"` (or `"keep"`) in `project.godot` for responsive resolution scaling.
- **HUD isolation**: Put HUDs and pause menus inside a `CanvasLayer` so camera zoom/position does not shift UI elements.

## 3. Input Blocking, Focus & Accessibility

- Set `mouse_filter = Control.MOUSE_FILTER_IGNORE` on decorative overlays (`ColorRect`, `Label`, `TextureRect` inside HUDs) so they do not swallow clicks meant for gameplay or buttons beneath them.
- For controller/keyboard navigation:
  - Set `focus_mode = FOCUS_ALL` on interactive controls.
  - Call `first_button.grab_focus()` when opening a menu (`visibility_changed` or `_ready()`).
  - Wire `focus_neighbor_top/bottom/left/right` explicitly for irregular grids or wrap-around menus.

## 4. Styling with `Theme` & `StyleBoxFlat`

- Centralize fonts, colors, and button states in a shared `Theme` resource (`gui/theme/custom.tres` or root Control `theme`) instead of scattering per-node `theme_override_*` everywhere.
- Use `StyleBoxFlat` with `corner_radius_*`, `border_width_*`, and `content_margin_*` for crisp, resolution-independent panels and buttons.

## 5. Procedural UI & Animation with `Tween`

Use `create_tween()` (bound to the node lifecycle) instead of `AnimationPlayer` for dynamic UI transitions:

```gdscript
func show_panel(panel: Control) -> void:
	panel.visible = true
	panel.modulate.a = 0.0
	panel.scale = Vector2(0.95, 0.95)
	panel.pivot_offset = panel.size * 0.5
	var tween := create_tween().set_parallel(true).set_ease(Tween.EASE_OUT).set_trans(Tween.TRANS_CUBIC)
	tween.tween_property(panel, "modulate:a", 1.0, 0.18)
	tween.tween_property(panel, "scale", Vector2.ONE, 0.18)
```

- Set `tween.set_pause_mode(Tween.TWEEN_PAUSE_PROCESS)` when animating pause menus while `get_tree().paused = true`.

## 6. Verification

Validate `.tscn` / `.tres` loading and script bindings headlessly:

```powershell
godot --headless --path . --quit
```

If any `.tscn` has broken `ext_resource` paths, invalid node types, or script parse errors, Godot prints errors to stderr and exits non-zero (or logs errors you can inspect).
