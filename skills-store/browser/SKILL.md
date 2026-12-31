---
name: browser
description: Control the built-in mobile browser for live previews, DOM inspection, navigation, and web verification.
---

# Browser Control Skill

Use this workflow when inspecting live web pages, verifying UI changes, or testing local previews inside Kobrix Code.

## Guidelines

1. Navigate cleanly to the target URL (`http://127.0.0.1:<port>` for local previews or `https://...` for public docs).
2. Wait for page load before inspecting layout, console errors, or DOM elements.
3. Verify responsive mobile layouts (narrow phones, dark & light themes, overflow checks).
4. Summarize observed state factually — never claim a page works without checking it.
5. Never bypass CAPTCHAs, login walls, or access controls; ask the user when authentication is needed.
