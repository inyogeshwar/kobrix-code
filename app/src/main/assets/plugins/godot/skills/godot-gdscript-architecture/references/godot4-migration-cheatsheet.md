# Godot 3.x to Godot 4.x Quick Migration Cheatsheet

Use this reference when upgrading legacy Godot 3 snippets or spotting outdated patterns.

| Category | Godot 3.x (Legacy — Avoid) | Godot 4.x (Use This) |
| :--- | :--- | :--- |
| **Annotations** | `export var speed = 10` | `@export var speed: float = 10.0` |
| | `onready var anim = $Anim` | `@onready var anim: AnimationPlayer = $Anim` |
| | `tool` | `@tool` |
| | `remote func foo()` | `@rpc("any_peer") func foo()` |
| **Signals** | `emit_signal("hit", dmg)` | `hit.emit(dmg)` |
| | `node.connect("hit", self, "_on_hit")` | `node.hit.connect(_on_hit)` |
| | `yield(timer, "timeout")` | `await timer.timeout` |
| **Scene / Node** | `Spatial` | `Node3D` |
| | `KinematicBody` / `KinematicBody2D` | `CharacterBody3D` / `CharacterBody2D` |
| | `move_and_slide(vel, Vector3.UP)` | `velocity = vel; move_and_slide()` |
| | `scene.instance()` | `scene.instantiate()` |
| | `get_tree().change_scene(path)` | `get_tree().change_scene_to_file(path)` |
| | `Position2D` / `Position3D` | `Marker2D` / `Marker3D` |
| | `YSort` node | `y_sort_enabled = true` on `Node2D` / `CanvasItem` |
| **Tweens** | `$Tween.interpolate_property(...)` | `var t := create_tween(); t.tween_property(...)` |
| **Arrays / Strings** | `PoolByteArray`, `PoolVector2Array` | `PackedByteArray`, `PackedVector2Array` |
| | `str2var` / `var2str` | `str_to_var` / `var_to_str` |
| | `rand_range(a, b)` | `randf_range(a, b)` or `randi_range(a, b)` |
| **Time / OS** | `OS.get_ticks_msec()` | `Time.get_ticks_msec()` |
| | `OS.get_unix_time()` | `Time.get_unix_time_from_system()` |
| **Files** | `var f = File.new(); f.open(...)` | `var f := FileAccess.open(..., FileAccess.READ)` |
| | `var d = Directory.new()` | `var d := DirAccess.open(...)` |
| **3D Transforms** | `transform.xform(v)` | `transform * v` |
| | `Quat` | `Quaternion` |
| **UI / Text** | `Label.percent_visible` | `Label.visible_ratio` |
| | `RichTextLabel.bbcode_text` | `RichTextLabel.text` (with `bbcode_enabled = true`) |
| **Shaders** | `hint_albedo` / `hint_color` | `source_color` |
| | `SCREEN_TEXTURE` | `uniform sampler2D screen_texture : hint_screen_texture;` |
| | `DEPTH_TEXTURE` | `uniform sampler2D depth_texture : hint_depth_texture;` |
