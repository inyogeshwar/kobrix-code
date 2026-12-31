---
name: systematic-debugging
description: Root-cause debugging workflow: reproduce, inspect evidence, isolate, minimal fix, and verify.
---

# Systematic Debugging

1. Reproduce the failure and capture exact logs, stack trace, or UI state.
2. Read the owning code path completely before editing — do not guess or patch symptoms.
3. Apply the smallest root-cause fix and preserve unrelated behavior.
4. Re-run the failing test or workflow to confirm resolution.
