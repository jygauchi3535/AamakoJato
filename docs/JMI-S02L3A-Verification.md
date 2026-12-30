# AJ-M02-S02L3A / JMI 0.2.1 — verification

Tested with Java 21 and Python 3 in the local Linux environment, using actual Java classes and deterministic fixtures. All five counted suites passed (360/360):
- Baseline structure/configuration: 15/15
- JMI Java: 57/57 (also repeated in independent framework)
- Python synthetic inference contract: 8/8 (also repeated independently)
- Simulator/headless UI: 67/67
- Fleet, binding, design and integration: 213/213

Additional language/media, portable profiles and actual Jato adapter checks passed. Actual adapter used the production registry and router to start and stop a real simulated twin with 66% gesture and voice intents. 64%, dry-run and the adjusted threshold rejected. Test-only/cancelled voice callbacks did not actuate; gesture arm changes disarm; sustained hold, neutral release and one-shot behavior tested. Independent framework compiled and ran its own 57 Java + 8 Python checks without any Aamako Jato code.

This is not a live Windows hardware test. Model accuracy, physical webcam and enlarged desktop preview, Windows microphone/speaker/speech engine behavior, speech in actual language environments, false positive rate and physical actuation are not validated. Speech recognizer remains Windows System.Speech English/Japanese; other languages still use localized text/gesture. The underlying MediaPipe model is unchanged. No real device actuation is enabled. Historical external firmware bytes were not supplied. The 65% Jato defaults are design choices for explicitly armed simulation, not measured accuracy thresholds. Adjustments are session-only. No performance or safety certification.
