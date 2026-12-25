# AJ-M02-S02C — Educational Jato builder
Version 2.0.0-dev.6. AJ-M02 incremental UI/simulation preview. Standalone Java-first, local-only. No physical actuation, network access or third-party services.

## Virtual-device workflow
- Select Design, and choose an existing Japan or Nepal device, or choose New virtual Jato.
- Create a named virtual-only device with country, site and a generated unique device ID and stable device/twin UUIDs. The local builder registers it across Fleet, Devices, search, Commands, Telemetry and Digital Twins. Local builder definitions persist between runs. Limit: 100 locally created devices and eight simultaneous open twin tabs.
- Select its cultural theme, stone color, proposed diameter/thickness, layout and optional custom story. Save & apply publishes the design profile to its existing shared twin. Design options are visual and do not change simulated mechanics, safety, or real geometry. Background choices are the built-in scene presets, not a custom image file importer.
- Each device has independent batch state. Design, Commands and Digital Twins work on the same selected device and state. They do not create extra simulators.
- Start simulation is enabled for idle, loaded devices; Stop requests deceleration. Wait for STOPPED (zero RPM), then Resume. If the batch reaches COMPLETED (grain depleted), Restart batch reloads the previously configured simulated batch and starts it; explicit Reload grain resets the selected batch. A new device starts with its own synthetic load. The text command RESTART is also available for a completed batch. Never use reload or restart to represent an unverified physical hopper.
- To reproduce the earlier reported issue: start the Japanese default device, stop before grain depletion, wait for STOPPED, select Nepal in Design, start Nepal, select Japan again and Resume. Confirm separate grain/RPM state. Let Japan finish and Restart batch. Repeat in Commands and Digital Twins; all reflect the same state. Confirm no other device changes on start/stop.

## Culture and expert narratives
Two original illustrative scenery images per country (Nepal/Japan), stored offline in the two config/culture-scenes*.png files. Default dwell time 18 seconds per scene with a 2-second crossfade. Settings enables/disables rotation and sets a 10–180 second scene duration. The cultural cycle does not depend on grinding motion. Scenes are schematic/generated context, not actual photos or verified site histories.

In Settings choose nation and scene, enter a chapter title, expert/contributor name, optional source/reference and narrative. Save narrative & settings. Design shows the current chapter; the operational twin's Story button opens the current chapter. The next scene will use its own chapter. The editor stores self-reported contributor attribution; there is no expert identity authentication or editorial review system. The starter has no invented historical claims. Educators should provide and validate their own historical text.

## Optional listening
Grinding synthesis remains independent. In Music select a device, choose an authorized local uncompressed PCM WAV, AIFF or AU file (up to 50 MiB), Play with volume and optional looping, Pause or Stop. No bundled music, streaming, third-party voice/music service, or autoplay. File associations are local session-only; choose again after restarting. A compatible OS Java Sound mixer and file format are required. For acoustic experiments turn music off to avoid contamination from speakers/microphones. Actual OS playback requires manual testing.

## Learning Lab
Choose a device and a discipline: electronics, IoT, programming, networking, or AI. Follow a suggested exercise, capture samples and export a new CSV with device UUID, design revision, batch, material/fineness, time, state, RPM, grain, current, energy, and explicit SYNTHETIC data-source marker. This is a first teaching scaffold, not a circuit solver, network packet simulator, or trained AI diagnostics system. The exported samples are suitable for introductory synthetic-data exercises; not a validated physical dataset.

## Local files and reproducibility
- config/lab-settings.local.properties stores local virtual identities, scene timing and narratives (ignored by Git).
- config/design-profiles.local.properties stores per-device visual profiles and manual physical references (ignored by Git).
- Both are portable project-relative local settings, excluded from release zip and preserved by the staged-overlay installer. Back them up for transfer; use one running writer per project.
- Learning Lab CSV files should be saved into an ignored local experiment location or independently reviewed before committing.
- New Java functionality uses existing layered registry, command router and model. Python is the existing build, verification and installation automation, not the application runtime.

## Verification and next stage
Run from the version root:
    python tools/python/verify_baseline.py
    python tools/python/run_jato_twin.py --verify-only --render
    python tools/python/run_jato_twin.py

Headless tests cover simulated batch restart/resume and cross-device selection, scene rotation model, local persistence, creation, search, icons, narrative editor, capture, and shared state. Windows interactive use and actual sound playback/export file selection still require manual acceptance. No hardware is connected.

Proposed AJ-M02 follow-on: component library and canvas (stone, motor, relay, controller, sensors, gateway), typed visual connections and validation, progressively add electrical, network and control models with reproducible teaching experiments. Later: user-supplied backdrop files, authenticated contributor workflow, offline voice and gesture, hardware calibration and the Jyaguchi-Next service/OTO integration. Do not equate this preview with physically validated CPS, a full engineering simulator, or mMTC performance evidence.
