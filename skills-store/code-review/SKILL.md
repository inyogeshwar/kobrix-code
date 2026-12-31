---
name: code-review
description: Severity-ranked code review covering correctness, lifecycle safety, edge cases, and tests.
---

# Code Review Checklist

1. Group findings by severity: **Critical**, **High**, **Medium**, **Low**.
2. Cite exact file paths and line numbers for every finding.
3. Check null/lifecycle safety, concurrency, error paths, security boundaries, and resource cleanup.
4. Suggest concrete minimal fixes and flag missing test coverage.
