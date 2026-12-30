# AJ-M02-S02L3 / JMI v0.2.0 verification

Release version: 2.0.0-dev.19; exact S02L2 baseline recovered and retained.
Linux OpenJDK 21 and Python 3.12.

- Baseline verification: 15/15 passed (historical raw source bytes not supplied).
- JMI Java integration: 49/49 passed.
- Python classifier-result contract: 8/8 passed with synthetic results.
- Simulator/UI: 67/67 passed.
- Fleet and application regressions: 213/213 passed.
- Total counted unique checks: 352/352.
- Independent framework build: repeated JMI 49/49 and Python 8/8 (not counted twice).
- Six locale and portable profile checks passed.
- Child-process transport decoded three actual JPEG fixture frames.
- Simulated continuous camera callback: auto-start, explicitly disarmed
  preview, sustained gesture only after arming, one dispatch, cancellation.
- Jato routing: bound endpoint, wrong target, low confidence, dry run and
  RESTART blocked; START and STOP on unassigned simulation passed.
- Private family media unchanged, physical actuation configuration false.
- Actual webcam, Windows driver, MediaPipe packages, model download,
  model initialization and live classifier accuracy NOT tested here.
  setup_gesture.py gives a real model inference check on the target PC.
- No head nods, swipes or full-body gestures in this release.

## Baseline integrity

Baseline SHA-256: a329a7b145acda0690426bc8c477b49e918ead9d39fb241123b3975fac0ce4b0

All 162 S02L2 entries retained; 22 baseline files modified.
