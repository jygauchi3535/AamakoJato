#!/usr/bin/env python3
"""Verify AJ-M00/AJ-M01 starter structure and optionally private source hashes.
No hardware IO, network requests, package installation or credential inspection.
"""
import argparse
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]

def run():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-dir", type=Path, help="Private directory containing supplied legacy files")
    args = parser.parse_args()
    checks = []
    def check(label, ok):
        checks.append((label, bool(ok)))
    def load(name):
        return json.loads((ROOT / "config" / name).read_text(encoding="utf-8"))
    for f in ("README.md", ".gitignore", "docs/PROJECT_CHARTER.md", "docs/ARCHITECTURE.md",
              "docs/ROADMAP.md", "docs/BASELINE_ASSESSMENT.md", "docs/PROCUREMENT.md"):
        check(f"Required file {f}", (ROOT / f).is_file())
    project, profile, manifest = (load(n) for n in ("project.json", "device-profile.example.json", "legacy-manifest.json"))
    check("Milestones AJ-M00 through AJ-M13", project["milestones"] == [f"AJ-M{i:02}" for i in range(14)])
    check("Three twin modes", set(project["twin_modes"]) == {"LIVE", "SIMULATION", "REPLAY"})
    check("Default simulation; live actuation disabled", project["default_mode"] == "SIMULATION" and project["live_actuation_enabled"] is False and profile["mode"] == "SIMULATION" and profile["physical_actuation_enabled"] is False)
    check("Unverified device profile cannot authorize actuation", profile["profile_status"] == "UNVERIFIED" and profile["hardware_review_approved"] is False and profile["as_built_pin_mapping"] is None)
    budget = project["budget_jpy"]
    check("Initial budget allocation", sum(budget["items"].values()) == budget["initial"] == 100000)
    check("Additional transport ceiling", sum(budget["mobility_upper_items"].values()) == budget["portability_max"] == 30000)
    check("Original source manifest", manifest["source_count"] == len(manifest["files"]) == 6)
    check("SHA-256 format and simple filenames", all(len(e["sha256"]) == 64 and all(c in "0123456789abcdef" for c in e["sha256"]) and Path(e["filename"]).name == e["filename"] for e in manifest["files"]))
    if args.legacy_dir:
        for e in manifest["files"]:
            p = args.legacy_dir / e["filename"]
            check(f"Historical byte identity {e['filename']}", p.is_file() and p.stat().st_size == e["size_bytes"] and hashlib.sha256(p.read_bytes()).hexdigest() == e["sha256"])
    lines = ["AJ-M00/AJ-M01 BASELINE VERIFICATION", "UTC: " + datetime.now(timezone.utc).isoformat()]
    lines += [f"[{'PASS' if ok else 'FAIL'}] {label}" for label, ok in checks]
    if not args.legacy_dir:
        lines.append("[SKIP] Historical bytes not supplied; use --legacy-dir to verify.")
    failed = sum(not ok for _, ok in checks)
    lines.append(f"Checks: {len(checks)}; Passed: {len(checks)-failed}; Failed: {failed}")
    lines.append("Scope: structure, configuration and optional immutable source hashes. NOT firmware, Git initialization, hardware safety or mMTC validation.")
    logs = ROOT / "logs"
    logs.mkdir(exist_ok=True)
    log = logs / datetime.now(timezone.utc).strftime("AJ-M00-M01-%Y%m%dT%H%M%S-%fZ.log")
    log.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))
    print("Log:", log.relative_to(ROOT))
    return 1 if failed else 0

if __name__ == "__main__":
    sys.exit(run())
