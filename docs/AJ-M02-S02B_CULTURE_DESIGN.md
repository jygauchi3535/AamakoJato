# AJ-M02-S02B — JatoCulture and JatoDesign
Version 2.0.0-dev.5. All operations remain local and simulated.

## Culture
Registered Nepal and Japan demo devices default to their corresponding cultural scenery (Device location theme). The technical scene remains the default for virtual/unrecognized regions. Users can override either theme without changing device UUID or registered country. Both panels of config/culture-scenes.png are original generated concept scenery created for this release: Nepal-inspired pagoda and Himalayan village, Japan-inspired temple and Mount Fuji landscape. They are not photos of the actual device, actual current location, evidence of deployment, or a historically validated site. The renderer reads the local asset offline; if missing it draws simple original scenic illustrations. No Internet retrieval during operation.

## Design
Design tab shares the selected device and uses the same live snapshot and parametric artwork renderer as Digital Twins and Commands. It does not start another simulator or timer. User may change culture, four stone color presets, proposed diameter (20–60 cm), thickness (4–18 cm), left/right dashboard layout, and cultural story (up to 240 characters). Bounds are illustrative display-model limits, not certified physical dimensions. The Design tab previews a draft, retaining valid unsaved drafts per device until application exit. Save & apply increments that device's design revision and updates the existing operational dashboard; Discard draft restores the saved version. Other Jatos are unchanged. Culture/story is a user-selected presentation setting separate from the registered device location and command identity.

Profiles are persisted locally next to the simulation properties in config/design-profiles.local.properties, keyed by the stable device UUID. The Java repository writes a temporary file in the same directory and atomically replaces the local profile file; a write error leaves the running profile unchanged and reports failure. Run one writer instance per project. The file is gitignored, excluded from releases, and preserved by the existing staged-overlay installer. Back it up if transferring local appearance settings. Corrupt input is rejected rather than silently reset.

## Physical reference: manual geometric alignment experiment
The optional Physical reference checkbox enables recording the user-observed stone color, diameter and thickness. These values are unverified manual observations, separately persisted from proposed geometry. The editor displays signed proposed-minus-reference size differences; its comparison tooltip indicates whether the selected color agrees with the reference. Match reference copies the recorded dimensions and color into the virtual draft only; Save & apply is required to publish the change locally. No automatic physical adjustment, mechanical model, CAD, colorimetry, calibration, scan, camera-based inference or 3D reconstruction is performed. No dimensions were inferred from the uploaded whiteboard circuit photos. The diagram is schematic and the rotating/fixed stones are rendered using proportional preview geometry; supports, hopper and motor remain schematic. Design updates must not modify actual or simulated RPM/load/energy/batch state. Physical-to-virtual calibration and future virtual-to-physical design proposals require a measured record with provenance, timestamp, units, uncertainty, and safety/engineering review.

## Acceptance
1. Open Japan demo twin and Nepal demo twin: confirm different offline cultural scenes.
2. Open Design, choose device, change cultural theme/color/diameter/thickness and layout. Draft should preview but not affect the operational dashboard until Save & apply.
3. Save & apply, switch Commands/Digital Twins and confirm same appearance and operating state. Other devices remain unaffected.
4. Enter separately measured reference values, compare differences, Match reference and Save & apply. Matching updates only visual proposal.
5. Close/reopen the app. Confirm saved per-device design revision, story, layout and reference are restored.
6. Restart a grinding batch, switch views; profile remains unchanged and only explicit reload/start operations affect the simulation.
7. Inspect verification log and git status. No local profile file should appear as tracked/untracked.

Run from v2.0:
    python tools/python/run_jato_twin.py --verify-only --render
    python tools/python/run_jato_twin.py

Next: AJ-M02-S02C JatoMusic (user-provided local audio and independent playback controls); no music is bundled in S02B. Follow with offline JatoVoice, JatoVision, physical integration and measured geometric synchronization. Voice/gesture, music playback, actual camera/physical integration and Windows audio output are outside the S02B verification scope.
