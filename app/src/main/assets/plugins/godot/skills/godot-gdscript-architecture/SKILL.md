---
name: godot-gdscript-architecture
description: >-
  Architects and writes Godot 4.x gameplay systems in typed GDScript 2.0 using
  composition, signals, custom Resources, and state machines. Use when creating
  or refactoring GDScript classes, player/AI controllers, inventory/stat data
  models, or migrating Godot 3 scripts to Godot 4.
---

# Godot 4 GDScript Architecture

Follow this workflow to write modular, statically typed, maintainable GDScript 2.0 code for Godot 4.x.

## 1. Script & Class Conventions

1. **Always type variables, parameters, returns, and collections**:
   - Prefer `:=` only when the RHS type is statically known (avoid `:=` on untyped `Dictionary` lookups or `Variant` returns—annotate explicitly).
   - Use typed arrays (`Array[ItemData]`) and typed dictionaries (`Dictionary[StringName, int]` in Godot 4.4+) for homogeneous collections.
2. **Use Godot 4 annotations**:
   - `@export`, `@export_group("Movement")`, `@export_range(0.0, 1000.0, 10.0)`
   - `@onready var sprite: Sprite2D = $Sprite2D` (or `%UniqueName` for scene-unique nodes)
   - `@rpc("authority", "call_local", "reliable")` for multiplayer
   - `@tool` only when editor-time execution is needed, guarding runtime-only logic with `if Engine.is_editor_hint(): return`.

## 2. Composition Over Inheritance (Call Down, Signal Up)

Structure entities as a root node coordinating small single-purpose child components (`HealthComponent`, `HitboxComponent`, `HurtboxComponent`, `VelocityComponent`):

```gdscript
class_name HealthComponent
extends Node

signal health_changed(current: int, maximum: int)
signal died

@export var max_health: int = 100
var current_health: int = 100

func _ready() -> void:
	current_health = max_health

func apply_damage(amount: int) -> void:
	if amount <= 0 or current_health <= 0:
		return
	current_health = maxi(0, current_health - amount)
	health_changed.emit(current_health, max_health)
	if current_health == 0:
		died.emit()
```

- **Call down**: Parent calls `health_component.apply_damage(dmg)`.
- **Signal up**: Child emits `died.emit()`; parent connects `health_component.died.connect(_on_died)` in `_ready()`.
- **Never** traverse upward (`get_parent().get_parent().do_something()`).

## 3. Data-Driven Design with Custom `Resource`

Put tunable data (weapons, items, enemy stats, dialogue entries) in `.gd` `Resource` subclasses saved as `.tres` assets rather than Autoload dictionaries:

```gdscript
class_name WeaponData
extends Resource

@export var display_name: String = ""
@export var damage: int = 10
@export var cooldown: float = 0.25
@export var projectile_scene: PackedScene
```

- If a `Resource` is mutated at runtime per instance (e.g., durability or cooldown), call `data.duplicate()` or set `resource_local_to_scene = true`.
- Keep Autoloads (`Singletons`) minimal: event buses, audio managers, save/load, or scene transition managers—not mutable level/entity state.

## 4. Physics & State Machine Pattern

- Put `CharacterBody2D`/`3D` movement in `_physics_process(delta: float)`. Remember `move_and_slide()` automatically applies `delta` to `velocity`—multiply **acceleration/gravity** by `delta`, never `velocity * delta` before `move_and_slide()`.
- For complex actors, use a node-based Finite State Machine (`StateMachine` holding `State` child nodes) with explicit `enter()`, `exit()`, `process_physics(delta)`, and `transition_requested(next_state: StringName)` signals.
- Use `await` cleanly (`await get_tree().create_timer(0.5).timeout`), checking `is_instance_valid(self)` or `is_inside_tree()` afterward if the node could be freed during the wait.

## 5. Migrating from Godot 3.x

If encountering legacy Godot 3 code (`KinematicBody`, `yield`, `emit_signal`, `Tween` nodes, `Pool*Array`), consult [the Godot 4 migration cheatsheet](./references/godot4-migration-cheatsheet.md).

## 6. Verification

After editing scripts, validate syntax and static types headlessly when Godot is installed:

```powershell
godot --headless --path . --check-only --script res://path/to/script.gd
```

Or check the whole project compiles without opening the editor:

```powershell
godot --headless --path . --quit
```
