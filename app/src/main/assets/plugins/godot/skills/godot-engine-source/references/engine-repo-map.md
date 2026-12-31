# `godotengine/godot` Source Directory Map

| Directory | Responsibility | Key Files / Notes |
| :--- | :--- | :--- |
| `core/` | Base object model, math, memory, OS, IO, templates | `core/object/object.h`, `core/object/class_db.h`, `core/variant/variant.h`, `core/templates/vector.h` |
| `servers/` | Subsystem singletons & RID-based server APIs | `servers/rendering_server.h`, `servers/physics_server_3d.h`, `servers/audio_server.h` |
| `scene/` | SceneTree, Nodes, Resources, Animation, GUI | `scene/main/node.h`, `scene/3d/node_3d.h`, `scene/gui/control.h`, `scene/resources/` |
| `editor/` | Editor UI & tools (`#ifdef TOOLS_ENABLED` only) | `editor/editor_node.cpp`, `editor/inspector/`, `editor/import/` |
| `modules/` | Built-in & third-party engine modules | `modules/gdscript/`, `modules/mono/`, `modules/jolt_physics/`, `modules/openxr/` |
| `drivers/` | Platform-independent graphics/audio/input drivers | `drivers/vulkan/`, `drivers/d3d12/`, `drivers/metal/`, `drivers/gles3/` |
| `platform/` | OS entry points & export templates | `platform/windows/`, `platform/linuxbsd/`, `platform/macos/`, `platform/android/`, `platform/ios/`, `platform/web/` |
| `tests/` | `doctest` C++ unit tests (`tests=yes`) | `tests/test_main.cpp`, `tests/core/`, `tests/scene/` |
| `doc/classes/` | Official XML class docs (`--doctool .`) | One XML per registered `ClassDB` class |
| `misc/` | CI scripts, formatting, icons, templates | `misc/scripts/clang_format.sh`, `misc/scripts/check_ci_integrity.py` |
