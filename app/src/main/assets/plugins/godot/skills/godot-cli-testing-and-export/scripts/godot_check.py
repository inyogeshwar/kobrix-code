#!/usr/bin/env python3
"""Locate a Godot 4 executable and validate GDScript files headlessly."""

from __future__ import annotations

import argparse
import os
import shutil
import subprocess
import sys
from pathlib import Path


def find_godot(explicit: str | None) -> str | None:
    if explicit:
        return explicit if Path(explicit).exists() or shutil.which(explicit) else None
    for env_key in ("GODOT_BIN", "GODOT4_BIN", "GODOT_PATH"):
        val = os.environ.get(env_key)
        if val and (Path(val).exists() or shutil.which(val)):
            return val
    for candidate in ("godot", "godot4", "godot_console", "godot.exe", "godot4.exe"):
        found = shutil.which(candidate)
        if found:
            return found
    return None


def collect_gd_files(project_dir: Path, skip_addons: bool) -> list[Path]:
    files: list[Path] = []
    for path in sorted(project_dir.rglob("*.gd")):
        rel = path.relative_to(project_dir)
        if any(part.startswith(".") for part in rel.parts):
            continue
        if skip_addons and rel.parts and rel.parts[0] == "addons":
            continue
        files.append(rel)
    return files


def main() -> int:
    parser = argparse.ArgumentParser(description="Headless Godot 4 project & GDScript checker")
    parser.add_argument("--project", default=".", help="Path to directory containing project.godot")
    parser.add_argument("--godot", default=None, help="Path or command name for Godot binary")
    parser.add_argument("--include-addons", action="store_true", help="Also check .gd files under addons/")
    args = parser.parse_args()

    project_dir = Path(args.project).resolve()
    if not (project_dir / "project.godot").is_file():
        print(f"ERROR: project.godot not found in {project_dir}", file=sys.stderr)
        return 2

    godot_bin = find_godot(args.godot)
    if not godot_bin:
        print(
            "ERROR: Godot executable not found. Pass --godot <path> or set GODOT_BIN.",
            file=sys.stderr,
        )
        return 2

    gd_files = collect_gd_files(project_dir, skip_addons=not args.include_addons)
    print(f"Using Godot: {godot_bin}")
    print(f"Checking {len(gd_files)} GDScript file(s) in {project_dir}...")

    failures = 0
    for rel in gd_files:
        res_path = "res://" + rel.as_posix()
        cmd = [godot_bin, "--headless", "--path", str(project_dir), "--check-only", "--script", res_path]
        proc = subprocess.run(cmd, capture_output=True, text=True)
        if proc.returncode != 0 or "SCRIPT ERROR:" in proc.stderr or "Parse Error:" in proc.stderr:
            failures += 1
            print(f"[FAIL] {res_path}")
            if proc.stdout.strip():
                print(proc.stdout.strip())
            if proc.stderr.strip():
                print(proc.stderr.strip(), file=sys.stderr)
        else:
            print(f"[OK]   {res_path}")

    if failures:
        print(f"\nCompleted with {failures} failing script(s).", file=sys.stderr)
        return 1
    print("\nAll checked GDScript files passed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
