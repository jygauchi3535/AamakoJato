# AJ-M02-S02E — Physical Component Studio
Development version 2.0.0-dev.8. Standalone Java-first simulation; Jyaguchi-Next v3.0 integration remains a future milestone.

## JatoLab Studio
- Physical (default) shows individual original illustrative device images rather than rectangular block cards: stone, hopper, DC motor, driver, relay, microcontroller, power supply, RPM sensor, acoustic sensor, load sensor, edge gateway, Jyaguchi client. The images are generated concept illustrations, not actual product photos, scaled CAD, or verified device measurements.
- Schematic view retains engineering blocks. Both views represent the same graph, UUIDs, notes, and typed links. Changing display mode does not alter the graph.
- Load example includes a visually aligned hopper, stone and motor. For a custom graph, connect the hopper and motor to the stone, select the stone (or have exactly one stone), click Align grinder, and Save assembly. The alignment moves only the stone and its connected mechanical components. It refuses ambiguous or missing attachments. Existing custom assemblies are not automatically rearranged.
- Use the palette, drag-and-drop, Connect, Inspector, Fit/zoom, and Save assembly as before. The diagram does not calculate actual wiring, collisions, torque, electrical conditions, or mechanical safety. It is not yet a graph-to-operational-twin compiler.
- Original transparent component atlas: config/lab-parts-atlas.png. A missing image triggers the schematic fallback.

## Cultural slideshow
- A separate 100 ms Swing presentation timer measures monotonic elapsed time, independently of the motor simulation timer. It runs while idle, active, stopped, or completed. The images are cached at the rendered size to avoid repeated rescaling during animation; there are two original illustrated scenes per Nepal and Japan, with a gradual crossfade.
- Fresh configurations default to automatic rotation every six seconds; existing explicitly saved settings are preserved. The interval can be changed from 3 to 180 seconds.
- Digital Twins, Commands and Design now show Auto, seconds, Next scene and the current scene/countdown. Set Auto on and choose six seconds to test during a single demo batch. No reloading or stopping is needed. The shared scene clock also works while the user switches devices. Country-specific settings still resolve from the design profile; Technical view does not show a slideshow.
- Expert narratives remain editable and are not replaced by inline playback changes. Previous scene intervals may have been too long for a 25-second batch, or automatic rotation may have been disabled; the exact Windows cause was not diagnosed.
- Scenes remain cultural illustrations rather than actual live footage.

## Verification and acceptance
Run from the version repository:
    python tools/python/verify_baseline.py
    python tools/python/run_jato_twin.py --verify-only --render

The installer must verify the expected release identity, SHA-256 and installed bytes before launch. Check the title/header, choose a Nepal/Japan twin, enable Auto and set 6 seconds. Start a simulation, verify that several backgrounds appear during the batch, and check that the slideshow continues after completion. In JatoLab Studio load the example and switch Physical/Schematic; drag and align components; save and reopen. On an actual Windows desktop test native drag-and-drop, timing, sound, and appearance separately. Headless tests are not equivalent to Windows GUI or real hardware validation.
