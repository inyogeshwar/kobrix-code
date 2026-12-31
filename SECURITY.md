# Security Policy

## Supported Versions

| Version | Supported |
| :--- | :--- |
| `1.5.x` (latest) | Yes |
| `< 1.5.0` | No — please upgrade to the latest release |

## Reporting a Vulnerability

Please **do not** report security vulnerabilities through public GitHub issues.

Instead, report them privately using one of these channels:

1. **GitHub Private Vulnerability Reporting** (preferred): open the **Security** tab on this repository and click **Report a vulnerability**.
2. **Maintainer Contact:** reach out to [@inyogeshwar](https://github.com/inyogeshwar) referencing **Kobrix Code Security**.

Please include:

- A clear description of the vulnerability and its potential impact.
- Steps to reproduce or a minimal proof of concept.
- Affected app version, Android version, and device/ABI if relevant.

## Security Principles

- **Workspace Isolation:** Agent file operations stay scoped to the active project folder and block path traversal.
- **Permission Gates:** Destructive commands, elevated actions, and external operations honor user permission settings.
- **Secret Hygiene:** Never commit API keys, tokens, or signing keystores. Keys added inside Kobrix Code remain local to the device.
- **Hardened Releases:** Release builds enable R8 shrinking/obfuscation and avoid bundling plaintext prompt playbooks in APK assets.

We aim to acknowledge valid security reports within **72 hours** and share a fix or mitigation plan as quickly as possible.
