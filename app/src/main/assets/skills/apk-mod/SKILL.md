---
name: apk-mod
description: Inspect, reverse-engineer, patch smali/resources, rebuild, zipalign, and sign Android APKs inside Ubuntu PRoot using Craft Anything, REA, apktool, and apksigner. Use for authorized APK inspection or custom UI/mod additions.
---

# APK Inspection & Patching

1. **Inspect structure first:** Unpack with `apktool d -f <target.apk> -o out_dir` or use REA / `aapt2 dump badging`. Never blindly patch register counts.
2. **Check Dalvik register safety:**
   - Match `.locals` / `.registers` carefully whenever adding `invoke-*` calls in smali.
   - Avoid `VerifyError` by keeping `p0..pN` parameter registers intact and guarding optional hooks with `try/catch`.
3. **Self-contained overlays:** Draw custom floating/glass UI via Android `Canvas` / `Paint` / `WindowManager` or Activity hooks without breaking target `R$id` resource tables.
4. **Rebuild & Verify:**
   - `apktool b out_dir -o unsigned.apk`
   - `zipalign -p -f 4 unsigned.apk aligned.apk`
   - Sign v2+v3 (`apksigner sign --ks ... --out final.apk aligned.apk`) and run `apksigner verify --verbose final.apk`.
