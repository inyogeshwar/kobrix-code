---
name: git-and-pr-workflow
description: Clean Git inspection, diff review, branching, commit hygiene, and PR readiness checks. Use when reviewing uncommitted changes, resolving merge conflicts, or preparing commits.
---

# Git & PR Workflow

1. Inspect `workspace_diff` or `run_shell("git status && git diff --stat")`.
2. Check every changed hunk for debug prints, hardcoded secrets, unused imports, or unintended edits to unrelated files.
3. Run tests/build checks (`verify_workspace`) after final edits.
4. Summarize changes clearly by intent, files touched, and exact verification results.
