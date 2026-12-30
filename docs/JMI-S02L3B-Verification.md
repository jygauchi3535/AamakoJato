# AJ-M02-S02L3B · Aamako Jato 2.0.0-dev.21 · Jyaguchi-JMI 0.2.2

## Regression validation

Local Linux environment, Java 21 and Python 3.12. Counted application checks:

| Suite | Passed |
|---|---:|
| AJ-M00/M01 structure and configuration | 15/15 |
| JMI Java (compiled combined JAR) | 75/75 |
| Python synthetic classifier output contract | 9/9 |
| Full Swing → Jato adapter → router → actual simulator with injected frames/events | 13/13 |
| Headless simulator/UI | 67/67 |
| Fleet, binding, culture, design and integration | 213/213 |
| **Total** | **392/392** |

Independent JMI 0.2.2: 75/75 Java and 9/9 Python checks pass (repeat, not counted
again above). Language/media and portable profile checks and compilation passed.

Evidence: mixed-confidence 68/64% same-category gesture started the actual
simulated twin without a manual button; 65% open palm stopped it. Brief dips
within the policy tolerated; repeated unstable scores, deep/prolonged dips,
mixed poses, low final frame, stale stream, unarmed/test and latched repeat are
blocked. Empty batch shows the actual routed rejection. No-match speech event
does not actuate; recognized 65% voice START/STOP dispatched via the actual
application adapter and simulated twin. Later no-match preserves last outcome.
The Java speech protocol parser and injected callbacks were tested, not the
Windows speech process.

## Preservation and limitations

- S02L3A application archive source checksum:
  7750a577b796a83eb079abc9ccea21cfc4c9ec808541c8b0c866e22f090b5a8f.
  All original application archive entries retained; the family photo is
  byte-identical. No device firmware or physical actuation introduced.
- No MediaPipe model change or actual recognition model accuracy study.
  Settings (850 ms hold, 400 ms neutral, 5 strong frames, 75% qualifying,
  mean ≥ threshold, 2.4 s / 128-frame window, 8-point / 250 ms dip tolerance,
  500 ms frame-gap reset) are proposed simulation settings, not validated
  operational safety thresholds or measured accuracy. Strict programmatic
  gate retained by default; UI opts into smoothing.
- No Windows workstation camera, microphone, System.Speech language or
  recognizer settings, physical speaker, native PowerShell execution,
  live false accept/reject rate or measured latency verified. No-match is
  diagnostic only; it does not distinguish silence from rejected speech or
  install missing resources. Physical actuation remains disabled.
- JMI package includes reusable sources, locale packs and newly built 0.2.2
  JARs; it excludes Aamako Jato app code and private family media.
- Keep the Aamako Jato package private. Preserve .git, local configs,
  .venv and models when updating. Existing Windows installation procedures
  must be run and verified locally. No new speech language was added.
