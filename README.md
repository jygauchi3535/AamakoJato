# Aamako Jato v2.0 — AJ-M02-S02G Materials and Drive

2.0.0-dev.10 · 2026-12-26 · Simulation only. See [Materials and Drive](docs/AJ-M02-S02G_MATERIALS_AND_DRIVE.md) for the new controls.

## Earlier releases

## AJ-M02-S02F Rotatable components and graph-driven assembly simulation

From the project root, run `python tools/python/run_jato_twin.py` to compile and verify the Java simulation and open the tabbed Swing console. See docs/AJ-M02-S02F_ASSEMBLY_SIMULATION.md for graph compilation, component orientation and isolated design testing. See docs/AJ-M02-S02E_PHYSICAL_STUDIO.md for realistic illustrative components, schematic mode, assembly alignment, and independent background playback. See docs/AJ-M02-S02D_JATOLAB_STUDIO.md for the earlier conceptual assembly and modern console. See docs/AJ-M02-S02C_EDUCATIONAL_BUILDER.md for device creation, shared controls, cultural scene rotation, expert narratives, local music and the Learning Lab. See docs/AJ-M02-S02B_CULTURE_DESIGN.md for the earlier visual profiles and manual physical reference. See docs/AJ-M02-S02A_SHARED_WORKSPACE.md for the synchronized Commands/Digital Twins update and docs/AJ-M02-S02_MULTIMODAL_PREVIEW.md for recipes, recordings and future integration. Previous S01 documentation is historical. All telemetry is synthetic, and no physical control or network connection exists. The user requested this UI preview before the complete AJ-M02 hardware and interface gate.

Aamako Jato is a standalone local-first CPS with a synchronized digital twin (JatoTwin). It will subsequently become the first physical OTO-CPS reference implementation in Jyaguchi-Next v3.0, for application/service-layer mMTC research.

## Start on Windows

Extract to your chosen project directory. Example: E:\projects\research\dev\Aamako-Jato\v2.0 (the directory is a choice, not an implementation dependency). Open PowerShell in the extracted Aamako-Jato-v2.0 folder, then run:

```powershell
git init
python tools/python/verify_baseline.py
git status --short
```

Review the files before staging and committing. If the folder is already within a Git project, use that existing repository instead of creating a nested repository.

Optional: copy the six original supplied files into a private directory outside any Git repository (or the ignored legacy folder). Verify without extracting, executing, or exposing their contents:

```powershell
python tools/python/verify_baseline.py --legacy-dir ./legacy
```

The verification checks the baseline documents, budget, data contracts and manifest, and compares historical file hashes when the optional directory is provided. It writes local logs; it does NOT validate or energize machinery, compile firmware, verify radio access compliance, or certify physical safety.

## Read next

- docs/PROJECT_CHARTER.md — confirmed objectives and constraints
- docs/ARCHITECTURE.md — layered CPS, JatoTwin and OTO design baseline
- docs/ROADMAP.md — proposed AJ-M00–AJ-M13 reconciliation and gates
- docs/BASELINE_ASSESSMENT.md — source and sketch assessment
- docs/PROCUREMENT.md — provisional procurement and open questions
- config/project.json — project settings and budgets
- config/device-profile.example.json — unresolved pin/voltage and safety configuration; no actuator enabled
- config/legacy-manifest.json — reference names and SHA-256 fingerprints only

The original firmware is intentionally NOT bundled because it contains credentials. Revoke or rotate any active historical credentials. Do not publish the original circuit photos without checking for private information. The configuration example is not a wiring diagram. Use simulation first; physical testing is a separate gated engineering activity.
