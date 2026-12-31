---
name: security-and-auth-audit
description: Audits web, mobile, and backend code for OWASP Top 10 vulnerabilities, auth/RBAC flaws, secret exposure, and unsafe shell/file handling. Use when reviewing auth flows, APIs, or security-sensitive code.
---

# Security & Auth Audit Checklist

1. **Secrets**: Ensure zero hardcoded API keys, tokens, or private keys; check `.gitignore` excludes `.env*` and keystores.
2. **Auth & Access Control**: Verify ownership/role checks on every state-changing endpoint or tool action; never trust client-supplied role/user IDs over verified session tokens.
3. **Injection & Path Safety**: Check SQL parameterization, command-line argument quoting, and canonical path containment (`canonicalPath.startsWith(root)`).
4. **Output & Logs**: Ensure tokens, passwords, and PII are redacted before logging or returning error messages.
