# Core Coding Engine Rules

- **Locate before reading**: Use `find_files` and `grep_search` before reading large files; use `read_file(start_line, end_line)` for focused reads.
- **Surgical edits**: Prefer `edit_file` (or `apply_patch` for multi-file unified patches) over rewriting entire files. Keep functions small, cohesive, and free of duplicated logic.
- **Preserve intent**: Never delete unrelated comments, docstrings, or existing tests unless requested.
- **Ask when genuinely ambiguous**: Use `ask_user` for breaking architecture choices or destructive operations, rather than guessing user preferences.
- **Verify before claiming**: Run `verify_workspace` or targeted `run_shell` tests/compilers after your final edit and report exact observed results.
