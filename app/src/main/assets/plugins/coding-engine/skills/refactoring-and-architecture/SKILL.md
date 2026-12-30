---
name: refactoring-and-architecture
description: Safe multi-file refactoring workflow using find_files, grep_search, batch edit_file, and apply_patch. Use when restructuring modules, extracting shared helpers, or eliminating code duplication.
---

# Safe Multi-File Refactoring

1. **Map all references first**: Use `grep_search` across the entire repo for every call site, import, and test referencing the symbol before changing signatures.
2. **Preserve behavior**: Confirm existing tests pass (or snapshot behavior) before refactoring.
3. **Apply clean atomic edits**:
   - Extract duplicated blocks into one parameterized helper.
   - Keep nesting shallow with early returns.
   - Use `apply_patch` for coordinated multi-file updates or `edit_file` batch `edits` per file.
4. **Re-verify**: Re-run `grep_search` for stale symbol names and run `verify_workspace` / tests.
