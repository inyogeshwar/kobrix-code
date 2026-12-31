---
name: godot-shaders-and-rendering
description: >-
  Writes and optimizes Godot 4.x shaders (.gdshader) for Spatial (3D),
  CanvasItem (2D), Particles, Sky, and Fog, and tunes Forward+, Mobile, and
  Compatibility rendering pipelines. Use when creating visual effects, custom
  materials, outlines, dissolves, or diagnosing rendering artifacts.
---

# Godot 4 Shaders & Rendering

Use this workflow when authoring `.gdshader` files or configuring Godot 4 rendering features.

## 1. Shader Types & Structure

Every `.gdshader` starts with `shader_type`:
- `shader_type spatial;` — 3D meshes (`StandardMaterial3D` replacement, PBR or `render_mode unshaded;`)
- `shader_type canvas_item;` — 2D sprites, UI `Control`s, `ColorRect` post-effects
- `shader_type particles;` — `GPUParticles2D` / `GPUParticles3D` `process_material`
- `shader_type sky;` — Procedural `SkyMaterial`
- `shader_type fog;` — Volumetric fog (`FogVolume`)

## 2. Godot 4 Uniform Hints (Critical Differences from Godot 3)

Godot 4 replaced old uniform hints and built-in screen textures:

```glsl
shader_type canvas_item;

// Use source_color for sRGB -> linear conversion on color uniforms
uniform vec4 tint_color : source_color = vec4(1.0, 0.4, 0.2, 1.0);
uniform float intensity : hint_range(0.0, 2.0, 0.05) = 1.0;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;

// Screen & depth textures MUST be declared explicitly as uniforms in Godot 4
uniform sampler2D screen_texture : hint_screen_texture, repeat_disable, filter_linear_mipmap;
```

For 3D depth/normal sampling:
```glsl
uniform sampler2D depth_texture : hint_depth_texture, repeat_disable, filter_nearest;
uniform sampler2D normal_roughness_texture : hint_normal_roughness_texture, repeat_disable, filter_nearest;
```

## 3. Common Clean Patterns

### A. 2D Dissolve (`canvas_item`)
```glsl
shader_type canvas_item;

uniform sampler2D dissolve_noise : repeat_enable;
uniform float progress : hint_range(0.0, 1.0) = 0.0;
uniform float edge_width : hint_range(0.0, 0.2) = 0.05;
uniform vec4 edge_color : source_color = vec4(1.0, 0.5, 0.1, 1.0);

void fragment() {
	vec4 tex = texture(TEXTURE, UV);
	float n = texture(dissolve_noise, UV).r;
	float alpha_mask = step(progress, n);
	float edge_mask = step(progress, n) - step(progress + edge_width, n);
	vec3 final_rgb = mix(tex.rgb, edge_color.rgb, edge_mask);
	COLOR = vec4(final_rgb, tex.a * alpha_mask);
}
```

### B. 3D Fresnel Rim / Hit Flash (`spatial`)
- Keep `ALPHA` unset unless transparency is truly needed (opaque shaders skip depth-sorting overhead and keep shadows/SSAOs intact).
- Use `instance uniform vec4 flash_color : source_color = vec4(1.0);` for per-instance parameters without duplicating `ShaderMaterial` per enemy!

## 4. Renderer Targets (`Forward+`, `Mobile`, `Compatibility`)

Check `rendering/renderer/rendering_method` in `project.godot`:
- **Forward+**: Full compute shaders, SDFGI, volumetric fog, `hint_normal_roughness_texture`, stencil buffer (4.5+), `AreaLight3D` (4.7+), texture streaming (4.8+).
- **Mobile**: Reduced render targets; avoid heavy multi-tap `screen_texture` loops and `SDFGI`.
- **Compatibility (OpenGL 3 / WebGL2)**: No compute shaders, no volumetric fog, limited MSAA/HDR; keep fragment shader instruction count and texture fetches lean.

## 5. Performance & Verification

- Avoid branching (`if`) inside inner loops; prefer `step()`, `smoothstep()`, and `mix()`.
- Use `instance uniform` instead of `material.duplicate()` when animating hit flashes or dissolve progress across many units.
- Validate shader syntax headlessly by loading a scene/material referencing the `.gdshader`:
  ```powershell
  godot --headless --path . --quit
  ```
  Godot compiles/validates shader resources on load and reports shader line errors to stderr.
