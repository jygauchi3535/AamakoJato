# AJ-M02-S02L3C — verification

Aamako Jato 2.0.0-dev.22 / Jyaguchi-JMI 0.2.3 · 2026-12-26

| Suite | Passed |
|---|---:|
| Baseline | 15/15 |
| JMI (Java) | 89/89 |
| Gesture transport (Python) | 9/9 |
| Multimodal adapter | 18/18 |
| Simulator | 67/67 |
| Fleet/UI | 213/213 |
| Total | 411/411 |

The app checks were run on Linux in headless mode. They include simulated recognizer level/activity/partial/rejected/no-match/final events, a real Java subprocess protocol fixture, Swing status changes, and final recognized command routing through the simulator. Only final recognized, policy-authorized commands may affect the simulation. Synthetic non-final voice events did not start grinding; a final authorized start/stop at 65% did. No real physical actuator is connected or enabled.

The native Windows PowerShell/System.Speech C# bridge was not compiled or executed in this environment. Real microphone access, recognition accuracy, speech synthesis, gesture camera performance and Windows interactive execution remain unverified. Passing synthetic regression tests does not confirm that the user's microphone or speech recognition works. See the voice feedback guide for local acceptance testing. The package is a simulation-only update.
