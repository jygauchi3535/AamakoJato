# AJ-M02-S02 — Intelligent Multimodal JatoTwin preview
Version: 2.0.0-dev.3. Development date: 2026-12-25.

## Delivered
- Java 21-compatible standalone application, same Git root and demo IDs.
- Coffee, rice, wheat, corn, masala, others (generic synthetic profile).
- Extra fine, fine, medium, coarse, extra coarse; stationary recipe selection.
- Material and fineness affect synthetic throughput, current, energy and procedural audio. They are NOT machine specifications, validated particle sizes, calibration data or measured acoustic signatures.
- Stop -> wait for STOPPED -> Resume preserves remaining load, time and energy. Completion -> Restart batch reloads previous **virtual** mass and resets batch counters. Reload grain / reset applies the chosen new mass; zero load blocks start.
- Selected twin sound enabled by default at 35%; mute in header and adjust volume on Acoustics tab.
- New Video tab: choose exact device ID, Import recording, select an existing local MP4/MOV/AVI/MKV/WebM/M4V file, then Play recording. Java asks the installed desktop player to open it. This is a session-only reference, not a copy, embedded decoder, live stream, synced replay, verified provenance or video-analysis implementation. Removing a link does not remove the files.
- New Commands tab: local typed exact device ID or device UUID followed by START, STOP, RESTART or STATUS. START does not implicitly refill a completed batch; RESTART is explicit. Commands reach the same binding/model as GUI controls. Device location or fuzzy search is not an actuation target. No network listener or real actuation is present.
- Existing demo bind and unbind are stand-in simulation only. Material and fineness are backend-local; binding switches to its own stationary recipe/state. No operation transfers to physical hardware.

## Synthetic coefficients (illustrative experiment scenarios)
At 60 rpm, base throughput is configured in config/twin-simulation.properties. Multiplicative material and fineness factors are defined in GrainProfile.java and GrindingFineness.java; changing them requires rebuilding. They are deliberately uncalibrated. Current models multiply running load by both factors, and sound uses independent texture and fineness brightness factors. The default Coffee/Medium retains S01 behavior.

| Material | Throughput multiplier | Running grain-load multiplier |
|---|---:|---:|
| Coffee | 1.00 | 1.00 |
| Rice | 1.12 | 0.88 |
| Wheat | 1.05 | 0.93 |
| Corn | 0.77 | 1.18 |
| Masala | 0.84 | 1.12 |
| Others | 1.00 | 1.00 |

| Fineness | Throughput multiplier | Running grain-load multiplier |
|---|---:|---:|
| Extra fine | 0.50 | 1.30 |
| Fine | 0.72 | 1.15 |
| Medium | 1.00 | 1.00 |
| Coarse | 1.22 | 0.90 |
| Extra coarse | 1.45 | 0.80 |

## Scope and proposed architecture
GUI and typed commands -> local command boundary (exact device identity + action) -> JatoBinding -> JatoSimulator.
A future authorized service must provide authenticated session/user/device scope, expiring and replay-resistant commands, an acknowledgement path, fault handling and local safety enforcement. Unassigned twin remains virtual. A physically assigned twin must show actual measured feedback; loss of connection is not a simulated successful stop. Voice and gesture adapters must produce proposed intents, not direct motor signals. Voice and gesture alone must not authorize physical start. Actual device start/stop and physical fineness adjustment are blocked pending prototype and safety review; no firmware changes yet.

Future local voice: microphone -> wake/activation -> offline recognition -> intent and exact device selection -> user confirmation and command authorization. Future gesture: camera -> local gesture classifier -> deliberate, bounded command proposals. Manual UI and physical controls are retained. Future camera: USB webcam or authenticated local camera -> edge timestamped video -> local video transport -> device-linked UI. Research synchronization needs common timestamps and measured telemetry/audio, plus session/batch IDs and uncertainty; camera feeds and audio are separate from device commands. Video is opt-in and should not be broadcast to every fleet client. Future Jyaguchi-Next OTO service integrates discovery, signed delivery/local client execution and authorized device command/data interfaces, not yet implemented.

## Verification and test workflow
Run from v2.0:
    python tools/python/run_jato_twin.py --verify-only --render
    python tools/python/run_jato_twin.py
The Python script compiles and verifies Java (no Python runtime service), and launches the GUI. Gradle configuration also includes api Java sources. The release uses Java 21-compatible source; headless tests here run with Java 21. Check Windows playback and interaction locally; no camera or physical CNC/motor was connected in verification.

Manual acceptance:
1. Select Corn / Extra fine and reload 1 kg; run, stop mid-batch, wait for STOPPED, resume. Check remaining kg does not reset on resume.
2. Wait for completion and click Restart batch; previous virtual load appears and counters reset. Test Coarse and Masala in separate batches.
3. Mute/unmute, observe different sound texture as load and recipe change.
4. Commands: enter exact ID and STATUS, START, STOP; check only target state changes. At completion issue RESTART.
5. Video: attach one local recording to JP demo record and another to NP; play and remove link with original files intact.
6. Review git changes, verifier logs and commit only after local checks.

Future gates: offline voice, camera stream, gesture adapter, authenticated virtual remote command transport, then bench-verified physical controller and bidirectional physical twin. Later OTO service packaging, fleet load testing and mMTC research. No mMTC validation claimed.
