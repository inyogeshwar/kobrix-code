---
name: design-md
description: Create, read, and enforce DESIGN.md visual design tokens (colors, typography, spacing, components, do's/don'ts) so generated UI stays consistent.
---

# DESIGN.md Visual Specification Workflow

`DESIGN.md` is the visual companion to `AGENTS.md`: it defines how a product **looks and feels** while keeping context compact and actionable.

## When to Create or Update `DESIGN.md`
- Starting a new app, web UI, or design system from scratch.
- When visual inconsistencies appear across screens/components.
- After the user specifies a brand palette, font pairing, or theme mode.

## Recommended Structure
1. **Theme & Mood:** Short 2–3 line description (e.g., light/dark studio, warmth, density).
2. **Color Tokens:** Named roles (`bgCanvas`, `surface`, `surfaceElevated`, `border`, `primary`, `accent`, `success`, `warning`, `error`, `textPrimary`, `textSecondary`, `textMuted`).
3. **Typography:** Font families, scale, weights, line heights, and monospace usage for code/metrics.
4. **Spacing, Radius & Elevation:** Base grid (4dp/8dp), card/pill/sheet radii, subtle border vs shadow policy.
5. **Component States:** Default, pressed/focused, active, disabled, loading, empty, error.
6. **Do's & Don'ts:** Concrete guardrails (e.g., never hardcode dark text on dark surfaces; always reuse existing components before creating new primitives).

## Token-Budget Rule
- Keep `DESIGN.md` concise (ideally < 150 lines) so it stays high-signal without crowding out source code.
- Always pair it with real project component imports rather than re-creating primitives from scratch.
