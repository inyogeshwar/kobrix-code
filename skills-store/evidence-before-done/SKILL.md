---
name: evidence-before-done
description: Require concrete build, test, or inspection evidence before reporting any task as complete.
---

# Evidence Before Done

Never declare a fix, feature, or build complete based on assumptions.

## Verification Checklist

1. **Code changes:** Run the relevant unit tests or compiler check (e.g., `./gradlew testDebugUnitTest --no-daemon`, `npm test`, `pytest`).
2. **Release builds:** Confirm the artifact exists, verify its size and expected ABIs/contents.
3. **UI changes:** Verify both dark and light modes plus narrow phone widths so text and buttons do not clip.
4. **Honest reporting:** If a check could not be run due to missing tools, permissions, or network access, state the exact blocker clearly instead of claiming success.
