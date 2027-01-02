---
name: kobrix-release-manager
description: Mandatory workflow for building, signing, verifying, and publishing Kobrix Code Android releases from any laptop, phone, or AI agent without causing APK package conflicts or data loss.
---

# Kobrix Code — Conflict-Free Release & Signing Skill

Apply this skill **every time** you build, sign, tag, or publish a release of **`kobrix-code`**.

> **CRITICAL RULE:** Existing users store chats, settings, skills, and Linux bootstrap data on-device.  
> If you publish an APK signed with a **different key** (such as a debug key or newly generated keystore), Android rejects the update with **"package conflicts with an existing package"** and forces users to uninstall and lose their data.

---

## 1. Non-Negotiable Release Identity

| Field | Exact Required Value |
|---|---|
| `applicationId` | `com.kobrix.code` (never change) |
| Keystore file path | `app/release.jks` (gitignored — obtain from private Google Drive vault) |
| Key alias | `kobrix` |
| Expected Certificate `SHA-256` | `F5:6E:13:FA:C2:B1:69:33:54:60:67:01:C3:AB:B3:05:A4:1D:8D:3D:B7:6D:B5:40:9A:97:A0:D4:7C:50:0D:8F` |
| Expected Certificate `SHA-1` | `AC:BA:3B:D2:F5:BF:A7:28:38:C8:11:EA:F6:75:C3:37:37:62:F1:32` |
| Env vars | `KOBRIX_STORE_PASS`, `KOBRIX_KEY_ALIAS`, `KOBRIX_KEY_PASS` |

- **NEVER** generate a new `release.jks`.
- **NEVER** publish a debug-signed APK.
- **NEVER** commit `release.jks`, `keystore.properties`, `local.properties`, or raw passwords to Git.

---

## 2. Pre-Flight Check (Any Laptop, Phone, or New Agent)

Before running `assembleRelease`:

1. Confirm `app/release.jks` exists locally:
   - Windows PowerShell: `Test-Path app\release.jks`
   - Linux/macOS/Termux: `test -f app/release.jks && echo OK || echo MISSING`
2. If **MISSING**, **STOP immediately**. Ask the user to download `release.jks` from their private Google Drive folder (**`Kobrix Code - Release Vault`**) and place it at `app/release.jks`.
   - Do **NOT** continue building a release APK without it, because `app/build.gradle.kts` falls back to `debug` signing when `app/release.jks` is absent.
3. Verify `app/release.jks` is NOT tracked by Git:
   ```bash
   git status --short
   ```
4. Verify the keystore matches the official fingerprint (using password from env var, never echoing it):
   ```bash
   keytool -list -v -keystore app/release.jks -alias kobrix | grep -E "SHA1:|SHA256:"
   ```
   Confirm `SHA256:` exactly matches:
   `F5:6E:13:FA:C2:B1:69:33:54:60:67:01:C3:AB:B3:05:A4:1D:8D:3D:B7:6D:B5:40:9A:97:A0:D4:7C:50:0D:8F`

---

## 3. Version Bump Checklist

In `app/build.gradle.kts`:
- Increment `versionCode` by **+1** (must be strictly higher than the previous live release).
- Update `versionName` (e.g., `"1.8.6"` → `"1.8.7"`).

Update matching user-facing release strings only where applicable:
- `README.md` (APK badge & size)
- `docs/banner-dark.svg` & `docs/banner-light.svg` (if APK size changed)
- `docs/index.html` (download badge & version)

Keep git author email set to GitHub noreply email (`111217412+inyogeshwar@users.noreply.github.com`).

---

## 4. Sequential Build & Test (Never Combine Commands)

Run unit tests and release build **separately and sequentially** with `--no-daemon`:

**Windows PowerShell:**
```powershell
.\gradlew.bat testDebugUnitTest --no-daemon
.\gradlew.bat assembleRelease --no-daemon
```

**Linux / macOS / Phone PRoot:**
```bash
./gradlew testDebugUnitTest --no-daemon
./gradlew assembleRelease --no-daemon
```

Output APK: `app/build/outputs/apk/release/app-release.apk`

---

## 5. Mandatory Post-Build Signature Gate

**Before uploading to GitHub Releases**, verify the APK signature:

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

Required result:
- `Signer #1 certificate SHA-256 digest: f56e13fac2b1693354606701c3abb305a41d8d3db76db5409a97a0d47c500d8f` (case-insensitive, colons ignored)

If it does **NOT** match → **ABORT release immediately** and check `app/release.jks`.

---

## 6. Publish Release & Post-Release Check

1. Commit code & docs changes, push to `origin main`.
2. Create GitHub Release with `gh`:
   ```bash
   gh release create v<versionName> app/build/outputs/apk/release/app-release.apk \
     --title "Kobrix Code v<versionName>" \
     --notes "<concise changelog>"
   ```
3. Verify the APK asset size and download URL are live:
   ```bash
   gh release view v<versionName> --json tagName,assets
   ```
4. Update `currentVersionName` / `currentVersionCode` in the private Drive vault's `release-metadata.json` when convenient.
