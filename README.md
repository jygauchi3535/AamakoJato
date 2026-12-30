# Aamako Jato AJ-M02-S02L4E · 2.0.0-dev.27

See [gesture acknowledgement and batch notifications](docs/JMI-S02L4E-SMART-INTERACTION.md). JMI 0.3.4; local start/resume gestures use a cancellable 2.5-second countdown popup and per-batch notifications. Voice sequencing and remote wire v3 remain unchanged. Simulation only.

# Aamako Jato AJ-M02-S02L4D · 2.0.0-dev.26

See [voice sequencing and grinding acoustics](docs/JMI-S02L4D-VOICE-TIMING.md). JMI 0.3.3; local spoken START/RESUME/RESTART are deferred until native speech completion; STOP stays immediate. Physical actuation disabled. Remote protocol remains v3.

# Aamako Jato AJ-M02-S02L4C · 2.0.0-dev.25

See [responsive voice interaction](docs/JMI-S02L4C-RESPONSIVE-VOICE.md) for the pinned conversation panel, action-specific visible and spoken replies and matching JMI v0.3.2 protocol v3. Simulation only.

# Aamako Jato AJ-M02-S02L4B · 2.0.0-dev.24

See [remote voice and gesture](docs/JMI-S02L4B-REMOTE-MULTIMODAL.md) for JMI 0.3.1, matched wire v2, installation and acceptance checks. Physical actuation remains disabled.

# Aamako Jato AJ-M02-S02L4A · 2.0.0-dev.23

See [S02L4A distributed interaction](docs/JMI-S02L4A-REMOTE.md) for the new JMI 0.3.0 remote session receiver and home-PC client. Text commands only; local camera/microphone diagnostics do not transmit media.

See [S02L3C live voice feedback](docs/JMI-S02L3C-VOICE-FEEDBACK.md) for microphone, speech, recognition and command diagnostics. Windows live acceptance testing is required.

See [S02L3B gesture smoothing and speech diagnostics](docs/JMI-S02L3B-INTERACTION.md) for the current workflow.
See [S02L3A voice and gesture refinement](docs/JMI-INTERACTION-REFINEMENT.md) for confidence settings and command feedback. Original backend setup and historical thresholds: [Live AI gesture control](docs/JMI-GESTURE.md) and [S02L2 Smart Interaction Center baseline](docs/JMI.md) for reusable voice, gesture and text interaction. Legacy voice setup: [S02L1](docs/VOICE.md).
Open System & Deployment in the menu bar. The choice is saved in config/deployment.local.properties. Only the cultural timer interval is affected. Simulation time, video playback, motor commands and audio are unchanged. See platform/README.md for Java integration.
Bundled Poppins regular and bold support Nepali and Hindi. See config/fonts/OFL.txt. Other scripts use available Java and local system fonts.
Private family edition. Keep the ZIP private. config/family/hand.jpg contains silent frames from Aamako-Jato-Nepal2.mp4 (2–10 seconds). Git excludes this folder. Uncheck Family recording to return to the traditional diagram. The recording follows active simulation time, independent of simulated RPM. On a source-only checkout without the frames the diagram remains available.

Language menu changes navigation and primary twin controls live. Technical panels, messages and commands still use English. For another language copy config/languages/en.txt to a new language tag such as fr.txt, translate only the right side in UTF-8 and restart. The first value is the language name. Missing entries fall back to English. Install appropriate system fonts if text shows as boxes.

# Aamako Jato v2.0 — AJ-M02-S02H • Flour collection

2.0.0-dev.11 · 2026-12-26 · Local simulation only

In Digital Twins or Commands, select Model before starting. After a partial stop use Resume or Reload grain / reset to change models. Restart batch clears output. Each local and emulated session has independent counters. Model selection is in memory. The Design dimensions remain illustrative. Set measured values later there.

- Standard retains the S02G schematic and reports ground mass.
- Aamako Compact shows a bottom outlet and lower bin. Aamako Large shows a side chute and cup. Both use schematic cutaways. A conceptual brush follows the upper stone. A pass at the outlet transfers all accumulated flour into the bin. The particle stream illustrates the transfer. When the hopper empties the final pass precedes deceleration.
- Traditional Nepali shows an automatically driven handle at up to 32 rpm with perimeter collection. No manual input yet. Electric current and energy are zero. Existing audio is synthetic and not a traditional recording.
- In JatoLab Studio choose a motorized preset beside View collection, start a valid assembly test, then click View collection. This is an isolated process view with default geometry. It does not reproduce arbitrary canvas geometry. Manual machines are excluded from electrical graph tests.

The model assumes no loss. Initial load equals remaining grain plus tray plus collected output. Traditional perimeter flour counts as output. Rates, speed and visual proportions are illustrative. Bin capacity and obstructions are not modeled.

Run python tools/python/run_jato_twin.py --verify-only --render for headless checks and preset PNGs in build/jato-twin-preview. Run without flags to verify and launch.

## Release history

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
