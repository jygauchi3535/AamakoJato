# AJ-M02-S01 — Global CPS console, identity discovery and JatoSound

Release 2.0.0-dev.2. Local prototype only. No physical control, credentials, remote endpoints, native mMTC access network or OTO provider integration is present. All measurements, device records, locations, demo endpoint availability and audio signals are synthetic. Previous S00 simulation functionality is retained.

## Install
Download the full release ZIP into Aamako-Jato/temp, then run the existing root tools/python/install_aj_package.py with --package, --version v2.0, trusted --sha256 and --update. The existing repository must be clean. The installer preserves a timestamped backup and Git history. Review and commit only after successful local testing. No automatic commits.

## Launch and verification
From v2.0:
```powershell
python .\tools\python\run_jato_twin.py
```
This compiles Java, runs 28 simulator/UI checks and 40 registry/binding/synthesis/console checks, then opens Swing. Java Sound is local. Use Enable sound in the header to opt in; only the selected twin is audible. Volume is adjustable in Acoustics. No external services, downloaded dependencies or physical hardware are required. If the audio output device is unavailable the app continues in silent mode with an explanation in the status bar.

For headless testing and rendering:
```powershell
python .\tools\python\run_jato_twin.py --verify-only --render
```
Gradle alternative: `gradle --offline verifyTwin verifyFleet` and `gradle --offline run`.
The available packaging environment compiled and tested Java 21 (compiler module). Gradle and full interactive Windows/Java 26/audio-device playback require verification by the user.

## Navigation
- Fleet Overview: counts of registered local demo Jatos, running virtual twins, emulated binding and unavailable demo endpoints; browse geographical groups.
- Device Explorer: registry search by alias, exact UUID, twin alias/UUID, country/site or demo endpoint; select through location tree and view identity details; double-click or Open digital twin. Enter an exact ID in the global search to jump to that workspace.
- Digital Twins: up to eight open tabs (four configured records); independent state and grain/RPM. Closing a workspace does not silently stop its simulation; reopen it or use telemetry to find it. Only selected workspace is audible.
- Telemetry: local synthetic snapshots for all demo devices.
- Acoustics: selected audio source, grain timbre, RPM/grain context, volume and explicit synthetic limitation.
- Events: local bounded in-memory event list.

## Demonstration identities
JATO-JP-000001, JATO-NP-000001, JATO-NP-000002, JATO-SIM-000001. Stable fictional device and twin UUIDs are configured in config/fleet-demo.properties. The two first devices have local emulated endpoints available, the second Nepal endpoint is marked offline and the simulation-only record has no endpoint. Unassigned twins all operate locally and independently regardless of stand-in availability. No global network or physical deployments.

## Try the assignment workflow
1. Search JATO-JP-000001 and open its twin. Start simulation; confirm rotation, grain consumption and sound if enabled.
2. While the first runs, search JATO-NP-000001 and open/start its independent twin. Switch between tabs and examine Telemetry.
3. Stop the first; wait for zero RPM and STOPPED. Select Bind demo endpoint. Its corresponding stand-in's own synthetic state appears; no automatic start. Try Start/Stop with bound demo mode.
4. Stop, wait for zero RPM and select Unbind. The previous independent virtual state is restored. Bind/unbind is disabled while moving. Attempt to bind JATO-NP-000002; the offline stand-in is unavailable.
5. Stop, reload a small grain mass and select another grain sound profile. Start again and listen for synthetic changes as grain is depleted. Profile currently changes timbre, not validated grinding kinetics. Speed changes during acceleration/deceleration.
6. Toggle audio off. Confirm the app remains operational.

## Implementation boundaries
- JatoRegistry uses a static local fixture with stable UUIDs, human aliases and unique twin/endpoint IDs. No production registry or worldwide location access.
- JatoBinding owns two wholly local simulated backends. An emulated bind routes commands to the corresponding stand-in only. This is not device discovery, live telemetry or a physical-driver implementation.
- JatoSound's Java PCM synthesizer combines nonmusical motor, stone and granular noise components; signal varies with simulated RPM, selected grain profile and remaining quantity. No recording, external sound asset, speech recognizer or acoustic classifier is used.
- Actual sound signatures must be measured/calibrated with microphone and synchronized physical sensors. Physical binding requires device authentication, hardware feedback, fail-safe handling and independent safety interlocks.
- This preview is intentionally advanced before the complete AJ-M02 architecture gate; hardware assessment AJ-M01 remains pending. Scalable network registry, paging, real physical control, replay and OTO service delivery are later work.
