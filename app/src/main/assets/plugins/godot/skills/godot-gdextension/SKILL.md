---
name: godot-gdextension
description: >-
  Builds native C++ (godot-cpp) and Rust (gdext) GDExtensions for Godot 4.x
  without recompiling the engine. Use when creating .gdextension manifests,
  SConstruct files, GDCLASS bindings, ClassDB methods/properties/signals, or
  debugging native memory and ABI issues.
---

# Godot 4 GDExtension Development

GDExtension loads native shared libraries (`.dll`, `.so`, `.dylib`, `.wasm`) at runtime via Godot's stable C GDExtension API—no engine fork or recompilation required.

## 1. Repository & Output Layout

Keep the C++/Rust source cleanly separated from the Godot project `bin/` directory:

```text
my_extension/
├── godot-cpp/               # Submodule matching target Godot minor version (e.g. 4.3, 4.4, ... 4.x)
├── src/
│   ├── register_types.h
│   ├── register_types.cpp
│   ├── my_node.h
│   └── my_node.cpp
├── SConstruct
└── demo/                    # Godot project consuming the extension
    ├── project.godot
    └── bin/
        ├── my_extension.gdextension
        └── libmy_extension.<platform>.<target>.<arch>.*
```

## 2. Core C++ (`godot-cpp`) Workflow

1. **Match `godot-cpp` branch/tag to your Godot version** (or generate `extension_api.json` directly from your exact Godot binary using `godot --headless --dump-extension-api` and pass `custom_api_file=...` to SCons).
2. **Declare classes with `GDCLASS`**:
   - Inherit from `godot::Node`, `godot::Node3D`, `godot::Resource`, etc.
   - Include `GDCLASS(MyNode, Node)` inside the class body.
   - Bind methods, properties, and signals in `static void _bind_methods()`.
3. **Register & unregister at the right initialization level**:
   - Use `MODULE_INITIALIZATION_LEVEL_SCENE` for gameplay nodes/resources (use `MODULE_INITIALIZATION_LEVEL_EDITOR` only for editor plugins).
4. **Copy-ready starter files**: See [the GDExtension C++ template](./references/gdextension-template.md) for `register_types.cpp`, `SConstruct`, and `.gdextension` manifests.

## 3. Memory & Ownership Rules (Critical)

- **`Node` / `Object` (non-RefCounted)**: Created with `memnew(MyNode)`, owned by the `SceneTree` once `add_child()` is called, freed via `queue_free()` or `memdelete(ptr)` if never added to tree.
- **`Resource` / `RefCounted`**: Always wrap in `Ref<MyResource>` (`Ref<MyResource> res; res.instantiate();`). Never `memdelete()` a `RefCounted`.
- **String & container types**: Use `String`, `StringName`, `PackedFloat32Array`, `TypedArray<T>`, `Dictionary` across `ClassDB`-bound boundaries; keep `std::vector` / raw C++ structs strictly internal.
- **Guard invalid inputs**: Use `ERR_FAIL_COND(cond)`, `ERR_FAIL_NULL_V(ptr, retval)` instead of crashing the Godot editor.

## 4. Building & Verifying

```powershell
# Build debug library for editor testing (Windows example)
scons platform=windows target=template_debug

# Build release library
scons platform=windows target=template_release

# Verify Godot loads the extension without ClassDB/symbol errors
godot --headless --path ./demo --quit
```

If Godot reports missing symbols or `compatibility_minimum` mismatches, verify `compatibility_minimum` in `.gdextension` and ensure `godot-cpp` was built with the same `target` and `arch` as the Godot binary.
