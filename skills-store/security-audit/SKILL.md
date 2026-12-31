---
name: security-audit
description: OWASP audit, auth/session hygiene, path traversal prevention, and secret-redaction checks.
---

# Security & Compliance Audit

1. Verify workspace path boundaries (`canonicalPath`), parameterized queries, and strict input validation.
2. Never hardcode API keys, secrets, or tokens in source, assets, logs, or commits.
3. Check authz on every protected action (fail closed by default).
4. Document exact file:line findings, impact, and minimal verified fixes.
