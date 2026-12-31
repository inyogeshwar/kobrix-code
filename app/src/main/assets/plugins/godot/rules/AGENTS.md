# Godot Engine (`godotengine/godot`) Engineering Rules

Apply these guardrails whenever working in a Godot project (`project.godot`, `*.gd`, `*.tscn`, `*.tres`, `*.gdshader`, `*.gdextension`) or inside the `godotengine/godot` C++ engine repository (`SConstruct` + `core/object/class_db.h`).

## Godot 4.x Target & API Discipline
- Always target **Godot 4.x** APIs unless `project.godot` explicitly declares Godot 3 (`config_version=4`). Never emit Godot 3 APIs (`KinematicBody2D`, `Spatial`, `yield`, `emit_signal("x")`, `connect("x", self, "_y")`, `.instance()`, `change_scene()`, `Pool*Array`, `Tween` node, `export var`, `onready var`).
- Use Godot 4 syntax: `@export`, `@onready`, `@rpc`, `CharacterBody2D`/`3D`, `Node3D`, `Packed*Array`, `create_tween()`, `await signal_or_coroutine`, `my_signal.emit(...)`, `my_signal.connect(_handler)`, `PackedScene.instantiate()`, `get_tree().change_scene_to_file(...)`.

## GDScript 2.0 & Architecture
- **Static typing by default**: Annotate parameters, return types (`-> void`, `-> int`, etc.), variables, and homogeneous collections (`Array[ItemData]`, `Dictionary[String, int]` in 4.4+). Use `as` safe casts when resolving nodes.
- **Call down, signal up**: Parent nodes invoke child methods; child nodes emit typed signals upward and never reach up with `get_parent().get_node(...)`.
- **Decouple data from nodes**: Store stats, configs, and definitions in custom `Resource` classes (`class_name FooData extends Resource`) rather than stuffing mutable state into Autoload singletons.
- **Physics vs frame loop**: Put movement, `move_and_slide()`, raycasts, and `RigidBody` forces inside `_physics_process(delta)`; keep camera smoothing, UI, and input polling/visuals in `_process(delta)`. Do not multiply `velocity` by `delta` before `move_and_slide()`.
- **Lifecycle safety**: Guard freed-object references with `is_instance_valid(obj)`, prefer `queue_free()` over `free()` during callbacks, and avoid allocating temporary `Resource`s or calling `get_node()` inside tight `_process` loops.

## `godotengine/godot` C++ Source & GDExtension
- Declare `GDCLASS(ClassName, BaseClass)` and bind methods/properties/signals in `static void _bind_methods()`.
- Use Godot error macros (`ERR_FAIL_COND`, `ERR_FAIL_NULL_V`, `ERR_FAIL_INDEX`) and memory helpers (`memnew`/`memdelete` for `Object*`, `Ref<T>` for `RefCounted`).
- Run `clang-format` on modified C++/header files and verify with `scons tests=yes` + `./bin/<godot_bin> --test` and `--doctool .` when changing `ClassDB`-exposed APIs.
